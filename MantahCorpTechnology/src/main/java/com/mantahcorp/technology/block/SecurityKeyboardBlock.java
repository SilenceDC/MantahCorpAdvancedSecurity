package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.ControlStationScreen;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Physical keyboard peripheral for a Mantah Corp security monitor.
 * The keyboard opens the mouse-operated operator display only when a monitor
 * is available through the saved security network or within the local 8x8 link area.
 */
public final class SecurityKeyboardBlock extends Block {
    public SecurityKeyboardBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        BlockPos monitor = null;
        if (level instanceof ServerLevel serverLevel) {
            monitor = PaddockSavedData.get(serverLevel).getLinkedMonitors(pos, serverLevel)
                    .stream().findFirst().orElse(null);
        }
        if (monitor == null) {
            monitor = findNearbyMonitor(level, pos);
        }

        if (monitor == null) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.literal(
                        "MANTAH CORP KEYBOARD: NO MONITOR LINK. Place a Security Monitor within the 8 x 8 connection area or link both blocks with the Security Connector."));
            }
            return InteractionResult.CONSUME;
        }

        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new ControlStationScreen(monitor));
        } else {
            player.sendSystemMessage(Component.literal(
                    "MANTAH CORP KEYBOARD: INPUT LINK ESTABLISHED  //  DISPLAY " + monitor.toShortString()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                         boolean movedByPiston) {
        if (!level.isClientSide() && !newState.is(this)
                && level instanceof ServerLevel serverLevel) {
            PaddockSavedData.get(serverLevel).unregisterSecurityNode(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static BlockPos findNearbyMonitor(Level level, BlockPos keyboard) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -7; dz <= 7; dz++) {
                    BlockPos candidate = keyboard.offset(dx, dy, dz);
                    double distance = keyboard.distSqr(candidate);
                    if (distance < bestDistance && level.hasChunkAt(candidate)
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
