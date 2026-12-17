package com.mantahcorp.technology.dome.build;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeSavedData;
import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import com.mantahcorp.technology.network.DomeNetwork;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Dome commands under the existing /mctech command, registered as a separate branch so the
 * existing /mctech commands are not touched.
 *
 * Operators (permission level 2):
 *   /mctech dome build [radius] [height]   build a dome shell centred on where you stand (up to 128)
 *   /mctech dome resume                    continue or repair the dome (skips blocks already placed)
 *   /mctech dome remove                    erase the dome's own blocks and delete its record
 * Operators and the player who built the dome:
 *   /mctech dome climate <tropical|rainforest|desert|arctic>
 *   /mctech dome weather <clear|rain|storm>   (a storm is a sandstorm in the desert and a blizzard in the arctic)
 *   /mctech dome active <true|false>          climate and weather inside the dome on or off
 *   /mctech dome sky <true|false>             artificial sky on (sky with clouds, glass hidden) or off (plain glass dome)
 * Anyone:
 *   /mctech dome status
 *
 * Climate and weather only ever change what is drawn inside the dome. They never change the
 * world's weather or time.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class DomeCommands {
    public static final int MAX_SIZE = 128;

    private DomeCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mctech")
                .then(Commands.literal("dome")
                        .then(Commands.literal("build")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> build(context.getSource(), 32, 24))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(12, MAX_SIZE))
                                        .executes(context -> {
                                            int radius = IntegerArgumentType.getInteger(context, "radius");
                                            return build(context.getSource(), radius, Math.min(24, radius));
                                        })
                                        .then(Commands.argument("height", IntegerArgumentType.integer(8, MAX_SIZE))
                                                .executes(context -> build(context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "radius"),
                                                        IntegerArgumentType.getInteger(context, "height"))))))
                        .then(Commands.literal("status").executes(context -> status(context.getSource())))
                        .then(Commands.literal("resume")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> resume(context.getSource())))
                        .then(Commands.literal("remove")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> remove(context.getSource())))
                        .then(Commands.literal("climate")
                                .then(Commands.argument("preset", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(ClimatePreset.names(), builder))
                                        .executes(context -> setClimate(context.getSource(),
                                                StringArgumentType.getString(context, "preset")))))
                        .then(Commands.literal("weather")
                                .then(Commands.argument("mode", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(WeatherMode.names(), builder))
                                        .executes(context -> setWeather(context.getSource(),
                                                StringArgumentType.getString(context, "mode")))))
                        .then(Commands.literal("active")
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(context -> setActive(context.getSource(),
                                                BoolArgumentType.getBool(context, "enabled")))))
                        .then(Commands.literal("wind")
                                .then(Commands.argument("degrees", IntegerArgumentType.integer(0, 360))
                                        .executes(c -> setWind(c.getSource(), IntegerArgumentType.getInteger(c, "degrees")))))
                        .then(Commands.literal("sky")
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(context -> setSky(context.getSource(),
                                                BoolArgumentType.getBool(context, "enabled")))))));
    }

    private static boolean canControl(CommandSourceStack source, DomeSavedData.Record record) {
        if (source.hasPermission(2)) {
            return true;
        }
        return record.owner != null && source.getEntity() instanceof ServerPlayer player
                && player.getUUID().equals(record.owner);
    }

    private static DomeSavedData.Record controllable(CommandSourceStack source) {
        DomeSavedData data = DomeSavedData.get(source.getLevel());
        if (data.getDomes().isEmpty()) {
            source.sendFailure(Component.literal("There is no dome in this world."));
            return null;
        }
        DomeSavedData.Record record = data.getDomes().get(0);
        if (!DomeSavedData.STATUS_READY.equals(record.status)) {
            source.sendFailure(Component.literal("The dome is not finished yet (status " + record.status + ")."));
            return null;
        }
        if (!canControl(source, record)) {
            source.sendFailure(Component.literal("Only the player who built the dome, or an operator, can change its climate."));
            return null;
        }
        return record;
    }

    private static int setClimate(CommandSourceStack source, String name) {
        ClimatePreset preset = ClimatePreset.byName(name);
        if (preset == null) {
            source.sendFailure(Component.literal("Unknown climate '" + name + "'. Available: " + String.join(", ", ClimatePreset.names())));
            return 0;
        }
        DomeSavedData.Record record = controllable(source);
        if (record == null) {
            return 0;
        }
        record.preset = preset.id;
        DomeSavedData.get(source.getLevel()).touch();
        DomeNetwork.broadcast(source.getLevel());
        source.sendSuccess(() -> Component.literal("Dome climate set to " + preset.id + ". This only affects the inside of the dome."), true);
        return 1;
    }

    private static int setWeather(CommandSourceStack source, String name) {
        WeatherMode mode = WeatherMode.byName(name);
        if (mode == null) {
            source.sendFailure(Component.literal("Unknown weather '" + name + "'. Available: " + String.join(", ", WeatherMode.names())));
            return 0;
        }
        DomeSavedData.Record record = controllable(source);
        if (record == null) {
            return 0;
        }
        record.weather = mode.id;
        DomeSavedData.get(source.getLevel()).touch();
        DomeNetwork.broadcast(source.getLevel());
        source.sendSuccess(() -> Component.literal("Dome weather set to " + mode.id + ". The weather outside the dome is not changed."), true);
        return 1;
    }

    private static int setActive(CommandSourceStack source, boolean enabled) {
        DomeSavedData.Record record = controllable(source);
        if (record == null) {
            return 0;
        }
        record.active = enabled;
        DomeSavedData.get(source.getLevel()).touch();
        DomeNetwork.broadcast(source.getLevel());
        source.sendSuccess(() -> Component.literal("Dome climate is now " + (enabled ? "ON" : "OFF") + "."), true);
        return 1;
    }

    private static int setWind(CommandSourceStack source, int degrees) {
        DomeSavedData.Record record = controllable(source);
        if (record == null) return 0;
        record.wind = degrees;
        DomeSavedData.get(source.getLevel()).touch();
        DomeNetwork.broadcast(source.getLevel());
        source.sendSuccess(() -> Component.literal("Precipitation from " + degrees + "°"), false);
        return 1;
    }

    private static int setSky(CommandSourceStack source, boolean enabled) {
        DomeSavedData.Record record = controllable(source);
        if (record == null) {
            return 0;
        }
        record.sky = enabled;
        DomeSavedData.get(source.getLevel()).touch();
        DomeNetwork.broadcast(source.getLevel());
        source.sendSuccess(() -> Component.literal("Artificial sky is now " + (enabled
                ? "ON: the inside shows a sky with clouds and the glass is hidden."
                : "OFF: the dome is a plain glass dome and you can see outside.")), true);
        return 1;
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
        DomeSavedData.Record record = data.add(centre.getX(), centre.getY(), centre.getZ(), radius, height, player.getUUID());
        DomeManager.start(new DomeBuildJob(level.dimension(), centre, radius, height,
                DomeBuildJob.Mode.BUILD, record.id, player.getUUID()));
        source.sendSuccess(() -> Component.literal("Building a dome of radius " + radius + " and height " + height
                + " around you, " + DomeBuildJob.BLOCKS_PER_TICK + " blocks per tick. Stay within the loaded area; it pauses if chunks unload. "
                + "Air, plants, fluids and trees in the way are replaced; terrain is left alone."
                + (radius > 64 ? " A dome this large can take a few minutes." : "")), true);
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
                    + " Climate " + record.presetEnum().id + ", weather " + record.weatherEnum().id
                    + ", " + (record.active ? "ON" : "OFF") + ", artificial sky " + (record.sky ? "ON" : "OFF") + "."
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
        DomeNetwork.broadcast(level);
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
        DomeNetwork.broadcast(level);
        DomeManager.start(new DomeBuildJob(level.dimension(), new BlockPos(record.x, record.y, record.z),
                record.radius, record.height, DomeBuildJob.Mode.REMOVE, record.id, player.getUUID()));
        source.sendSuccess(() -> Component.literal("Removing the dome. Only the dome's own blocks are erased."), true);
        return 1;
    }
}
