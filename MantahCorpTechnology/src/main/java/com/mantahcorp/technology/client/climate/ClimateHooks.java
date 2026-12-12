package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.climate.DebugClimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Phase 1 sky prototype hooks (client only). Layer A inputs that vanilla already reads:
 * fog colour and fog distances, blended by the eased dome weight.
 *
 * Not yet implemented in this step: sky colour, clouds, rain, lightmap and time-of-day inputs.
 * With no virtual dome, or a weight of 0, every handler returns before changing anything.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class ClimateHooks {
    private ClimateHooks() {}

    private static float lerp(float from, float to, double weight) {
        return (float) (from + (to - from) * weight);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!ClientDomeState.isActive()) {
            return;
        }
        long start = System.nanoTime();
        double weight = ClientDomeState.weightAt(event.getCamera().getPosition());
        if (weight > 0.0 && ClientDomeState.fogColorEnabled()) {
            DebugClimate.Preset preset = ClientDomeState.preset();
            event.setRed(lerp(event.getRed(), preset.fogR(), weight));
            event.setGreen(lerp(event.getGreen(), preset.fogG(), weight));
            event.setBlue(lerp(event.getBlue(), preset.fogB(), weight));
        }
        ClientDomeState.recordHookNanos(System.nanoTime() - start);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!ClientDomeState.isActive()) {
            return;
        }
        // Leave underwater and lava fog completely alone.
        if (event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        long start = System.nanoTime();
        double weight = ClientDomeState.weightAt(event.getCamera().getPosition());
        if (weight > 0.0 && ClientDomeState.fogRangeEnabled()) {
            DebugClimate.Preset preset = ClientDomeState.preset();
            float near = event.getNearPlaneDistance();
            float far = event.getFarPlaneDistance();
            event.setNearPlaneDistance(lerp(near, near * preset.fogNearMul(), weight));
            event.setFarPlaneDistance(lerp(far, far * preset.fogFarMul(), weight));
            // The event must be cancelled for the new distances to take effect.
            event.setCanceled(true);
        }
        ClientDomeState.recordHookNanos(System.nanoTime() - start);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!ClientDomeState.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        double weight = ClientDomeState.weightAt(camera);

        GuiGraphics graphics = event.getGuiGraphics();
        int x = 4;
        int y = 4;
        int color = 0xFFFFFFFF;
        graphics.drawString(minecraft.font, String.format("DOME DEBUG  w=%.2f  target=%.2f", weight, ClientDomeState.lastTarget()), x, y, color, true);
        graphics.drawString(minecraft.font, "preset: " + ClientDomeState.preset().name(), x, y + 10, color, true);
        graphics.drawString(minecraft.font, "fog_color: " + (ClientDomeState.fogColorEnabled() ? "ON" : "off")
                + "   fog_range: " + (ClientDomeState.fogRangeEnabled() ? "ON" : "off"), x, y + 20, color, true);
        graphics.drawString(minecraft.font, String.format("hook cost: %.1f us/frame (avg)", ClientDomeState.hookMicros()), x, y + 30, color, true);
        graphics.drawString(minecraft.font, "sky colour / clouds / rain: not implemented yet", x, y + 40, 0xFFFFAA00, true);
    }
}
