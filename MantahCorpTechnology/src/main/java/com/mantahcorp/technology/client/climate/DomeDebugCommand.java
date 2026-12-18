package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import java.util.UUID;

/**
 * Client-side debug and observation commands. They only change this client's rendering.
 *
 *   /domedebug here [radius] [height]    virtual dome (no blocks) around where you stand
 *   /domedebug off | status
 *   /domedebug climate <name>            tropical, rainforest, desert, arctic
 *   /domedebug weather <name>            clear, rain, storm
 *   /domedebug input <name> <on|off>     sky, clouds, rain, fog_color, fog_range, particles, particlerain
 *   /domeobserve                         add the dinosaur you are looking at (up to 3)
 *   /domeobserve clear
 *
 * "particlerain" is an experimental mode, off by default: it makes the game report rain inside the dome
 * so the Particle Rain mod can draw the weather, and switches this mod's own rain and snow off.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class DomeDebugCommand {
    private DomeDebugCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("domedebug")
                .then(Commands.literal("here")
                        .executes(context -> here(32, 24))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(12, 128))
                                .executes(context -> {
                                    int radius = IntegerArgumentType.getInteger(context, "radius");
                                    return here(radius, Math.min(24, radius));
                                })
                                .then(Commands.argument("height", IntegerArgumentType.integer(8, 128))
                                        .executes(context -> here(
                                                IntegerArgumentType.getInteger(context, "radius"),
                                                IntegerArgumentType.getInteger(context, "height"))))))
                .then(Commands.literal("off").executes(context -> {
                    ClientDomeState.setVirtual(null);
                    say("Virtual dome removed.");
                    return 1;
                }))
                .then(Commands.literal("climate")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(context -> {
                            ClimatePreset preset = ClimatePreset.byName(StringArgumentType.getString(context, "name"));
                            if (preset == null) {
                                say("Unknown climate. Available: " + String.join(", ", ClimatePreset.names()));
                                return 0;
                            }
                            return changeVirtual(preset, null);
                        })))
                .then(Commands.literal("weather")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(context -> {
                            WeatherMode mode = WeatherMode.byName(StringArgumentType.getString(context, "name"));
                            if (mode == null) {
                                say("Unknown weather. Available: " + String.join(", ", WeatherMode.names()));
                                return 0;
                            }
                            return changeVirtual(null, mode);
                        })))
                .then(Commands.literal("input")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                                    String name = StringArgumentType.getString(context, "name");
                                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
                                    switch (name) {
                                        case "sky", "clouds", "rain", "fog_color", "fog_range", "particles", "particlerain" -> ClientDomeState.setEnabled(name, enabled);
                                        default -> {
                                            say("Unknown input. Available: sky, clouds, rain, fog_color, fog_range, particles, particlerain");
                                            return 0;
                                        }
                                    }
                                    say("Input " + name + " is now " + (enabled ? "ON" : "off") + ".");
                                    return 1;
                                }))))
                .then(Commands.literal("status").executes(context -> {
                    ClientDomeState.ClientDome dome = ClientDomeState.virtualDome();
                    if (dome == null) {
                        say("No virtual dome. Real domes come from the server.");
                    } else {
                        DomeShape shape = dome.shape();
                        say(String.format("Virtual dome at %.0f, %.0f, %.0f radius %.0f height %.0f, climate %s, weather %s.",
                                shape.cx(), shape.cy(), shape.cz(), shape.radius(), shape.height(), dome.preset().id, dome.weather().id));
                    }
                    return 1;
                })));

        event.getDispatcher().register(Commands.literal("domeobserve")
                .executes(context -> observeAimed())
                .then(Commands.literal("clear").executes(context -> {
                    DomeObservation.clear();
                    say("Observation list cleared.");
                    return 1;
                })));
    }

    private static int changeVirtual(ClimatePreset preset, WeatherMode mode) {
        ClientDomeState.ClientDome dome = ClientDomeState.virtualDome();
        if (dome == null) {
            say("Create a virtual dome first with /domedebug here.");
            return 0;
        }
        ClientDomeState.setVirtual(new ClientDomeState.ClientDome(dome.id(), dome.shape(),
                preset != null ? preset : dome.preset(), mode != null ? mode : dome.weather(), true, true));
        say("Virtual dome updated.");
        return 1;
    }

    private static int here(int radius, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return 0;
        }
        Vec3 pos = minecraft.player.position();
        DomeShape shape = new DomeShape(pos.x, Math.floor(pos.y), pos.z, radius, height);
        ClientDomeState.ClientDome previous = ClientDomeState.virtualDome();
        ClientDomeState.setVirtual(new ClientDomeState.ClientDome(UUID.randomUUID(), shape,
                previous != null ? previous.preset() : ClimatePreset.TROPICAL,
                previous != null ? previous.weather() : WeatherMode.CLEAR, true, true));
        say(String.format("Virtual dome set around you: radius %.0f, height %.0f. No blocks were placed and the world is unchanged.",
                shape.radius(), shape.height()));
        return 1;
    }

    private static int observeAimed() {
        Minecraft minecraft = Minecraft.getInstance();
        Entity target = minecraft.crosshairPickEntity;
        if (!(target instanceof LivingEntity living) || !JurassicRebornBridge.isDinosaur(living)) {
            say("Look at a dinosaur first.");
            return 0;
        }
        if (DomeObservation.isSelected(living.getId())) {
            DomeObservation.toggle(living.getId());
            say("Stopped watching " + DomeObservation.displayName(living) + ".");
            return 1;
        }
        if (!DomeObservation.toggle(living.getId())) {
            say("You can watch up to " + DomeObservation.MAX + " dinosaurs. Use /domeobserve clear first.");
            return 0;
        }
        say("Now watching " + DomeObservation.displayName(living) + " on the dome sky.");
        return 1;
    }

    private static void say(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal("[Dome] " + message), false);
        }
    }
}
