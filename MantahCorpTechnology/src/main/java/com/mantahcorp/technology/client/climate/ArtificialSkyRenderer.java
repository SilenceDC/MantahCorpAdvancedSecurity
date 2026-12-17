package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/**
 * The artificial sky. While the camera is inside a dome whose artificial sky is on, a sky dome (a
 * gradient from the horizon colour to the zenith colour) is drawn just inside the shell, followed by a
 * layer of Minecraft clouds. Because it is drawn right after the vanilla sky and before the world, the
 * terrain and mobs inside the dome are in front of it while everything outside the dome is hidden behind
 * it, and the glass is no longer visible from inside. Colours follow the dome's climate and weather
 * (clouds turn grey in the rain, sandstorms turn the sky tan, blizzards white).
 *
 * It draws nothing outside a dome, when the dome's artificial sky is off, or after any render error.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class ArtificialSkyRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation CLOUDS = ResourceLocation.withDefaultNamespace("textures/environment/clouds.png");
    private static final int SEGMENTS = 96;
    private static final int RINGS = 32;
    private static boolean failed;

    private ArtificialSkyRenderer() {}

    @SubscribeEvent
    public static void outline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) {
        var pos = event.getTarget().getBlockPos();
        var level = Minecraft.getInstance().level;
        if (level != null && PanelModel.hidden(pos)
                && level.getBlockState(pos).is(com.mantahcorp.technology.block.ModBlocks.DOME_PANEL.get())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (failed || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        if (!ClientDomeState.hasAnyDome()) {
            PanelModel.project(null);
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        ClientDomeState.weightAt(eye);
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null || !dome.sky() || !dome.shape().contains(eye.x, eye.y, eye.z)) {
            PanelModel.project(null);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        try {
            draw(event, level, dome);
            PanelModel.project(dome.shape());
        } catch (RuntimeException exception) {
            PanelModel.project(null);
            failed = true;
            LOGGER.error("The artificial sky was switched off after a rendering error", exception);
        }
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    private static void draw(RenderLevelStageEvent event, ClientLevel level, ClientDomeState.ClientDome dome) {
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        DomeShape shape = dome.shape();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float tick = event.getRenderTick() + partial;

        // Fixed projection behind the inner shell. Never resize the horizon with camera motion.
        double a = shape.radius() - 0.25;
        double b = shape.height() - 0.25;
        Vec3 zenith = ClimateRender.skyTarget(level, dome, partial);
        Vec3 horizon = ClimateRender.horizonTarget(level, dome, partial);
        Vec3 cloud = ClimateRender.cloudTarget(level, dome, partial);
        double rain = dome.active() ? ClientDomeState.rainNow() : 0.0;

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            // 1. The opaque sky dome.
            BufferBuilder sky = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int r = 0; r < RINGS; r++) {
                double phi0 = (Math.PI / 2.0) * r / RINGS;
                double phi1 = (Math.PI / 2.0) * (r + 1) / RINGS;
                double t0 = Math.pow(phi0 / (Math.PI / 2.0), 1.7);
                double t1 = Math.pow(phi1 / (Math.PI / 2.0), 1.7);
                float r0 = (float) lerp(zenith.x, horizon.x, t0);
                float g0 = (float) lerp(zenith.y, horizon.y, t0);
                float b0 = (float) lerp(zenith.z, horizon.z, t0);
                float r1 = (float) lerp(zenith.x, horizon.x, t1);
                float g1 = (float) lerp(zenith.y, horizon.y, t1);
                float b1 = (float) lerp(zenith.z, horizon.z, t1);
                for (int i = 0; i < SEGMENTS; i++) {
                    double th0 = 2.0 * Math.PI * i / SEGMENTS;
                    double th1 = 2.0 * Math.PI * (i + 1) / SEGMENTS;
                    vertex(sky, shape, cam, a, b, phi0, th0, r0, g0, b0);
                    vertex(sky, shape, cam, a, b, phi0, th1, r0, g0, b0);
                    vertex(sky, shape, cam, a, b, phi1, th1, r1, g1, b1);
                    vertex(sky, shape, cam, a, b, phi1, th0, r1, g1, b1);
                }
            }
            // Extend the horizon below the base to mask distant valleys and openings.
            float hr = (float) horizon.x, hg = (float) horizon.y, hb = (float) horizon.z;
            for (int i = 0; i < SEGMENTS; i++) {
                double t0 = 2 * Math.PI * i / SEGMENTS;
                double t1 = 2 * Math.PI * (i + 1) / SEGMENTS;
                vertex(sky, shape, cam, a, b, Math.PI / 2, t0, hr, hg, hb);
                vertex(sky, shape, cam, a, b, Math.PI / 2, t1, hr, hg, hb);
                Vec3 lower = cam.add(0, shape.height(), 0);
                vertex(sky, shape, lower, a, b, Math.PI / 2, t1, hr, hg, hb);
                vertex(sky, shape, lower, a, b, Math.PI / 2, t0, hr, hg, hb);
            }
            MeshData skyMesh = sky.build();
            if (skyMesh != null) {
                RenderSystem.disableBlend();
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(true);
                RenderSystem.disableCull();
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferUploader.drawWithShader(skyMesh);
            }

            // 2. Minecraft clouds, tinted by the climate and weather, drifting slowly.
            BufferBuilder clouds = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            double scale = 0.998;
            float baseAlpha = (float) Math.min(1.0, 0.85 + 0.15 * rain);
            for (int r = 0; r < RINGS; r++) {
                double phi0 = (Math.PI / 2.0) * r / RINGS;
                double phi1 = (Math.PI / 2.0) * (r + 1) / RINGS;
                float alpha0 = baseAlpha * fade(phi0 / (Math.PI / 2.0));
                float alpha1 = baseAlpha * fade(phi1 / (Math.PI / 2.0));
                if (alpha0 <= 0.01F && alpha1 <= 0.01F) {
                    continue;
                }
                for (int i = 0; i < SEGMENTS; i++) {
                    double th0 = 2.0 * Math.PI * i / SEGMENTS;
                    double th1 = 2.0 * Math.PI * (i + 1) / SEGMENTS;
                    cloudVertex(clouds, shape, cam, a * scale, b * scale, phi0, th0, tick, cloud, alpha0);
                    cloudVertex(clouds, shape, cam, a * scale, b * scale, phi0, th1, tick, cloud, alpha0);
                    cloudVertex(clouds, shape, cam, a * scale, b * scale, phi1, th1, tick, cloud, alpha1);
                    cloudVertex(clouds, shape, cam, a * scale, b * scale, phi1, th0, tick, cloud, alpha1);
                }
            }
            MeshData cloudMesh = clouds.build();
            if (cloudMesh != null) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.depthMask(false);
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, CLOUDS);
                BufferUploader.drawWithShader(cloudMesh);
            }
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /** Clouds are fullest high in the sky and fade out towards the horizon. */
    private static float fade(double t) {
        double x = Math.max(0.0, Math.min(1.0, (t - 0.55) / 0.42));
        double smooth = x * x * (3.0 - 2.0 * x);
        return (float) (1.0 - smooth);
    }

    private static void vertex(BufferBuilder buffer, DomeShape shape, Vec3 cam, double a, double b,
                               double phi, double theta, float red, float green, float blue) {
        double x = shape.cx() + a * Math.sin(phi) * Math.cos(theta) - cam.x;
        double y = shape.cy() + b * Math.cos(phi) - cam.y;
        double z = shape.cz() + a * Math.sin(phi) * Math.sin(theta) - cam.z;
        buffer.addVertex((float) x, (float) y, (float) z).setColor(red, green, blue, 1.0F);
    }

    private static void cloudVertex(BufferBuilder buffer, DomeShape shape, Vec3 cam, double a, double b,
                                    double phi, double theta, float tick, Vec3 colour, float alpha) {
        double lx = a * Math.sin(phi) * Math.cos(theta);
        double lz = a * Math.sin(phi) * Math.sin(theta);
        double x = shape.cx() + lx - cam.x;
        double y = shape.cy() + b * Math.cos(phi) - cam.y;
        double z = shape.cz() + lz - cam.z;
        float u = (float) (lx * 0.012 + tick * 0.0006);
        float v = (float) (lz * 0.012);
        buffer.addVertex((float) x, (float) y, (float) z).setUv(u, v)
                .setColor((float) colour.x, (float) colour.y, (float) colour.z, alpha);
    }
}
