package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.SecurityCameraScreen;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SecurityCameraBlock extends Block {
    public SecurityCameraBlock(Properties properties) { super(properties); }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this) && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            PaddockSavedData.get(serverLevel).registerCamera(pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this) && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            PaddockSavedData.get(serverLevel).unregisterCamera(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                             Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            // Also registers cameras that were already placed before this feature was installed.
            PaddockSavedData.get(serverLevel).registerCamera(pos);
        }
        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new SecurityCameraScreen(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
