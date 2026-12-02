package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.ControlStationScreen;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SecurityControlBlock extends Block {
    public SecurityControlBlock(Properties properties) { super(properties); }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        BlockPos monitor = null;
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            monitor = PaddockSavedData.get(serverLevel).getLinkedMonitors(pos, serverLevel)
                    .stream().findFirst().orElse(null);
        }
        // A connector link is optional: a nearby monitor is a valid direct local connection.
        if (monitor == null) monitor = findNearbyMonitor(level, pos);
        if (monitor == null) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.literal(
                        "MANTAH CORP: NO SECURITY MONITOR LINK. Place a monitor within 8 blocks."));
            }
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new ControlStationScreen(monitor));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this)
                && level instanceof net.minecraft.server.level.ServerLevel serverLevel)
            PaddockSavedData.get(serverLevel).unregisterSecurityNode(pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static BlockPos findNearbyMonitor(Level level, BlockPos control) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos candidate = control.offset(dx, dy, dz);
                    double distance = control.distSqr(candidate);
                    if (Math.abs(dx) <= 7 && Math.abs(dz) <= 7 && Math.abs(dy) <= 8 && distance < bestDistance && level.hasChunkAt(candidate)
                            && level.getBlockState(candidate).is(ModBlocks.SECURITY_MONITOR.get())) {
                        best = candidate.immutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }
}
