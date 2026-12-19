package com.mantahcorp.technology.block;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeSavedData;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class SecurityDoorCommands {
    private SecurityDoorCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> commands() {
        return Commands.literal("door").then(Commands.argument("door", BlockPosArgument.blockPos())
                .executes(c -> update(c, door -> {}))
                .then(Commands.literal("open").executes(c -> update(c, door -> {
                    if (!door.setTarget(true)) throw error("locked");
                })))
                .then(Commands.literal("close").executes(c -> update(c, door -> door.setTarget(false))))
                .then(Commands.literal("lockdown").then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(c -> update(c, door -> door.setLockdown(BoolArgumentType.getBool(c, "enabled"))))))
                .then(Commands.literal("brad").then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(c -> update(c, door -> door.setBrad(BoolArgumentType.getBool(c, "enabled"))))))
                .then(Commands.literal("dinosaurs").then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(c -> update(c, door -> door.setDinosaurs(BoolArgumentType.getBool(c, "enabled"))))))
                .then(Commands.literal("issue").then(Commands.argument("recipient", EntityArgument.player())
                        .executes(c -> update(c, door -> {
                            ServerPlayer recipient = EntityArgument.getPlayer(c, "recipient");
                            ItemStack card = door.issue(recipient);
                            if (!recipient.getInventory().add(card)) throw error("inventory_full");
                        }))))
                .then(Commands.literal("revoke_cards").executes(c -> update(c, SecurityDoorController::revokeCards)))
                .then(Commands.literal("dome")
                        .then(Commands.literal("clear").executes(c -> update(c, door -> assign(c, door, null))))
                        .then(Commands.argument("id", UuidArgument.uuid()).suggests((c, result) -> {
                            ServerPlayer player = c.getSource().getPlayer();
                            if (player != null) {
                                for (var dome : DomeSavedData.get(player.serverLevel()).getDomes()) {
                                    String id = dome.id.toString();
                                    if (canManageDome(player, dome) && id.startsWith(result.getRemainingLowerCase())) {
                                        result.suggest(id, Component.literal(dome.name));
                                    }
                                }
                            }
                            return result.buildFuture();
                        }).executes(c -> update(c, door -> assign(c, door, UuidArgument.getUuid(c, "id")))))));
    }

    private static void assign(CommandContext<CommandSourceStack> context, SecurityDoorController door,
                               java.util.UUID id) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!door.isDomeEntrance()) throw error("entrance_only");
        if (id != null && !canManageDome(player, DomeSavedData.get(player.serverLevel()).find(id))) {
            throw error("dome_unavailable");
        }
        door.assignDome(id);
    }

    private static boolean canManageDome(ServerPlayer player, DomeSavedData.Record dome) {
        return dome != null && (player.hasPermissions(2) || player.getUUID().equals(dome.owner));
    }

    private static int update(CommandContext<CommandSourceStack> context, DoorAction action)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "door");
        SecurityDoorController door = SecurityDoorBlock.controller(source.getLevel(), pos);
        if (door == null) throw error("missing");
        if (!door.manages(player)) throw error("denied");
        action.run(door);
        source.sendSuccess(door::status, false);
        return 1;
    }

    private static CommandSyntaxException error(String key) {
        return new SimpleCommandExceptionType(Component.translatable("door.mantahcorptech." + key)).create();
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!SecurityDoorBlock.isSecurityDoor(event.getState())) return;
        var player = event.getPlayer();
        SecurityDoorController door = SecurityDoorBlock.controller(player.level(), event.getPos());
        if (event.getState().getBlock() instanceof ModularDoorBlock && door != null && !door.areaLoaded()) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("door.mantahcorptech.frame_unloaded"), true);
            return;
        }
        if (player.hasPermissions(2) || door != null && door.manages(player)) return;
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("door.mantahcorptech.denied"), true);
    }

    @FunctionalInterface
    private interface DoorAction {
        void run(SecurityDoorController door) throws CommandSyntaxException;
    }
}
