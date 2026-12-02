package com.mantahcorp.technology.item;

import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.entity.ModEntities;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class ContainmentControllerItem extends Item {
    public ContainmentControllerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, net.minecraft.world.InteractionHand hand) {
        if (!JurassicRebornBridge.isDinosaur(target)) return InteractionResult.PASS;
        if (!(player.level() instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;

        List<CaptureDroneEntity> nearby = serverLevel.getEntitiesOfClass(CaptureDroneEntity.class,
                target.getBoundingBox().inflate(40.0D, 18.0D, 40.0D), drone -> target.getUUID().equals(drone.getTargetUuid()));
        if (!nearby.isEmpty()) {
            CaptureDroneEntity active = nearby.get(0);
            if (active.getOwnerUuid() != null && !active.getOwnerUuid().equals(player.getUUID())) {
                player.sendSystemMessage(Component.literal("MANTAH CORP: This containment squad is assigned to another operator."));
                return InteractionResult.CONSUME;
            }
            UUID group = active.getGroupUuid();
            if (player.isCrouching()) {
                for (CaptureDroneEntity drone : nearby) {
                    if (group.equals(drone.getGroupUuid())) drone.setGasCommand(true);
                }
                player.sendSystemMessage(Component.literal("MANTAH CORP: SEDATIVE GAS ORDER SENT TO CONTAINMENT SQUAD."));
            } else {
                CaptureDroneEntity.releaseGroup(serverLevel, group, target.getUUID());
                player.sendSystemMessage(Component.literal("MANTAH CORP: Containment field released. Dinosaur control restored."));
            }
            return InteractionResult.CONSUME;
        }

        deploySquad(serverLevel, player, target, player.isCrouching());
        return InteractionResult.CONSUME;
    }

    public static void deploySquad(ServerLevel serverLevel, Player player, LivingEntity target, boolean gas) {
        UUID group = UUID.randomUUID();
        for (int corner = 0; corner < 4; corner++) {
            CaptureDroneEntity drone = new CaptureDroneEntity(ModEntities.CAPTURE_DRONE.get(), serverLevel);
            drone.assignMission(target, group, player.getUUID(), corner);
            drone.setGasCommand(gas);
            serverLevel.addFreshEntity(drone);
        }
        player.sendSystemMessage(Component.literal(gas
                ? "MANTAH CORP: Four-drone squad deployed with SEDATIVE GAS protocol."
                : "MANTAH CORP: Four-drone squad deployed. Use the controller on a destination block to transport."));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;

        CaptureDroneEntity nearest = serverLevel.getEntitiesOfClass(CaptureDroneEntity.class,
                        player.getBoundingBox().inflate(512.0D, 256.0D, 512.0D), drone -> player.getUUID().equals(drone.getOwnerUuid()))
                .stream().min(Comparator.comparingDouble(drone -> drone.distanceToSqr(player))).orElse(null);
        if (nearest == null || nearest.getGroupUuid() == null || nearest.getTargetUuid() == null) {
            player.sendSystemMessage(Component.literal("MANTAH CORP: No active containment squad under this operator's command."));
            return InteractionResult.CONSUME;
        }

        Entity targetEntity = serverLevel.getEntity(nearest.getTargetUuid());
        AABB squadArea = targetEntity instanceof LivingEntity target
                ? target.getBoundingBox().inflate(20.0D, 14.0D, 20.0D)
                : nearest.getBoundingBox().inflate(20.0D, 14.0D, 20.0D);
        List<CaptureDroneEntity> squad = serverLevel.getEntitiesOfClass(CaptureDroneEntity.class,
                squadArea, drone -> player.getUUID().equals(drone.getOwnerUuid())
                        && nearest.getGroupUuid().equals(drone.getGroupUuid()));
        if (squad.isEmpty()) {
            player.sendSystemMessage(Component.literal("MANTAH CORP: Containment squad signal unavailable. Move closer to the active target."));
            return InteractionResult.CONSUME;
        }

        BlockPos destination = context.getClickedPos().above();
        for (CaptureDroneEntity drone : squad) drone.setDestination(destination);
        player.sendSystemMessage(Component.literal("MANTAH CORP: TRANSPORT ROUTE UPLOADED for "
                + squad.size() + " drones: " + destination.getX() + ", " + destination.getY() + ", " + destination.getZ() + "."));
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }
}
