package com.mantahcorp.technology.block;

import com.mantahcorp.technology.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ModularDoorBlock extends Block implements EntityBlock {
    public static final int MAX_SIZE = 20;
    static final int OPEN = 40;
    static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 16);
    static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
    static final IntegerProperty INDICATOR = IntegerProperty.create("indicator", 0, 2);
    static final BooleanProperty ROOT = BooleanProperty.create("root");
    static final BooleanProperty RIGHT = BooleanProperty.create("right");

    private final VoxelShape[][][] leaves = new VoxelShape[4][2][17];
    private final VoxelShape[] readers = new VoxelShape[4];

    public ModularDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(FILL, 16).setValue(STYLE, 0).setValue(INDICATOR, 0).setValue(ROOT, false).setValue(RIGHT, false));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            int index = direction.get2DDataValue();
            readers[index] = SecurityDoorBlock.orientedBox(direction, 0, 3, 4, 3, 13, 12);
            for (int fill = 0; fill <= 16; fill++) {
                leaves[index][0][fill] = fill == 0 ? Shapes.empty()
                        : SecurityDoorBlock.orientedBox(direction, 0, 0, 6, fill, 16, 10);
                leaves[index][1][fill] = fill == 0 ? Shapes.empty()
                        : SecurityDoorBlock.orientedBox(direction, 16 - fill, 0, 6, 16, 16, 10);
            }
        }
    }

    public static boolean validSize(int width, int height) {
        return width >= 2 && height >= 2 && width <= MAX_SIZE && height <= MAX_SIZE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, FILL, STYLE, INDICATOR, ROOT, RIGHT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(ROOT) ? new SecurityDoorController(pos, state) : new ModularDoorPart(pos, state);
    }

    static SecurityDoorController controller(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SecurityDoorController door) return door;
        if (level.getBlockEntity(pos) instanceof ModularDoorPart part && part.anchor != null
                && part.assembly != null && level.hasChunkAt(part.anchor)
                && level.getBlockEntity(part.anchor) instanceof SecurityDoorController door
                && part.assembly.equals(door.assembly)) return door;
        return null;
    }

    public boolean build(ServerLevel level, Player player, UseOnContext context, BlockPos root, Direction direction,
                         int width, int height, int style) {
        if (!validSize(width, height) || !areaLoaded(level, root, direction, width)) return false;
        for (int row = -1; row <= height; row++) {
            for (int column = -1; column <= width; column++) {
                BlockPos pos = SecurityDoorBlock.cell(root, direction, column, row);
                if (!level.hasChunkAt(pos) || !level.isInWorldBounds(pos)
                        || !level.getWorldBorder().isWithinBounds(pos)) return false;
                BlockState state = level.getBlockState(pos);
                if (row == -1 || row == height || column == -1 || column == width) {
                    Direction inward = row == -1 ? Direction.UP : row == height ? Direction.DOWN
                            : column == -1 ? direction.getClockWise() : direction.getCounterClockWise();
                    if (!state.isFaceSturdy(level, pos, inward)) return false;
                } else if (!state.isAir() || !player.mayInteract(level, pos)
                        || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())
                        || !level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()))) {
                    return false;
                }
            }
        }

        BlockState base = defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, direction)
                .setValue(STYLE, style);
        level.setBlock(root, base.setValue(ROOT, true), UPDATE_CLIENTS);
        if (!(level.getBlockEntity(root) instanceof SecurityDoorController door)) {
            level.setBlock(root, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
            return false;
        }
        door.initializeModular(player, width, height);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                if (row == 0 && column == 0) continue;
                BlockPos pos = SecurityDoorBlock.cell(root, direction, column, row);
                level.setBlock(pos, base.setValue(RIGHT, column >= (width + 1) / 2), UPDATE_CLIENTS);
                if (level.getBlockEntity(pos) instanceof ModularDoorPart part) {
                    part.link(door);
                } else {
                    removeParts(level, door);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
                    level.setBlock(root, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
                    return false;
                }
            }
        }
        return true;
    }

    static boolean areaLoaded(Level level, BlockPos root, Direction direction, int width) {
        BlockPos last = SecurityDoorBlock.cell(root, direction, width - 1, 0);
        BlockPos first = root;
        for (int x = Math.min(first.getX(), last.getX()) >> 4; x <= Math.max(first.getX(), last.getX()) >> 4; x++) {
            for (int z = Math.min(first.getZ(), last.getZ()) >> 4; z <= Math.max(first.getZ(), last.getZ()) >> 4; z++) {
                if (!level.hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    static int fillAt(int width, int column, int travel) {
        int split = (width + 1) / 2;
        boolean left = column < split;
        int leafWidth = left ? split : width - split;
        int fromJamb = left ? column : width - 1 - column;
        return Math.clamp(leafWidth * 16 * (OPEN - travel) / OPEN - fromJamb * 16, 0, 16);
    }

    boolean canMove(ServerLevel level, SecurityDoorController door, int from, int to) {
        BlockPos root = door.getBlockPos();
        Direction direction = SecurityDoorBlock.facing(door.getBlockState());
        for (int column = 0; column < door.width; column++) {
            int fill = fillAt(door.width, column, to);
            if (fill == fillAt(door.width, column, from)) continue;
            for (int row = 0; row < door.height; row++) {
                BlockPos pos = SecurityDoorBlock.cell(root, direction, column, row);
                if (!ownsCell(level, pos, door)) return false;
                if (to < from) {
                    int side = column >= (door.width + 1) / 2 ? 1 : 0;
                    VoxelShape shape = leaves[direction.get2DDataValue()][side][fill];
                    if (!shape.isEmpty() && !level.getEntities((Entity) null, shape.bounds().move(pos),
                            entity -> !entity.isSpectator()).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    void updateParts(ServerLevel level, SecurityDoorController door, int from, int to, int indicator) {
        BlockPos root = door.getBlockPos();
        Direction direction = SecurityDoorBlock.facing(door.getBlockState());
        BlockState rootState = door.getBlockState().setValue(FILL, fillAt(door.width, 0, to))
                .setValue(INDICATOR, indicator);
        level.setBlock(root, rootState, UPDATE_CLIENTS);
        for (int column = 0; column < door.width; column++) {
            int fill = fillAt(door.width, column, to);
            if (fill == fillAt(door.width, column, from)) continue;
            for (int row = 0; row < door.height; row++) {
                if (row == 0 && column == 0) continue;
                BlockPos pos = SecurityDoorBlock.cell(root, direction, column, row);
                level.setBlock(pos, level.getBlockState(pos).setValue(FILL, fill), UPDATE_CLIENTS);
            }
        }
    }

    private static boolean ownsCell(Level level, BlockPos pos, SecurityDoorController door) {
        if (pos.equals(door.getBlockPos())) return level.getBlockState(pos).is(ModBlocks.MODULAR_DOOR.get());
        return level.getBlockEntity(pos) instanceof ModularDoorPart part
                && door.getBlockPos().equals(part.anchor) && door.assembly.equals(part.assembly);
    }

    private void removeParts(Level level, SecurityDoorController door) {
        BlockPos root = door.getBlockPos();
        Direction direction = SecurityDoorBlock.facing(door.getBlockState());
        for (int row = 0; row < door.height; row++) {
            for (int column = 0; column < door.width; column++) {
                BlockPos part = SecurityDoorBlock.cell(root, direction, column, row);
                if (!part.equals(root) && level.hasChunkAt(part) && ownsCell(level, part, door)) {
                    level.setBlock(part, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
                }
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide() && !replacement.is(this)) {
            if (state.getValue(ROOT) && level.getBlockEntity(pos) instanceof SecurityDoorController door) {
                removeParts(level, door);
            } else if (!state.getValue(ROOT)) {
                SecurityDoorController door = controller(level, pos);
                if (door != null && level.getBlockState(door.getBlockPos()).is(this)) {
                    level.setBlock(door.getBlockPos(), Blocks.AIR.defaultBlockState(), UPDATE_ALL);
                }
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ROOT) && level.getBlockEntity(pos) instanceof SecurityDoorController door) {
            door.advanceModular(level, this);
        }
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return leaves[SecurityDoorBlock.facing(state).get2DDataValue()][state.getValue(RIGHT) ? 1 : 0][state.getValue(FILL)];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape leaf = getCollisionShape(state, level, pos, context);
        return state.getValue(ROOT) ? Shapes.or(leaf, readers[SecurityDoorBlock.facing(state).get2DDataValue()]) : leaf;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(FILL) == 0;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(switch (state.getValue(STYLE)) {
            case 1 -> ModItems.CONTAINMENT_DOOR.get();
            case 2 -> ModItems.DOME_ENTRANCE.get();
            default -> ModItems.SLIDING_DOOR.get();
        });
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        return SecurityDoorBlock.interactWithItem(stack, level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        return SecurityDoorBlock.interactBare(level, pos, player);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(FILL) == 16) SecurityDoorBlock.tryEntityAccess(level, pos, entity);
    }
}
