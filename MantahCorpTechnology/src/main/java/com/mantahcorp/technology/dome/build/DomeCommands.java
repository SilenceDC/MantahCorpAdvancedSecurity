package com.mantahcorp.technology.dome.build;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeSavedData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator commands (permission level 2) added under the existing /mctech command. They are
 * registered as a separate branch, so the existing /mctech commands are not touched.
 *
 *   /mctech dome build [radius] [height]   build a dome shell centred on where you stand
 *   /mctech dome status
 *   /mctech dome resume                    continue or repair the dome (skips blocks already placed)
 *   /mctech dome remove                    erase the dome's own blocks and delete its record
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class DomeCommands {
    private DomeCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mctech")
                .then(Commands.literal("dome")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("build")
                                .executes(context -> build(context.getSource(), 32, 24))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(12, 64))
                                        .executes(context -> {
                                            int radius = IntegerArgumentType.getInteger(context, "radius");
                                            return build(context.getSource(), radius, Math.min(24, radius));
                                        })
                                        .then(Commands.argument("height", IntegerArgumentType.integer(8, 64))
                                                .executes(context -> build(context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "radius"),
                                                        IntegerArgumentType.getInteger(context, "height"))))))
                        .then(Commands.literal("status").executes(context -> status(context.getSource())))
                        .then(Commands.literal("resume").executes(context -> resume(context.getSource())))
                        .then(Commands.literal("remove").executes(context -> remove(context.getSource())))));
    }

    private static int build(CommandSourceStack source, int radius, int height) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        if (level.dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("Domes can only be built in the Overworld in this version."));
            return 0;
        }
        if (height > radius) {
            source.sendFailure(Component.literal("The height cannot be larger than the radius."));
            return 0;
        }
        DomeSavedData data = DomeSavedData.get(level);
        if (!data.getDomes().isEmpty()) {
            source.sendFailure(Component.literal("A dome already exists in this world (limit is one). Use /mctech dome status, or /mctech dome remove first."));
            return 0;
        }
        if (DomeManager.job() != null) {
            source.sendFailure(Component.literal("A dome job is already running."));
            return 0;
        }
        BlockPos centre = player.blockPosition();
        if (centre.getY() + height >= level.getMaxBuildHeight()) {
            source.sendFailure(Component.literal("There is not enough build height above you for a dome that tall."));
            return 0;
        }
        DomeSavedData.Record record = data.add(centre.getX(), centre.getY(), centre.getZ(), radius, height);
        DomeManager.start(new DomeBuildJob(level.dimension(), centre, radius, height,
                DomeBuildJob.Mode.BUILD, record.id, player.getUUID()));
        source.sendSuccess(() -> Component.literal("Building a dome of radius " + radius + " and height " + height
                + " around you, " + DomeBuildJob.BLOCKS_PER_TICK + " blocks per tick. Stay within the loaded area; it pauses if chunks unload. "
                + "Only air and replaceable blocks are replaced, so build on flat, clear ground."), true);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        DomeSavedData data = DomeSavedData.get(level);
        if (data.getDomes().isEmpty()) {
            source.sendSuccess(() -> Component.literal("No dome exists in this world."), false);
            return 1;
        }
        for (DomeSavedData.Record record : data.getDomes()) {
            DomeBuildJob job = DomeManager.job();
            String progress = job != null && job.domeId().equals(record.id)
                    ? " Job running: " + job.percent() + "%" + (job.waitingForChunk() ? " (paused, waiting for chunks)" : "") + "."
                    : "";
            source.sendSuccess(() -> Component.literal("Dome at " + record.x + ", " + record.y + ", " + record.z
                    + " radius " + record.radius + " height " + record.height + ". Status: " + record.status + "."
                    + " Placed " + record.placed + ", blocked positions " + record.skipped + "." + progress), false);
        }
        return 1;
    }

    private static int resume(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        DomeSavedData data = DomeSavedData.get(level);
        if (data.getDomes().isEmpty()) {
            source.sendFailure(Component.literal("There is no dome to resume."));
            return 0;
        }
        if (DomeManager.job() != null) {
            source.sendFailure(Component.literal("A dome job is already running."));
            return 0;
        }
        DomeSavedData.Record record = data.getDomes().get(0);
        record.status = DomeSavedData.STATUS_BUILDING;
        data.touch();
        DomeManager.start(new DomeBuildJob(level.dimension(), new BlockPos(record.x, record.y, record.z),
                record.radius, record.height, DomeBuildJob.Mode.BUILD, record.id, player.getUUID()));
        source.sendSuccess(() -> Component.literal("Resuming the dome. Blocks that are already there are skipped, missing ones are placed."), true);
        return 1;
    }

    private static int remove(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        DomeSavedData data = DomeSavedData.get(level);
        if (data.getDomes().isEmpty()) {
            source.sendFailure(Component.literal("There is no dome to remove."));
            return 0;
        }
        if (DomeManager.job() != null) {
            source.sendFailure(Component.literal("A dome job is already running."));
            return 0;
        }
        DomeSavedData.Record record = data.getDomes().get(0);
        record.status = DomeSavedData.STATUS_REMOVING;
        data.touch();
        DomeManager.start(new DomeBuildJob(level.dimension(), new BlockPos(record.x, record.y, record.z),
                record.radius, record.height, DomeBuildJob.Mode.REMOVE, record.id, player.getUUID()));
        source.sendSuccess(() -> Component.literal("Removing the dome. Only the dome's own blocks are erased."), true);
        return 1;
    }
}
