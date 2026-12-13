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
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Real rain and snow inside a dome, drawn the way vanilla draws them: vertical, textured, scrolling
 * streaks using vanilla's own rain and snow textures. Vanilla only draws precipitation under open
 * sky, so under a dome it draws none; this fills that gap. It only draws inside a dome whose climate
 * is on, only under the dome's roof, and nothing at all otherwise. It never changes the world's weather.
 *
 * It steps aside when the experimental Particle Rain mode is on (/domedebug input particlerain on),
 * so the two never draw rain on top of each other.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class DomePrecipitationRenderer {
    private static final ResourceLocation RAIN = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");
    private static final ResourceLocation SNOW = ResourceLocation.withDefaultNamespace("textures/environment/snow.png");
    private static final int RADIUS = 10;

    /** Ground height per column, refreshed about once a second so the render path stays cheap. */
    private static final Map<Long, Integer> GROUND = new HashMap<>();
    private static int cacheStamp = Integer.MIN_VALUE;

    private DomePrecipitationRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            return;
        }
        if (!ClientDomeState.hasAnyDome()) {
            return;
        }
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        double weight = ClientDomeState.climateWeight();
        if (dome == null || weight < 0.3 || !ClientDomeState.enabled("particles") || ClientDomeState.enabled("particlerain")) {
            return;
        }
        double rain = ClientDomeState.rainNow();
        if (rain < 0.05) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        DomeShape shape = dome.shape();
        boolean snow = dome.preset().snow;
        float tick = event.getRenderTick() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float intensity = (float) (rain * weight);

        int stamp = event.getRenderTick() / 20;
        if (stamp != cacheStamp) {
            GROUND.clear();
            cacheStamp = stamp;
        }

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();
        int baseX = Mth.floor(cam.x);
        int baseZ = Mth.floor(cam.z);
        int quads = 0;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int distSq = dx * dx + dz * dz;
                if (distSq > RADIUS * RADIUS) {
                    continue;
                }
                int bx = baseX + dx;
                int bz = baseZ + dz;
                double cx = bx + 0.5;
                double cz = bz + 0.5;
                double ceiling = shape.ceilingAt(cx, cz);
                if (Double.isNaN(ceiling)) {
                    continue;
                }
                double top = Math.min(ceiling - 0.2, cam.y + 14.0);
                int ground = groundHeight(level, bx, bz, (int) Math.floor(top), (int) Math.floor(shape.cy()));
                double bottom = ground + 1.0;
                if (top <= bottom + 0.5) {
                    continue;
                }

                long seed = bx * 3129871L ^ bz * 116129781L;
                seed = seed * seed * 42317861L + seed * 11L;
                float jitter = ((seed >> 16) & 255L) / 255.0F;
                float sway = snow ? (float) Math.sin(tick * 0.05F + jitter * 6.0F) * 0.12F : 0.0F;
                float u0 = jitter + sway;
                float u1 = u0 + 1.0F;
                float scroll = tick * (snow ? 0.02F : 0.25F);
                float vTop = (float) top * 0.25F + scroll;
                float vBottom = (float) bottom * 0.25F + scroll;

                double toCamX = cx - cam.x;
                double toCamZ = cz - cam.z;
                double length = Math.max(0.001, Math.sqrt(toCamX * toCamX + toCamZ * toCamZ));
                float px = (float) (-toCamZ / length * 0.5);
                float pz = (float) (toCamX / length * 0.5);

                float fade = 1.0F - (float) distSq / (RADIUS * RADIUS);
                float alpha = Math.min(1.0F, (fade * 0.5F + 0.5F) * intensity * 0.85F);
                lightPos.set(bx, (int) Math.floor(bottom + 1.0), bz);
                int light = LevelRenderer.getLightColor(level, lightPos);

                float x1 = (float) (cx - cam.x) + px;
                float z1 = (float) (cz - cam.z) + pz;
                float x2 = (float) (cx - cam.x) - px;
                float z2 = (float) (cz - cam.z) - pz;
                float yTop = (float) (top - cam.y);
                float yBottom = (float) (bottom - cam.y);

                buffer.addVertex(x1, yTop, z1).setUv(u0, vTop).setColor(1.0F, 1.0F, 1.0F, alpha).setLight(light);
                buffer.addVertex(x2, yTop, z2).setUv(u1, vTop).setColor(1.0F, 1.0F, 1.0F, alpha).setLight(light);
                buffer.addVertex(x2, yBottom, z2).setUv(u1, vBottom).setColor(1.0F, 1.0F, 1.0F, alpha).setLight(light);
                buffer.addVertex(x1, yBottom, z1).setUv(u0, vBottom).setColor(1.0F, 1.0F, 1.0F, alpha).setLight(light);
                quads++;
            }
        }
        if (quads == 0) {
            return;
        }
        MeshData mesh = buffer.build();
        if (mesh == null) {
            return;
        }

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        minecraft.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, snow ? SNOW : RAIN);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        minecraft.gameRenderer.lightTexture().turnOffLightLayer();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static int groundHeight(ClientLevel level, int x, int z, int startY, int minY) {
        long key = BlockPos.asLong(x, 0, z);
        Integer cached = GROUND.get(key);
        if (cached != null) {
            return cached;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, startY, z);
        int found = minY;
        for (int y = startY; y >= minY; y--) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(level, pos).isEmpty()) {
                found = y;
                break;
            }
        }
        GROUND.put(key, found);
        return found;
    }
}
