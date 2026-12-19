package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Client hooks for the dome climate: fog colour and distance (events) and the debug overlay (GUI). Sky and
 * cloud colour are handled by the mixin in the mixin package and by the artificial sky renderer. With no
 * dome known, or a weight of 0, every handler returns before changing anything.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class ClimateHooks {
    private ClimateHooks() {}

    private static float lerp(float from, float to, double weight) {
        return (float) (from + (to - from) * weight);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        long start = System.nanoTime();
        ClientDomeState.weightAt(event.getCamera().getPosition());
        double weight = ClientDomeState.climateWeight();
        if (weight > 0.0 && ClientDomeState.enabled("fog_color")) {
            ClientLevel level = Minecraft.getInstance().level;
            float[] target = ClimateRender.fogColor(level, (float) event.getPartialTick());
            if (target != null) {
                event.setRed(lerp(event.getRed(), target[0], weight));
                event.setGreen(lerp(event.getGreen(), target[1], weight));
                event.setBlue(lerp(event.getBlue(), target[2], weight));
            }
        }
        ClientDomeState.recordHookNanos(System.nanoTime() - start);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        // Leave underwater and lava fog completely alone.
        if (event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        long start = System.nanoTime();
        ClientDomeState.weightAt(event.getCamera().getPosition());
        double weight = ClientDomeState.climateWeight();
        if (weight > 0.0 && ClientDomeState.enabled("fog_range")) {
            float[] multipliers = ClimateRender.fogMultipliers();
            if (multipliers != null) {
                float near = event.getNearPlaneDistance();
                float far = event.getFarPlaneDistance();
                event.setNearPlaneDistance(lerp(near, near * multipliers[0], weight));
                event.setFarPlaneDistance(lerp(far, far * multipliers[1], weight));
                // The event must be cancelled for the new distances to take effect.
                event.setCanceled(true);
            }
        }
        ClientDomeState.recordHookNanos(System.nanoTime() - start);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        double weight = ClientDomeState.weightAt(camera);
        GuiGraphics graphics = event.getGuiGraphics();

        // The flat on-screen dinosaur panels are off by default: the big screen in the sky replaces them.
        if (ClientDomeState.enabled("hud")) {
            ObservationHud.render(graphics, minecraft);
        }

        if (ClientDomeState.virtualDome() != null) {
            ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
            int x = 4;
            int y = 4;
            int color = 0xFFFFFFFF;
            graphics.drawString(minecraft.font, String.format("DOME DEBUG  w=%.2f  target=%.2f", weight, ClientDomeState.lastTarget()), x, y, color, true);
            graphics.drawString(minecraft.font, dome == null ? "outside" : "climate: " + dome.preset().id + "  weather: " + dome.weather().id, x, y + 10, color, true);
            graphics.drawString(minecraft.font, String.format("rain %.2f  thunder %.2f", ClientDomeState.rainNow(), ClientDomeState.thunderNow()), x, y + 20, color, true);
            graphics.drawString(minecraft.font, String.format("hook cost: %.1f us/frame (avg)", ClientDomeState.hookMicros()), x, y + 30, color, true);
        }
    }
}
