package com.mantahcorp.technology.item;
import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** Links monitors, cameras, keyboards, drone stations and emergency panels into a saved security network. */
public final class SecurityConnectorItem extends Item {
    public SecurityConnectorItem(Properties properties) { super(properties); }
    @Override public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos clicked = context.getClickedPos();
        BlockState state = level.getBlockState(clicked);
        boolean monitor = state.is(ModBlocks.SECURITY_MONITOR.get());
        boolean node = monitor || state.is(ModBlocks.SECURITY_CAMERA.get())
                || state.is(ModBlocks.SECURITY_CONTROL_STATION.get())
                || state.is(ModBlocks.SECURITY_KEYBOARD.get())
                || state.is(ModBlocks.EMERGENCY_CONTROL.get());
        if (!node) {
            player.sendSystemMessage(Component.literal("MANTAH CORP CONNECTOR: Target a monitor, camera, keyboard, drone station or park lockdown panel."));
            return InteractionResult.CONSUME;
        }
        PaddockSavedData data = PaddockSavedData.get(level);
        if (player.isCrouching()) {
            data.clearConnectorAnchor(player.getUUID());
            player.sendSystemMessage(Component.literal("MANTAH CORP CONNECTOR: Pending link cleared."));
            return InteractionResult.CONSUME;
        }
        BlockPos anchor = data.getConnectorAnchor(player.getUUID());
        if (anchor == null) {
            if (!monitor) {
                player.sendSystemMessage(Component.literal("MANTAH CORP CONNECTOR: First select a SECURITY MONITOR."));
                return InteractionResult.CONSUME;
            }
            data.beginConnectorLink(player.getUUID(), clicked);
            player.sendSystemMessage(Component.literal("MANTAH CORP CONNECTOR: Monitor selected. Now click the keyboard, camera, another monitor, control station or lockdown panel within the 8 x 8 network boundary."));
            return InteractionResult.CONSUME;
        }
        if (data.connectSecurityNode(player.getUUID(), clicked))
            player.sendSystemMessage(Component.literal("MANTAH CORP NETWORK: LINK ESTABLISHED  //  " + anchor.toShortString() + " <-> " + clicked.toShortString()));
        else
            player.sendSystemMessage(Component.literal("MANTAH CORP CONNECTOR: Link rejected. Choose a different node within 8 x 8 blocks."));
        return InteractionResult.CONSUME;
    }
}
