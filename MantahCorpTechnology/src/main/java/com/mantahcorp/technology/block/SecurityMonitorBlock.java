package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.ControlStationScreen;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Physical 3D security display. Its screen faces the player when placed.
 * Operator controls are available from the display only when a separate
 * Security Keyboard is connected nearby or through the saved connector network.
 */
public final class SecurityMonitorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public SecurityMonitorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this) && level instanceof ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).connectAdjacentMonitors(serverLevel, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this) && level instanceof ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).unregisterSecurityNode(pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        if (!hasConnectedKeyboard(level, pos)) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.literal(
                        "MANTAH CORP DISPLAY: NO KEYBOARD LINK. Place a Security Keyboard within 8 x 8 blocks or connect it using the Security Connector."));
            }
            return InteractionResult.CONSUME;
        }

        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new ControlStationScreen(pos));
        } else {
            player.sendSystemMessage(Component.literal(
                    "MANTAH CORP DISPLAY: KEYBOARD LINK VERIFIED  //  OPERATOR CONTROLS ONLINE"));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static boolean hasConnectedKeyboard(Level level, BlockPos monitor) {
        if (level instanceof ServerLevel serverLevel
                && !PaddockSavedData.get(serverLevel).getLinkedMonitors(monitor, serverLevel).isEmpty()) {
            return true;
        }

        for (int dx = -7; dx <= 7; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -7; dz <= 7; dz++) {
                    BlockPos candidate = monitor.offset(dx, dy, dz);
                    if (level.hasChunkAt(candidate)
                            && level.getBlockState(candidate).is(ModBlocks.SECURITY_KEYBOARD.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
