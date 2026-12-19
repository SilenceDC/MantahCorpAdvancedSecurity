package com.mantahcorp.technology.item;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.block.SecurityDoorBlock;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionResultHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public final class CommandTabletItem extends Item {
    public CommandTabletItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() && FMLEnvironment.dist == Dist.CLIENT) {
            net.minecraft.client.Minecraft.getInstance().setScreen(
                    new com.mantahcorp.technology.client.CommandTabletScreen());
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, net.minecraft.world.InteractionHand hand) {
        Level level = player.level();
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        if (target instanceof BradEntity brad) {
            if (brad.getOwnerUuid() == null || brad.isOwnedBy(player)) {
                if (player.isSprinting()) brad.commandHold(player);
                else if (player.isCrouching()) brad.commandPatrol(player);
                else brad.commandFollow(player);
                return InteractionResult.CONSUME;
            }
            player.sendSystemMessage(Component.literal("MANTAH CORP: This BRAD-X is assigned to another operator."));
            return InteractionResult.CONSUME;
        }

        if (JurassicRebornBridge.isDinosaur(target)) {
            BradEntity brad = level.getEntitiesOfClass(BradEntity.class, player.getBoundingBox().inflate(48.0D),
                            unit -> unit.isOwnedBy(player))
                    .stream().min(Comparator.comparingDouble(unit -> unit.distanceToSqr(target))).orElse(null);
            if (brad == null) {
                player.sendSystemMessage(Component.literal("MANTAH CORP: No assigned BRAD-X unit within 48 blocks."));
            } else if (player.isCrouching()) {
                brad.commandSleep(target, player);
            } else {
                brad.commandScan(target, player);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockState(context.getClickedPos()).getBlock() instanceof SecurityDoorBlock) {
            var door = SecurityDoorBlock.controller(level, context.getClickedPos());
            if (door != null) {
                if (player.isCrouching()) door.showStatus(player);
                else door.use(player, ItemStack.EMPTY, true);
            }
            return InteractionResult.CONSUME;
        }
        if (level.getBlockState(context.getClickedPos()).is(ModBlocks.BRAD_DOCK.get())) {
            BradEntity nearest = level.getEntitiesOfClass(BradEntity.class,
                            new AABB(context.getClickedPos()).inflate(64.0D), unit -> unit.getOwnerUuid() == null || unit.isOwnedBy(player))
                    .stream().min(Comparator.comparingDouble(unit -> unit.distanceToSqr(Vec3.atCenterOf(context.getClickedPos())))).orElse(null);
            if (nearest == null) {
                player.sendSystemMessage(Component.literal("MANTAH CORP: No BRAD-X unit in charging-dock registration range."));
            } else {
                nearest.assignDock(context.getClickedPos(), player);
            }
            return InteractionResult.CONSUME;
        }

        // The tablet doubles as a route programmer. Mark floor blocks in order while standing
        // near the BRAD; crouch-use clears the programmed loop.
        BradEntity nearest = level.getEntitiesOfClass(BradEntity.class,
                        new AABB(player.blockPosition()).inflate(48.0D), unit -> unit.getOwnerUuid() == null || unit.isOwnedBy(player))
                .stream().min(Comparator.comparingDouble(unit -> unit.distanceToSqr(player))).orElse(null);
        if (nearest == null) {
            player.sendSystemMessage(Component.literal("MANTAH CORP: No assigned BRAD-X unit within 48 blocks to program."));
        } else if (player.isCrouching()) {
            nearest.clearPatrolWaypoints(player);
        } else {
            nearest.addPatrolWaypoint(context.getClickedPos().above(), player);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }
}
