package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The big screen in the dome sky. Up to three chosen dinosaurs are listed on one large screen hung on the
 * inside of the dome, high up on the north side, facing the middle of the dome. It is drawn in the world (so
 * it grows and shrinks with distance like a real screen), with each animal's real name, health and
 * coordinates. Stamina is shown only if Jurassic Reborn exposes it, otherwise the screen says so.
 *
 * It draws nothing when no dinosaur is chosen, outside a dome, or after any render error.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class DomeScreenRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int WIDTH = 170;
    private static final int HEADER = 20;
    private static final int ROW = 46;
    private static boolean failed;

    private DomeScreenRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (failed || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        List<Integer> ids = DomeObservation.selected();
        if (ids.isEmpty() || !ClientDomeState.hasAnyDome()) {
            return;
        }
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null || ClientDomeState.presenceWeight() < 0.5) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }
        List<LivingEntity> animals = new ArrayList<>();
        Iterator<Integer> iterator = ids.iterator();
        while (iterator.hasNext()) {
            Entity entity = level.getEntity(iterator.next());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()
                    || !JurassicRebornBridge.isDinosaur(living)
                    || !dome.shape().contains(living.getX(), living.getY(), living.getZ())) {
                iterator.remove();
                continue;
            }
            animals.add(living);
        }
        if (animals.isEmpty()) {
            return;
        }
        try {
            draw(event, minecraft, dome, animals);
        } catch (RuntimeException exception) {
            failed = true;
            LOGGER.error("The dome screen was switched off after a rendering error", exception);
        }
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, float x0, float y0, float x1, float y1, float z, int argb) {
        // Local Y points down, so wind toward the observer on the negative Z side.
        consumer.addVertex(matrix, x0, y0, z).setColor(argb);
        consumer.addVertex(matrix, x0, y1, z).setColor(argb);
        consumer.addVertex(matrix, x1, y1, z).setColor(argb);
        consumer.addVertex(matrix, x1, y0, z).setColor(argb);
    }

    private static void text(Font font, String text, float x, float y, int color, Matrix4f matrix, MultiBufferSource buffers) {
        Matrix4f front = new Matrix4f(matrix).translate(0.0F, 0.0F, -0.1F);
        font.drawInBatch(text, x, y, color, false, front, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    private static void bar(VertexConsumer consumer, Font font, Matrix4f matrix, MultiBufferSource buffers,
                            float x, float y, float width, String label, float fraction, int color) {
        quad(consumer, matrix, x, y, x + width, y + 11, -0.02F, 0xFF1B2A33);
        quad(consumer, matrix, x, y, x + width * Mth.clamp(fraction, 0.0F, 1.0F), y + 11, -0.04F, color);
        text(font, label, x + 3, y + 2, 0xFFFFFFFF, matrix, buffers);
    }

    private static void draw(RenderLevelStageEvent event, Minecraft minecraft, ClientDomeState.ClientDome dome, List<LivingEntity> animals) {
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        DomeShape shape = dome.shape();
        double ri = Math.max(1.0, shape.radius() - 1.0);
        double hi = Math.max(1.0, shape.height() - 1.0);

        // Hung high on the north inner wall (north is -Z), about 45 degrees up, just inside the shell.
        double elevation = Math.toRadians(45.0);
        double azimuth = Math.toRadians(-90.0);
        Vec3 anchor = new Vec3(
                shape.cx() + ri * 0.74 * Math.cos(elevation) * Math.cos(azimuth),
                shape.cy() + hi * 0.74 * Math.sin(elevation),
                shape.cz() + ri * 0.74 * Math.cos(elevation) * Math.sin(azimuth));
        Vec3 focus = new Vec3(shape.cx(), shape.cy() + 2.0, shape.cz());

        // Panel frame: local +X right, local +Y down, local +Z away from the viewer, facing the dome centre.
        Vec3 forward = anchor.subtract(focus).normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 down = forward.cross(right).normalize();
        Matrix4f orientation = new Matrix4f(
                (float) right.x, (float) right.y, (float) right.z, 0.0F,
                (float) down.x, (float) down.y, (float) down.z, 0.0F,
                (float) forward.x, (float) forward.y, (float) forward.z, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F);

        float scale = (float) Math.min(ri / 310.0, hi / 245.0);
        int height = HEADER + animals.size() * ROW + 6;

        PoseStack poseStack = new PoseStack();
        poseStack.translate(anchor.x - cam.x, anchor.y - cam.y, anchor.z - cam.z);
        poseStack.mulPose(orientation);
        poseStack.scale(scale, scale, scale);
        Matrix4f matrix = poseStack.last().pose();

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            VertexConsumer consumer = buffers.getBuffer(RenderType.gui());
            float x0 = -WIDTH / 2.0F;
            float y0 = -height / 2.0F;
            quad(consumer, matrix, x0 - 3, y0 - 3, x0 + WIDTH + 3, y0 + height + 3, 0.02F, 0xFF4FC3DC);
            quad(consumer, matrix, x0, y0, x0 + WIDTH, y0 + height, 0.0F, 0xE0081822);
            quad(consumer, matrix, x0, y0, x0 + WIDTH, y0 + HEADER - 4, -0.01F, 0xFF18323F);
            text(minecraft.font, "DOME OBSERVATION", x0 + 6, y0 + 4, 0xFF8FD3E8, matrix, buffers);

            float y = y0 + HEADER;
            for (LivingEntity animal : animals) {
                String name = DomeObservation.displayName(animal);
                while (name.length() > 3 && minecraft.font.width(name) > WIDTH - 12) {
                    name = name.substring(0, name.length() - 2);
                }
                text(minecraft.font, name, x0 + 6, y, 0xFFE7F4FA, matrix, buffers);
                float health = Math.max(0.0F, animal.getHealth());
                float maxHealth = Math.max(1.0F, animal.getMaxHealth());
                float fraction = health / maxHealth;
                int healthColor = fraction > 0.5F ? 0xFF4CD964 : fraction > 0.25F ? 0xFFFFC107 : 0xFFFF4D4D;
                bar(buffers.getBuffer(RenderType.gui()), minecraft.font, matrix, buffers, x0 + 6, y + 11, WIDTH - 12,
                        "HP " + Math.round(health) + "/" + Math.round(maxHealth), fraction, healthColor);
                double[] stamina = JurassicRebornBridge.stamina(animal);
                if (stamina != null) {
                    bar(buffers.getBuffer(RenderType.gui()), minecraft.font, matrix, buffers, x0 + 6, y + 24, WIDTH - 12,
                            "STA " + Math.round(stamina[0]) + "/" + Math.round(stamina[1]),
                            (float) (stamina[0] / stamina[1]), 0xFF4FC3DC);
                } else {
                    text(minecraft.font, "STA not available   " + (int) animal.getX() + ", " + (int) animal.getY() + ", " + (int) animal.getZ(),
                            x0 + 6, y + 26, 0xFF8899A6, matrix, buffers);
                }
                y += ROW;
            }
            buffers.endBatch();
        } finally {
            RenderSystem.disableBlend();
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }
}
