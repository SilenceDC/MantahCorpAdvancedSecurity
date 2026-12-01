package com.mantahcorp.technology.item;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class BradBeaconItem extends Item {
    public BradBeaconItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            Vec3 spawn = player.position().add(player.getLookAngle().scale(2.2D));
            BradEntity brad = new BradEntity(ModEntities.BRAD_X.get(), level);
            brad.moveTo(spawn.x, player.getY(), spawn.z, player.getYRot(), 0.0F);
            brad.setOwner(player);
            serverLevel.addFreshEntity(brad);
            player.sendSystemMessage(Component.literal("MANTAH CORP: BRAD-X unit deployed. Use the MC Command Tablet to issue orders."));
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
