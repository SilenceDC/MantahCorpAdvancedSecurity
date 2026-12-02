package com.mantahcorp.technology.item;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A low-overhead collar tag. The marker is stored in the entity's synced custom name. */
public final class TrackingTagItem extends Item {
    public static final String MARKER = "[MC TRACKED]";

    public TrackingTagItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                   net.minecraft.world.InteractionHand hand) {
        if (!JurassicRebornBridge.isDinosaur(target)) return InteractionResult.PASS;

        String current = target.getCustomName() == null ? "" : target.getCustomName().getString();
        if (current.startsWith(MARKER + "|")) {
            if (!player.isCrouching()) {
                player.sendSystemMessage(Component.literal("MANTAH CORP: Dinosaur already has an active tracking collar. Crouch-use to remove it."));
                return InteractionResult.CONSUME;
            }
            String[] parts = current.split("\\|", 3);
            String mode = parts.length > 1 ? parts[1] : "N";
            String original = parts.length > 2 ? parts[2] : target.getType().getDescription().getString();
            if ("N".equals(mode)) {
                target.setCustomName(null);
                target.setCustomNameVisible(false);
            } else {
                target.setCustomName(Component.literal(original));
                target.setCustomNameVisible("V".equals(mode));
            }
            player.sendSystemMessage(Component.literal("MANTAH CORP: Tracking collar removed."));
            return InteractionResult.CONSUME;
        }

        boolean hadName = target.getCustomName() != null;
        boolean wasVisible = target.isCustomNameVisible();
        String display = hadName ? current : target.getType().getDescription().getString();
        String mode = !hadName ? "N" : (wasVisible ? "V" : "H");
        target.setCustomName(Component.literal(MARKER + "|" + mode + "|" + display));
        target.setCustomNameVisible(false);
        player.sendSystemMessage(Component.literal("MANTAH CORP: Tracking collar registered. Open the MC Command Tablet and select TRACKING MAP."));
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    public static String displayName(String rawName) {
        if (rawName == null || !rawName.startsWith(MARKER + "|")) return "Unknown target";
        String[] parts = rawName.split("\\|", 3);
        return parts.length > 2 ? parts[2] : "Tracked dinosaur";
    }
}
