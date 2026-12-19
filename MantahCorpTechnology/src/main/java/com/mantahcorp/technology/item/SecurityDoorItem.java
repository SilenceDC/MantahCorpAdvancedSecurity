package com.mantahcorp.technology.item;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.block.ModularDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

public final class SecurityDoorItem extends BlockItem {
    private static final String CORNER = "DoorCorner";
    private final int style;

    public SecurityDoorItem(Block block, Properties properties, int style) {
        super(block, properties);
        this.style = style;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isCrouching()) return super.useOn(context);
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var stack = context.getItemInHand();
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var selected = data.getCompound(CORNER);
        var corner = context.getClickedPos().relative(context.getClickedFace());
        String dimension = level.dimension().location().toString();
        if (!selected.contains("Pos") || !selected.hasUUID("Builder")
                || !player.getUUID().equals(selected.getUUID("Builder"))
                || !dimension.equals(selected.getString("Dimension"))) {
            if (!level.hasChunkAt(corner) || !level.isInWorldBounds(corner) || !level.getBlockState(corner).isAir()) {
                return message(context, "frame_air");
            }
            CompoundTag mark = new CompoundTag();
            mark.putLong("Pos", corner.asLong());
            mark.putUUID("Builder", player.getUUID());
            mark.putString("Dimension", dimension);
            mark.putString("Facing", player.getDirection().getOpposite().getName());
            data.put(CORNER, mark);
            CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
            return message(context, "frame_first");
        }
        BlockPos first = BlockPos.of(selected.getLong("Pos"));
        Direction facing = Direction.byName(selected.getString("Facing"));
        if (first.equals(corner) || facing == null || !facing.getAxis().isHorizontal()) {
            data.remove(CORNER);
            CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
            return message(context, "frame_reset");
        }

        Direction across = facing.getClockWise();
        BlockPos offset = corner.subtract(first);
        int width = Math.abs(offset.getX() * across.getStepX() + offset.getZ() * across.getStepZ()) + 1;
        int height = Math.abs(offset.getY()) + 1;
        int plane = offset.getX() * facing.getStepX() + offset.getZ() * facing.getStepZ();
        if (plane != 0 || !ModularDoorBlock.validSize(width, height)) return message(context, "frame_size");
        BlockPos anchor = first.relative(across, Math.min(0,
                offset.getX() * across.getStepX() + offset.getZ() * across.getStepZ())).above(Math.min(0, offset.getY()));
        var block = (ModularDoorBlock) ModBlocks.MODULAR_DOOR.get();
        if (!block.build(level, player, context, anchor, facing, width, height, style)) {
            return message(context, "frame_blocked");
        }
        data.remove(CORNER);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
        stack.consume(1, player);
        player.displayClientMessage(Component.translatable("door.mantahcorptech.frame_built", width, height), true);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult message(UseOnContext context, String key) {
        context.getPlayer().displayClientMessage(Component.translatable("door.mantahcorptech." + key), true);
        return InteractionResult.CONSUME;
    }
}
