package com.mantahcorp.technology.block;

import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SecurityMonitorBlock extends Block {
    public SecurityMonitorBlock(Properties properties) { super(properties); }
    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this) && level instanceof ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).connectAdjacentMonitors(serverLevel, pos);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this) && level instanceof ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).unregisterSecurityNode(pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.sendSystemMessage(Component.literal(
                    "MANTAH CORP DISPLAY: Use the separate Security Keyboard to operate this monitor."));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
