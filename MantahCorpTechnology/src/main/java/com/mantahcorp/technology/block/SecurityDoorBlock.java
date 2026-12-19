package com.mantahcorp.technology.block;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.item.ModItems;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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

public final class SecurityDoorBlock extends Block implements EntityBlock {
    public static final int OPEN = 8;
    private static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, 3);
    private static final IntegerProperty ROW = IntegerProperty.create("row", 0, 3);
    static final IntegerProperty TRAVEL = IntegerProperty.create("travel", 0, OPEN);
    static final BooleanProperty LOCKED = BooleanProperty.create("locked");

    final int width;
    final int height;
    private final VoxelShape[][][] leaves;
    private final VoxelShape[] readers;

    public SecurityDoorBlock(Properties properties, int width, int height) {
        super(properties);
        this.width = width;
        this.height = height;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(COLUMN, 0).setValue(ROW, 0).setValue(TRAVEL, 0).setValue(LOCKED, false));
        leaves = new VoxelShape[4][width][OPEN + 1];
        readers = new VoxelShape[4];
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int column = 0; column < width; column++) {
                for (int step = 0; step <= OPEN; step++) {
                    int remaining = Math.clamp((width / 2 - Math.min(column, width - 1 - column)) * 16
                            - step * width, 0, 16);
                    int left = column < width / 2 ? 0 : 16 - remaining;
                    leaves[facing.get2DDataValue()][column][step] = remaining == 0 ? Shapes.empty()
                            : orientedBox(facing, left, 0, 6, left + remaining, 16, 10);
                }
            }
            readers[facing.get2DDataValue()] = orientedBox(facing, 0, 3, 4, 3, 13, 12);
        }
    }

    static VoxelShape orientedBox(Direction facing, int x1, int y1, int z1, int x2, int y2, int z2) {
        return switch (facing) {
            case SOUTH -> box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case WEST -> box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            case EAST -> box(16 - z2, y1, x1, 16 - z1, y2, x2);
            default -> box(x1, y1, z1, x2, y2, z2);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, COLUMN, ROW, TRAVEL, LOCKED);
    }

    static Direction facing(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    static BlockPos cell(BlockPos anchor, Direction facing, int column, int row) {
        return anchor.relative(facing.getClockWise(), column).above(row);
    }

    private static BlockPos anchor(BlockPos pos, BlockState state) {
        return cell(pos, facing(state), -state.getValue(COLUMN), -state.getValue(ROW));
    }

    private boolean matches(BlockPos root, BlockPos pos, BlockState state, Direction direction) {
        return state.is(this) && facing(state) == direction && anchor(pos, state).equals(root);
    }

    public static SecurityDoorController controller(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ModularDoorBlock) return ModularDoorBlock.controller(level, pos);
        if (!(state.getBlock() instanceof SecurityDoorBlock)) return null;
        BlockPos root = anchor(pos, state);
        if (!level.hasChunkAt(root) || !(level.getBlockEntity(root) instanceof SecurityDoorController door)
                || facing(door.getBlockState()) != facing(state)) return null;
        return door;
    }

    public static boolean isSecurityDoor(BlockState state) {
        return state.getBlock() instanceof SecurityDoorBlock || state.getBlock() instanceof ModularDoorBlock;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction direction = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos root = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) return null;
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                BlockPos pos = cell(root, direction, column, row);
                if ((root.getX() >> 4) != (pos.getX() >> 4) || (root.getZ() >> 4) != (pos.getZ() >> 4)
                        || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !player.mayInteract(level, pos)
                        || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())
                        || !level.getBlockState(pos).isAir()
                        || !level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()))) {
                    if (!level.isClientSide()) {
                        player.displayClientMessage(Component.translatable("door.mantahcorptech.placement"), true);
                    }
                    return null;
                }
            }
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos root, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(level instanceof ServerLevel) || !(placer instanceof Player player)
                || !(level.getBlockEntity(root) instanceof SecurityDoorController door)) return;
        door.initialize(player);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                if (column == 0 && row == 0) continue;
                level.setBlock(cell(root, facing(state), column, row),
                        state.setValue(COLUMN, column).setValue(ROW, row), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(COLUMN) == 0 && state.getValue(ROW) == 0 ? new SecurityDoorController(pos, state) : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide() && !replacement.is(this)) {
            BlockPos root = anchor(pos, state);
            Direction direction = facing(state);
            if (pos.equals(root)) {
                for (int row = 0; row < height; row++) {
                    for (int column = 0; column < width; column++) {
                        BlockPos part = cell(root, direction, column, row);
                        if (!part.equals(root) && level.hasChunkAt(part)
                                && matches(root, part, level.getBlockState(part), direction)) {
                            level.setBlock(part, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            } else if (level.hasChunkAt(root) && matches(root, root, level.getBlockState(root), direction)) {
                level.setBlock(root, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return leaf(state);
    }

    private VoxelShape leaf(BlockState state) {
        int column = state.getValue(COLUMN);
        return column >= width ? Shapes.empty()
                : leaves[facing(state).get2DDataValue()][column][state.getValue(TRAVEL)];
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && leaf(state).isEmpty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ROW) == 0 && state.getValue(COLUMN) == 0
                ? Shapes.or(leaf(state), readers[facing(state).get2DDataValue()]) : leaf(state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        return interactWithItem(stack, level, pos, player);
    }

    static ItemInteractionResult interactWithItem(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (stack.is(ModItems.COMMAND_TABLET.get())) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!stack.is(ModItems.DOOR_KEYCARD.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        SecurityDoorController door = controller(level, pos);
        if (door != null && !level.isClientSide()) door.use(player, stack, false);
        return level.isClientSide() ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        return interactBare(level, pos, player);
    }

    static InteractionResult interactBare(Level level, BlockPos pos, Player player) {
        SecurityDoorController door = controller(level, pos);
        if (door != null && !level.isClientSide()) door.use(player, ItemStack.EMPTY, player.isShiftKeyDown());
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!state.getValue(LOCKED) && state.getValue(TRAVEL) == 0) tryEntityAccess(level, pos, entity);
    }

    static void tryEntityAccess(Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide() || !(entity instanceof LivingEntity) || entity instanceof Player) return;
        SecurityDoorController door = controller(level, pos);
        if (door == null || !door.acceptsEntityRequest()) return;
        if (entity instanceof BradEntity brad ? door.allowsBrad(brad) : door.allowsDinosaurs() && JurassicRebornBridge.isDinosaur(entity)) {
            door.requestOpen();
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SecurityDoorController door) door.advance(level, this);
    }

    boolean canCloseTo(ServerLevel level, BlockPos root, Direction direction, int step) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                BlockPos pos = cell(root, direction, column, row);
                VoxelShape shape = leaves[direction.get2DDataValue()][column][step];
                if (!shape.isEmpty() && !level.getEntities((Entity) null,
                        shape.bounds().move(pos), entity -> !entity.isSpectator()).isEmpty()) return false;
            }
        }
        return true;
    }

    void updateParts(ServerLevel level, BlockPos root, Direction direction, int step, boolean locked) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                BlockPos pos = cell(root, direction, column, row);
                BlockState state = level.getBlockState(pos);
                if (matches(root, pos, state, direction)) {
                    level.setBlock(pos, state.setValue(TRAVEL, step).setValue(LOCKED, locked),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
