package com.mantahcorp.technology;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.item.ContainmentControllerItem;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class ModCommands {
    private ModCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("mctech")
            .then(Commands.literal("follow").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.commandFollow(c.getSource().getPlayer())))))
            .then(Commands.literal("hold").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.commandHold(c.getSource().getPlayer())))))
            .then(Commands.literal("patrol").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.commandPatrol(c.getSource().getPlayer())))))
            .then(Commands.literal("recall").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> {
                    Player player = c.getSource().getPlayerOrException();
                    List<BradEntity> units = findBrads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), player);
                    units.forEach(BradEntity::discard);
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal("MANTAH CORP: Recalled " + units.size() + " BRAD-X unit(s)."));
                    return units.size();
                })))
            .then(Commands.literal("rename").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    return brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.setPatrolName(name, c.getSource().getPlayer()));
                }))))
            .then(Commands.literal("add").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("x", IntegerArgumentType.integer())
                .then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(c -> {
                    Player player = c.getSource().getPlayerOrException();
                    BlockPos pos = new BlockPos(IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z"));
                    if (player.blockPosition().distSqr(pos) > 96 * 96) {
                        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("MANTAH CORP: Waypoints must be within 96 blocks."));
                        return 0;
                    }
                    return brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.addPatrolWaypoint(pos, player));
                }))))))
            .then(Commands.literal("clear").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.clearPatrolWaypoints(c.getSource().getPlayer())))))
            .then(Commands.literal("remove").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("index", IntegerArgumentType.integer(0)).executes(c ->
                    brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"),
                        b -> b.removePatrolWaypoint(IntegerArgumentType.getInteger(c, "index"), c.getSource().getPlayer()))))))
            .then(Commands.literal("move").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("from", IntegerArgumentType.integer(0))
                .then(Commands.argument("to", IntegerArgumentType.integer(0)).executes(c ->
                    brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"),
                        b -> b.movePatrolWaypoint(IntegerArgumentType.getInteger(c, "from"), IntegerArgumentType.getInteger(c, "to"), c.getSource().getPlayer())))))))
            .then(Commands.literal("returndock").then(Commands.argument("id", IntegerArgumentType.integer())
                .executes(c -> brads(c.getSource(), IntegerArgumentType.getInteger(c, "id"), b -> b.commandReturnToDock(c.getSource().getPlayer())))))
            .then(Commands.literal("scan").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("target", IntegerArgumentType.integer()).executes(c ->
                    commandBradTarget(c.getSource(), IntegerArgumentType.getInteger(c, "id"),
                            IntegerArgumentType.getInteger(c, "target"), false)))))
            .then(Commands.literal("tranq").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("target", IntegerArgumentType.integer()).executes(c ->
                    commandBradTarget(c.getSource(), IntegerArgumentType.getInteger(c, "id"),
                            IntegerArgumentType.getInteger(c, "target"), true)))))
            .then(Commands.literal("recalldrones").executes(c -> recallDrones(c.getSource())))
            .then(Commands.literal("deploydrones").executes(c -> deployDrones(c.getSource())))
            .then(Commands.literal("deploy").then(Commands.argument("target", IntegerArgumentType.integer())
                .executes(c -> deployDronesOnTarget(c.getSource(), IntegerArgumentType.getInteger(c, "target")))))
            .then(Commands.literal("dronegoto").then(Commands.argument("id", IntegerArgumentType.integer())
                .then(Commands.argument("x", IntegerArgumentType.integer())
                .then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(c ->
                    moveDroneSquads(c.getSource(),
                        IntegerArgumentType.getInteger(c, "id"),
                        new BlockPos(IntegerArgumentType.getInteger(c, "x"),
                            IntegerArgumentType.getInteger(c, "y"),
                            IntegerArgumentType.getInteger(c, "z")))))))));
        event.getDispatcher().register(root);
    }

    private static int brads(CommandSourceStack source, int id, Consumer<BradEntity> action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        List<BradEntity> units = findBrads(source, id, player);
        for (BradEntity unit : units) action.accept(unit);
        return units.size();
    }

    private static List<BradEntity> findBrads(CommandSourceStack source, int id, Player player) {
        ServerLevel level = source.getLevel();
        if (id == -1) return level.getEntitiesOfClass(BradEntity.class, player.getBoundingBox().inflate(96.0D), b -> b.isOwnedBy(player));
        var entity = level.getEntity(id);
        return entity instanceof BradEntity brad && brad.isOwnedBy(player) ? List.of(brad) : List.of();
    }

    private static int commandBradTarget(CommandSourceStack source, int bradId, int targetId, boolean tranquilize)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<BradEntity> units = findBrads(source, bradId, player);
        var entity = level.getEntity(targetId);
        if (units.isEmpty()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "MANTAH CORP: No owned BRAD is available for this medical order."));
            return 0;
        }
        if (!(entity instanceof LivingEntity target) || !target.isAlive()
                || !JurassicRebornBridge.isDinosaur(target)
                || player.distanceToSqr(target) > 96.0D * 96.0D) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "MANTAH CORP: Selected dinosaur is unavailable or outside the 96-block command range."));
            return 0;
        }
        BradEntity brad = units.stream()
                .min((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)))
                .orElse(null);
        if (brad == null) return 0;
        if (tranquilize) brad.commandSleep(target, player);
        else brad.commandScan(target, player);
        return 1;
    }

    private static int recallDrones(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<CaptureDroneEntity> drones = level.getEntitiesOfClass(CaptureDroneEntity.class,
                player.getBoundingBox().inflate(512.0D, 256.0D, 512.0D), d -> player.getUUID().equals(d.getOwnerUuid()));
        Set<UUID> groups = new HashSet<>();
        for (CaptureDroneEntity drone : drones) if (drone.getGroupUuid() != null) groups.add(drone.getGroupUuid());
        Set<UUID> released = new HashSet<>();
        for (CaptureDroneEntity drone : drones) {
            if (drone.getGroupUuid() != null && drone.getTargetUuid() != null) {
                if (released.add(drone.getGroupUuid()))
                    CaptureDroneEntity.releaseGroup(level, drone.getGroupUuid(), drone.getTargetUuid());
            } else drone.discard();
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("MANTAH CORP: Recalled " + drones.size() + " containment drone(s) across " + groups.size() + " squad(s)."));
        return drones.size();
    }

    private static int moveDroneSquads(CommandSourceStack source, int droneId, BlockPos destination)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<CaptureDroneEntity> owned = level.getEntitiesOfClass(CaptureDroneEntity.class,
                player.getBoundingBox().inflate(512.0D, 256.0D, 512.0D),
                drone -> player.getUUID().equals(drone.getOwnerUuid()));
        UUID selectedGroup = null;
        if (droneId >= 0) {
            var entity = level.getEntity(droneId);
            if (!(entity instanceof CaptureDroneEntity selected)
                    || !player.getUUID().equals(selected.getOwnerUuid())) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "MANTAH CORP: Selected drone is not under your command."));
                return 0;
            }
            selectedGroup = selected.getGroupUuid();
        }
        int assigned = 0;
        for (CaptureDroneEntity drone : owned) {
            if (drone.getGroupUuid() != null && (droneId == -1 || drone.getGroupUuid().equals(selectedGroup))) {
                drone.setDestination(destination);
                assigned++;
            }
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "MANTAH CORP: NAVIGATION ORDER UPLOADED. " + assigned + " drone(s) assigned to "
                        + destination.getX() + ", " + destination.getY() + ", " + destination.getZ() + "."));
        return assigned;
    }

    private static int deployDronesOnTarget(CommandSourceStack source, int targetId) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        var entity = level.getEntity(targetId);
        if (!(entity instanceof LivingEntity target) || !target.isAlive()
                || !JurassicRebornBridge.isDinosaur(target)
                || player.distanceToSqr(target) > 80.0D * 80.0D) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "MANTAH CORP: Selected dinosaur is unavailable or outside the 80-block deployment radius."));
            return 0;
        }
        boolean active = level.getEntitiesOfClass(CaptureDroneEntity.class,
                target.getBoundingBox().inflate(12.0D, 8.0D, 12.0D),
                d -> player.getUUID().equals(d.getOwnerUuid()) && target.getUUID().equals(d.getTargetUuid())).size() >= 4;
        if (active) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "MANTAH CORP: This dinosaur already has your active containment squad."));
            return 0;
        }
        ContainmentControllerItem.deploySquad(level, player, target, false);
        return 4;
    }

    private static int deployDrones(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Player player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(64.0D));
        AABB search = player.getBoundingBox().expandTowards(player.getLookAngle().scale(64.0D)).inflate(3.0D);
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, search,
                e -> e.isAlive() && JurassicRebornBridge.isDinosaur(e) && e.getBoundingBox().inflate(0.25D).clip(start, end).isPresent())
                .stream().min((a, b) -> Double.compare(player.distanceToSqr(a), player.distanceToSqr(b))).orElse(null);
        if (target == null) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("MANTAH CORP: Aim directly at a Jurassic Reborn dinosaur within 64 blocks to deploy a drone squad."));
            return 0;
        }
        boolean active = level.getEntitiesOfClass(CaptureDroneEntity.class, target.getBoundingBox().inflate(40.0D, 18.0D, 40.0D),
                d -> player.getUUID().equals(d.getOwnerUuid()) && target.getUUID().equals(d.getTargetUuid())).size() >= 4;
        if (active) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("MANTAH CORP: This dinosaur already has your active containment squad."));
            return 0;
        }
        ContainmentControllerItem.deploySquad(level, player, target, false);
        return 4;
    }
}
