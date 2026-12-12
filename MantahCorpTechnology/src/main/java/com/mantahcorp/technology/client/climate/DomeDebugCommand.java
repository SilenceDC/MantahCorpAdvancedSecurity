package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.dome.climate.DebugClimate;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client-side debug command for the Phase 1 sky prototype. It only changes this client's
 * rendering. It never touches the world, the weather, the time or any server data.
 *
 *   /domedebug here [radius] [height]   put a virtual dome (no blocks) around where you stand
 *   /domedebug off                      remove it
 *   /domedebug preset <name>            tropical, rainforest, desert
 *   /domedebug input <name> <on|off>    fog_color, fog_range
 *   /domedebug status
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class DomeDebugCommand {
    private DomeDebugCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("domedebug")
                .then(Commands.literal("here")
                        .executes(context -> here(32, 24))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(12, 96))
                                .executes(context -> {
                                    int radius = IntegerArgumentType.getInteger(context, "radius");
                                    return here(radius, Math.min(24, radius));
                                })
                                .then(Commands.argument("height", IntegerArgumentType.integer(8, 96))
                                        .executes(context -> here(
                                                IntegerArgumentType.getInteger(context, "radius"),
                                                IntegerArgumentType.getInteger(context, "height"))))))
                .then(Commands.literal("off").executes(context -> {
                    ClientDomeState.clearDome();
                    say("Virtual dome removed. Rendering is vanilla again.");
                    return 1;
                }))
                .then(Commands.literal("preset")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            DebugClimate.Preset preset = DebugClimate.get(name);
                            if (preset == null) {
                                say("Unknown preset '" + name + "'. Available: " + DebugClimate.names());
                                return 0;
                            }
                            ClientDomeState.setPreset(preset);
                            say("Preset set to " + preset.name() + ".");
                            return 1;
                        })))
                .then(Commands.literal("input")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                                    String name = StringArgumentType.getString(context, "name");
                                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
                                    switch (name) {
                                        case "fog_color" -> ClientDomeState.setFogColorEnabled(enabled);
                                        case "fog_range" -> ClientDomeState.setFogRangeEnabled(enabled);
                                        default -> {
                                            say("Unknown input '" + name + "'. Available: fog_color, fog_range");
                                            return 0;
                                        }
                                    }
                                    say("Input " + name + " is now " + (enabled ? "ON" : "off") + ".");
                                    return 1;
                                }))))
                .then(Commands.literal("status").executes(context -> {
                    DomeShape dome = ClientDomeState.dome();
                    if (dome == null) {
                        say("No virtual dome. Rendering is vanilla. Use /domedebug here.");
                    } else {
                        say(String.format("Virtual dome at %.0f, %.0f, %.0f radius %.0f height %.0f, preset %s, fog_color %s, fog_range %s.",
                                dome.cx(), dome.cy(), dome.cz(), dome.radius(), dome.height(),
                                ClientDomeState.preset().name(),
                                ClientDomeState.fogColorEnabled() ? "ON" : "off",
                                ClientDomeState.fogRangeEnabled() ? "ON" : "off"));
                    }
                    return 1;
                })));
    }

    private static int here(int radius, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return 0;
        }
        Vec3 pos = minecraft.player.position();
        DomeShape shape = new DomeShape(pos.x, Math.floor(pos.y), pos.z, radius, height);
        ClientDomeState.setDome(shape);
        say(String.format("Virtual dome set around you: radius %.0f, height %.0f. No blocks were placed and the world is unchanged.",
                shape.radius(), shape.height()));
        return 1;
    }

    private static void say(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal("[Dome debug] " + message), false);
        }
    }
}
