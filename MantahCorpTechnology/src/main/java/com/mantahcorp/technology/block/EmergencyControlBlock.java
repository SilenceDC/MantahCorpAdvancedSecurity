package com.mantahcorp.technology.block;

import net.minecraft.core.BlockPos;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class EmergencyControlBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public EmergencyControlBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    /** Powers connected redstone security gates while park lockdown is active. */
    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(LIT) ? 15 : 0;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this)
                && level instanceof ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).unregisterSecurityNode(pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                             Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            boolean enabled = !state.getValue(LIT);
            serverLevel.setBlock(pos, state.setValue(LIT, enabled), 3);
            for (BlockPos linked : PaddockSavedData.get(serverLevel).getConnectedSecurityNodes(pos)) {
                if (linked.equals(pos) || !serverLevel.hasChunkAt(linked)) continue;
                BlockState linkedState = serverLevel.getBlockState(linked);
                if (linkedState.getBlock() instanceof EmergencyControlBlock)
                    serverLevel.setBlock(linked, linkedState.setValue(LIT, enabled), 3);
            }
            String message = enabled
                    ? "[MANTAH CORP // EMERGENCY] PARK LOCKDOWN ACTIVATED. Security personnel respond immediately."
                    : "[MANTAH CORP // EMERGENCY] LOCKDOWN RELEASED. Resume normal park operations.";
            for (Player recipient : serverLevel.players()) {
                recipient.sendSystemMessage(Component.literal(message));
            }
            serverLevel.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS,
                    1.0F, enabled ? 0.65F : 1.0F);
            serverLevel.sendParticles(ParticleTypes.FLAME,
                    pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
                    enabled ? 18 : 6, 0.35D, 0.45D, 0.35D, 0.015D);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
