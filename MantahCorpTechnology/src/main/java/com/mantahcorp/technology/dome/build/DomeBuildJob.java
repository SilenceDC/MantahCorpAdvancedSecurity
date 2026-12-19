package com.mantahcorp.technology.dome.build;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.dome.DomeShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A budgeted, tick-by-tick build (or removal) of one dome shell.
 *
 * - Places at most {@link #BLOCKS_PER_TICK} blocks per tick (the agreed 50 to 100 starting budget)
 *   and scans at most {@link #SCAN_PER_TICK} candidate cells per tick, so the cost per tick is bounded.
 * - Air and replaceable blocks (plants, fluids) are replaced. A tree that stands in the way of the
 *   shell is removed completely (all of its logs and its own leaves), with no drops. Natural terrain,
 *   block entities and every other block are left alone and counted as skipped.
 * - If a needed chunk is not loaded the job pauses and resumes later. It never force-loads chunks.
 * - Jobs live in memory only. After a restart, /mctech dome resume restarts the same dome and skips
 *   blocks that are already there.
 */
public final class DomeBuildJob {
    public enum Mode { BUILD, REMOVE }

    public static final int BLOCKS_PER_TICK = 64;
    private static final int SCAN_PER_TICK = 6000;
    /** Safety caps. A "tree" bigger than this is not treated as a tree and is left alone. */
    private static final int MAX_TREE_LOGS = 500;
    private static final int MAX_TREE_LEAVES = 1500;

    private final ResourceKey<Level> dimension;
    private final BlockPos centre;
    private final int radius;
    private final int height;
    private final Mode mode;
    private final UUID domeId;
    private final UUID owner;
    private final long total;

    private long cursor;
    private int placed;
    private int existing;
    private int skipped;
    private int treesRemoved;
    private int treeBlocksRemoved;
    private boolean waitingForChunk;

    public DomeBuildJob(ResourceKey<Level> dimension, BlockPos centre, int radius, int height, Mode mode, UUID domeId, UUID owner) {
        this.dimension = dimension;
        this.centre = centre.immutable();
        this.radius = radius;
        this.height = height;
        this.mode = mode;
        this.domeId = domeId;
        this.owner = owner;
        long side = 2L * radius + 1L;
        this.total = side * side * (height + 1L);
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    public Mode mode() {
        return mode;
    }

    public UUID domeId() {
        return domeId;
    }

    public UUID owner() {
        return owner;
    }

    public int placed() {
        return placed;
    }

    public int existing() {
        return existing;
    }

    public int skipped() {
        return skipped;
    }

    public int treesRemoved() {
        return treesRemoved;
    }

    public int treeBlocksRemoved() {
        return treeBlocksRemoved;
    }

    public boolean waitingForChunk() {
        return waitingForChunk;
    }

    public int percent() {
        return total == 0 ? 100 : (int) Math.min(100L, cursor * 100L / total);
    }

    /** Runs one tick of work. Returns true when the job has finished. */
    public boolean tick(MinecraftServer server) {
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            return false;
        }
        BlockState panel = ModBlocks.DOME_PANEL.get().defaultBlockState();
        BlockState frame = ModBlocks.DOME_FRAME.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        long side = 2L * radius + 1L;
        long layer = side * side;

        int budget = BLOCKS_PER_TICK;
        int scanned = 0;
        while (cursor < total && budget > 0 && scanned < SCAN_PER_TICK) {
            int dy = (int) (cursor / layer);
            int rem = (int) (cursor % layer);
            int dz = (int) (rem / side) - radius;
            int dx = (int) (rem % side) - radius;
            scanned++;

            int kind = DomeShape.shellKind(dx, dy, dz, radius, height);
            if (kind == DomeShape.KIND_NONE || (mode == Mode.BUILD && DomeShape.isEntrance(dx, dy, dz, radius))) {
                cursor++;
                continue;
            }

            pos.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()) {
                skipped++;
                cursor++;
                continue;
            }
            if (!level.hasChunkAt(pos)) {
                waitingForChunk = true;
                return false;
            }
            waitingForChunk = false;

            BlockState current = level.getBlockState(pos);
            boolean isDomeBlock = current.is(panel.getBlock()) || current.is(frame.getBlock());
            if (mode == Mode.BUILD) {
                BlockState target = kind == DomeShape.KIND_FRAME ? frame : panel;
                if (isDomeBlock) {
                    existing++;
                } else if (current.isAir() || current.canBeReplaced()) {
                    level.setBlock(pos, target, 2);
                    placed++;
                    budget--;
                } else if (isTreePart(current)) {
                    // A tree is in the way: remove the whole tree, then place the shell block.
                    int removed = removeTree(level, pos.immutable());
                    if (removed < 0) {
                        // Part of the tree is in an unloaded chunk. Wait, and try again later.
                        waitingForChunk = true;
                        return false;
                    }
                    if (removed > 0) {
                        treesRemoved++;
                        treeBlocksRemoved += removed;
                        budget -= 1 + removed / 8;
                        BlockState after = level.getBlockState(pos);
                        if (after.isAir() || after.canBeReplaced()) {
                            level.setBlock(pos, target, 2);
                            placed++;
                        } else {
                            skipped++;
                        }
                    } else {
                        skipped++;
                    }
                } else {
                    skipped++;
                }
            } else if (isDomeBlock) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                placed++;
                budget--;
            }
            cursor++;
        }
        return cursor >= total;
    }

    // ---- Tree removal ----

    private static boolean isLog(BlockState state) {
        return state.is(BlockTags.LOGS);
    }

    /** Leaves that grew with the tree. Leaves placed by a player (persistent) are never touched. */
    private static boolean isNaturalLeaf(BlockState state) {
        return state.is(BlockTags.LEAVES)
                && state.hasProperty(LeavesBlock.DISTANCE)
                && state.hasProperty(LeavesBlock.PERSISTENT)
                && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static boolean isTreePart(BlockState state) {
        return isLog(state) || isNaturalLeaf(state);
    }

    /**
     * Removes the whole tree that the block at {@code start} belongs to: its connected logs and the
     * natural leaves that belong to those logs, with no drops. Returns the number of blocks removed,
     * 0 if this is not a removable tree (nothing is changed), or -1 if part of the tree is in an
     * unloaded chunk (nothing is changed; try again later).
     *
     * A "tree" must have at least one natural leaf, so a wooden build made only of logs is not treated
     * as a tree. A wooden build that is directly connected to a tree's logs can still be removed with it.
     */
    private static int removeTree(ServerLevel level, BlockPos start) {
        BlockState startState = level.getBlockState(start);
        BlockPos root = null;
        if (isLog(startState)) {
            root = start;
        } else if (isNaturalLeaf(startState)) {
            // Walk down the leaf distances until a log is reached.
            BlockPos current = start;
            for (int step = 0; step < 8 && root == null; step++) {
                BlockState currentState = level.getBlockState(current);
                if (!isNaturalLeaf(currentState)) {
                    return 0;
                }
                int distance = currentState.getValue(LeavesBlock.DISTANCE);
                BlockPos next = null;
                for (Direction direction : Direction.values()) {
                    BlockPos neighbour = current.relative(direction);
                    if (!level.hasChunkAt(neighbour)) {
                        return -1;
                    }
                    BlockState neighbourState = level.getBlockState(neighbour);
                    if (isLog(neighbourState)) {
                        root = neighbour;
                        break;
                    }
                    if (distance > 1 && isNaturalLeaf(neighbourState)
                            && neighbourState.getValue(LeavesBlock.DISTANCE) == distance - 1) {
                        next = neighbour;
                    }
                }
                if (root == null) {
                    if (next == null) {
                        return 0;
                    }
                    current = next;
                }
            }
            if (root == null) {
                return 0;
            }
        } else {
            return 0;
        }

        // All logs connected to the root (including diagonals, for acacia and dark oak shapes).
        Set<Long> seen = new HashSet<>();
        List<BlockPos> logs = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(root);
        seen.add(root.asLong());
        while (!queue.isEmpty()) {
            BlockPos log = queue.poll();
            logs.add(log);
            if (logs.size() > MAX_TREE_LOGS) {
                return 0;
            }
            for (int ox = -1; ox <= 1; ox++) {
                for (int oy = -1; oy <= 1; oy++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        if (ox == 0 && oy == 0 && oz == 0) {
                            continue;
                        }
                        BlockPos neighbour = log.offset(ox, oy, oz);
                        if (!seen.add(neighbour.asLong())) {
                            continue;
                        }
                        if (!level.hasChunkAt(neighbour)) {
                            return -1;
                        }
                        if (isLog(level.getBlockState(neighbour))) {
                            queue.add(neighbour);
                        }
                    }
                }
            }
        }

        // The tree's own leaves: start next to the logs (distance 1) and follow increasing distance.
        List<BlockPos> leaves = new ArrayList<>();
        Set<Long> leafSeen = new HashSet<>();
        ArrayDeque<BlockPos> leafQueue = new ArrayDeque<>();
        for (BlockPos log : logs) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = log.relative(direction);
                if (!leafSeen.add(neighbour.asLong())) {
                    continue;
                }
                if (!level.hasChunkAt(neighbour)) {
                    return -1;
                }
                BlockState neighbourState = level.getBlockState(neighbour);
                if (isNaturalLeaf(neighbourState) && neighbourState.getValue(LeavesBlock.DISTANCE) == 1) {
                    leafQueue.add(neighbour);
                }
            }
        }
        while (!leafQueue.isEmpty()) {
            BlockPos leaf = leafQueue.poll();
            leaves.add(leaf);
            if (leaves.size() > MAX_TREE_LEAVES) {
                return 0;
            }
            int distance = level.getBlockState(leaf).getValue(LeavesBlock.DISTANCE);
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = leaf.relative(direction);
                if (!leafSeen.add(neighbour.asLong())) {
                    continue;
                }
                if (!level.hasChunkAt(neighbour)) {
                    return -1;
                }
                BlockState neighbourState = level.getBlockState(neighbour);
                if (isNaturalLeaf(neighbourState) && neighbourState.getValue(LeavesBlock.DISTANCE) == distance + 1) {
                    leafQueue.add(neighbour);
                }
            }
        }
        if (leaves.isEmpty()) {
            return 0;
        }

        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos log : logs) {
            level.setBlock(log, air, 2);
        }
        for (BlockPos leaf : leaves) {
            level.setBlock(leaf, air, 2);
        }
        return logs.size() + leaves.size();
    }
}
