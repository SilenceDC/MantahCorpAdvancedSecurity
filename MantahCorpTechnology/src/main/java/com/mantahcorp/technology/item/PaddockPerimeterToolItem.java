package com.mantahcorp.technology.item;

import com.mantahcorp.technology.data.PaddockSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Marks polygon corners around a paddock. Rename the tool in an anvil to give
 * the boundary its paddock name.
 *
 * Camera-based escape detection has been removed, so a saved boundary does not
 * currently trigger any alert. The boundaries are kept for possible future use.
 */
public final class PaddockPerimeterToolItem extends Item {
    public PaddockPerimeterToolItem(Properties properties) {
        super(properties);
    }

    private static String paddockName(ItemStack stack) {
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        return customName != null ? customName.getString() : "Paddock";
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.CONSUME;

        String name = paddockName(context.getItemInHand());
        PaddockSavedData data = PaddockSavedData.get(serverLevel);
        if (player.isCrouching()) {
            int removed = data.clearPaddock(name);
            player.sendSystemMessage(Component.literal("MANTAH CORP: Cleared " + name
                    + (removed > 0 ? " perimeter (" + removed + " corners)." : " perimeter.")));
            return InteractionResult.CONSUME;
        }

        BlockPos corner = context.getClickedPos();
        if (data.addCorner(name, corner)) {
            player.sendSystemMessage(Component.literal("MANTAH CORP: " + name + " corner marked at "
                    + corner.getX() + ", " + corner.getY() + ", " + corner.getZ()
                    + ". Mark at least 3 corners, then right-click the air to save the boundary."));
        } else {
            player.sendSystemMessage(Component.literal("MANTAH CORP: Corner not added. A perimeter supports up to 16 unique corners."));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            String name = paddockName(stack);
            if (player.isCrouching()) {
                int removed = PaddockSavedData.get(serverLevel).clearPaddock(name);
                player.sendSystemMessage(Component.literal("MANTAH CORP: Cleared " + name
                        + (removed > 0 ? " perimeter (" + removed + " corners)." : " perimeter.")));
            } else if (PaddockSavedData.get(serverLevel).finalizePaddock(name)) {
                player.sendSystemMessage(Component.literal("MANTAH CORP: " + name
                        + " perimeter saved. Camera-based escape detection has been removed, so this boundary"
                        + " does not currently trigger escape alerts."));
            } else {
                player.sendSystemMessage(Component.literal("MANTAH CORP: " + name
                        + " needs at least 3 marked corners before the boundary can be saved."));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
