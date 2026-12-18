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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/** Draw vanilla clouds behind the dome, then mask exterior terrain without painting over the sky. */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class ArtificialSkyRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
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

    private static void draw(RenderLevelStageEvent event, ClientLevel level, ClientDomeState.ClientDome dome) {
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        DomeShape shape = dome.shape();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCloudsType() != net.minecraft.client.CloudStatus.OFF) {
            drawClouds(event, dome, cam, level, partial);
        }

        // Fixed projection behind the inner shell. Never resize the horizon with camera motion.
        double a = shape.radius() - 0.25;
        double b = shape.height() - 0.25;
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            // Only write the depth of the shell. Preserve the sun, moon, stars and sky colors.
            BufferBuilder sky = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int r = 0; r < RINGS; r++) {
                double phi0 = (Math.PI / 2.0) * r / RINGS;
                double phi1 = (Math.PI / 2.0) * (r + 1) / RINGS;
                for (int i = 0; i < SEGMENTS; i++) {
                    double th0 = 2.0 * Math.PI * i / SEGMENTS;
                    double th1 = 2.0 * Math.PI * (i + 1) / SEGMENTS;
                    vertex(sky, shape, cam, a, b, phi0, th0);
                    vertex(sky, shape, cam, a, b, phi0, th1);
                    vertex(sky, shape, cam, a, b, phi1, th1);
                    vertex(sky, shape, cam, a, b, phi1, th0);
                }
            }
            // Extend the horizon below the base to mask distant valleys and openings.
            for (int i = 0; i < SEGMENTS; i++) {
                double t0 = 2 * Math.PI * i / SEGMENTS;
                double t1 = 2 * Math.PI * (i + 1) / SEGMENTS;
                vertex(sky, shape, cam, a, b, Math.PI / 2, t0);
                vertex(sky, shape, cam, a, b, Math.PI / 2, t1);
                Vec3 lower = cam.add(0, shape.height(), 0);
                vertex(sky, shape, lower, a, b, Math.PI / 2, t1);
                vertex(sky, shape, lower, a, b, Math.PI / 2, t0);
            }
            MeshData skyMesh = sky.build();
            if (skyMesh != null) {
                RenderSystem.disableBlend();
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(true);
                RenderSystem.disableCull();
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                RenderSystem.colorMask(false, false, false, false);
                BufferUploader.drawWithShader(skyMesh);
            }

        } finally {
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /** Project the vanilla cloud texture on a flat layer just above the roof. */
    private static void drawClouds(RenderLevelStageEvent event, ClientDomeState.ClientDome dome,
                                   Vec3 camera, ClientLevel level, float partial) {
        DomeShape shape = dome.shape();
        float y = (float)(shape.cy() + shape.height() + 8 - camera.y);
        float extent = (float)(shape.radius() * 2 + 96);
        double drift = (event.getRenderTick() + partial) * .03;
        float u = (float)((camera.x + drift) / 3072.0);
        float v = (float)(camera.z / 3072.0);
        float uvExtent = extent / 3072f;
        Vec3 shade = ClimateRender.cloudColor(level, new Vec3(1,1,1), partial);
        float brightness = (float)shade.x;
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, net.minecraft.resources.ResourceLocation.withDefaultNamespace(
                    "textures/environment/clouds.png"));
            var layer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            layer.addVertex(-extent,y,-extent).setUv(u-uvExtent,v-uvExtent).setColor(brightness,brightness,brightness,0.83f);
            layer.addVertex(-extent,y,extent).setUv(u-uvExtent,v+uvExtent).setColor(brightness,brightness,brightness,0.83f);
            layer.addVertex(extent,y,extent).setUv(u+uvExtent,v+uvExtent).setColor(brightness,brightness,brightness,0.83f);
            layer.addVertex(extent,y,-extent).setUv(u+uvExtent,v-uvExtent).setColor(brightness,brightness,brightness,0.83f);
            BufferUploader.drawWithShader(layer.buildOrThrow());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static void vertex(BufferBuilder buffer, DomeShape shape, Vec3 cam, double a, double b,
                               double phi, double theta) {
        double x = shape.cx() + a * Math.sin(phi) * Math.cos(theta) - cam.x;
        double y = shape.cy() + b * Math.cos(phi) - cam.y;
        double z = shape.cz() + a * Math.sin(phi) * Math.sin(theta) - cam.z;
        buffer.addVertex((float) x, (float) y, (float) z).setColor(-1);
    }

}
