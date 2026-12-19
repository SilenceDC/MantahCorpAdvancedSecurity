package com.mantahcorp.technology.item;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.data.ConsoleLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;

public final class ConsoleLinkItem extends Item {
    public ConsoleLinkItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        var player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        var state = ctx.getLevel().getBlockState(pos);
        if (player == null || !(state.is(ModBlocks.MONITOR.get()) || state.is(ModBlocks.KEYBOARD.get())))
            return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !level.mayInteract(player,pos)) return InteractionResult.FAIL;
        var stack = ctx.getItemInHand();
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String dimension = level.dimension().location().toString();
        String message;
        if (state.is(ModBlocks.MONITOR.get())) {
            data.putLong("Monitor",pos.asLong());
            data.putString("World",dimension);
            message = "Monitor selected. Use this tool on the keyboard.";
        } else {
            BlockPos screen = BlockPos.of(data.getLong("Monitor"));
            if (data.contains("Monitor") && dimension.equals(data.getString("World")) && pos.distSqr(screen)<=256
                    && level.hasChunkAt(screen) && level.mayInteract(player,screen)
                    && level.getBlockState(screen).is(ModBlocks.MONITOR.get())) {
                if (com.mantahcorp.technology.block.MonitorWall.find(level,screen) == null) {
                    player.sendSystemMessage(Component.literal("Use a complete monitor rectangle up to 10 × 10."));
                    return InteractionResult.CONSUME;
                }
                ConsoleLinks.get(level).connect(pos,screen);
                data.remove("Monitor");
                data.remove("World");
                message = "Station online. Use the keyboard with an empty hand.";
            } else message = "Select a monitor within 16 blocks first.";
        }
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        player.sendSystemMessage(Component.literal(message));
        return InteractionResult.CONSUME;
    }
}
