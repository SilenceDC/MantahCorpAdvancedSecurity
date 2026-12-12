package com.mantahcorp.technology.dome.build;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.dome.DomeShape;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * A budgeted, tick-by-tick build (or removal) of one dome shell.
 *
 * - Places at most {@link #BLOCKS_PER_TICK} blocks per tick (the agreed 50 to 100 starting budget)
 *   and scans at most {@link #SCAN_PER_TICK} candidate cells per tick, so the cost per tick is bounded.
 * - Only air and replaceable blocks (plants, fluids) are ever replaced. Natural terrain, block
 *   entities and other blocks are left alone and counted as skipped. Because nothing but air and
 *   replaceable blocks is replaced, removing the dome only has to erase the dome's own blocks.
 * - If a needed chunk is not loaded the job pauses and resumes later. It never force-loads chunks.
 * - Jobs live in memory only. After a restart, /mctech dome resume restarts the same dome and skips
 *   blocks that are already there.
 */
public final class DomeBuildJob {
    public enum Mode { BUILD, REMOVE }

    public static final int BLOCKS_PER_TICK = 64;
    private static final int SCAN_PER_TICK = 6000;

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
}
