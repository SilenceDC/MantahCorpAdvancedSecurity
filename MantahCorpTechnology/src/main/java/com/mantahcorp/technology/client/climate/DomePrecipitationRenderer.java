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
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/**
 * Real rain and snow inside a dome, drawn the way vanilla draws them: vertical, textured, scrolling
 * streaks using vanilla's own rain and snow textures. Vanilla only draws precipitation under open
 * sky, so under a dome it draws none; this fills that gap. In a desert storm the streaks become a sand-coloured
 * driving sandstorm and in an arctic storm a blizzard: wind-slanted, faster and denser. It only draws inside a
 * dome whose climate is on, only under the dome's roof, and nothing at all otherwise or after a render error.
 * It never changes the world's weather.
 *
 * It steps aside when the experimental Particle Rain mode is on (/domedebug input particlerain on).
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, value = Dist.CLIENT)
public final class DomePrecipitationRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation RAIN = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");
    private static final ResourceLocation SNOW = ResourceLocation.withDefaultNamespace("textures/environment/snow.png");
    private static final int RADIUS = 10;

    /** Ground height per column, refreshed about once a second so the render path stays cheap. */
    private static final Map<Long, Integer> GROUND = new HashMap<>();
    private static int cacheStamp = Integer.MIN_VALUE;
    private static boolean failed;

    private DomePrecipitationRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (failed || event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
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
        try {
            draw(event, minecraft, level, dome, rain, weight);
        } catch (RuntimeException exception) {
            failed = true;
            LOGGER.error("Dome rain and snow were switched off after a rendering error", exception);
        }
    }

    private static void draw(RenderLevelStageEvent event, Minecraft minecraft, ClientLevel level,
                             ClientDomeState.ClientDome dome, double rain, double weight) {
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        DomeShape shape = dome.shape();
        boolean sand = ClimateRender.sandstorm(dome);
        boolean blizzard = ClimateRender.blizzard(dome);
        boolean storm = sand || blizzard;
        boolean snow = dome.preset().snow || sand;
        float tick = event.getRenderTick() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float intensity = (float) (rain * weight) * (storm ? 1.25F : 1.0F);
        float red = sand ? 0.86F : 1.0F;
        float green = sand ? 0.72F : 1.0F;
        float blue = sand ? 0.46F : 1.0F;
        // Wind: storms drive the streaks sideways.
        // Compass bearing of the source. Top vertices sit upwind of impact.
        double bearing = Math.toRadians(dome.wind());
        float drift = storm ? 1.6F : 0.65F;
        float windX = (float) Math.sin(bearing) * drift;
        float windZ = -(float) Math.cos(bearing) * drift;

        int stamp = event.getRenderTick() / 20;
        if (stamp != cacheStamp) {
            GROUND.clear();
            cacheStamp = stamp;
        }

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();
        int baseX = Mth.floor(cam.x);
        int baseZ = Mth.floor(cam.z);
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
                // Use actual roof panels as emitters. A broken or missing column stays dry.
                if (dome != ClientDomeState.virtualDome()) {
                    int roof = (int) Math.ceil(ceiling - 0.00001);
                    BlockPos panel = new BlockPos(bx, roof, bz);
                    if (!level.getBlockState(panel).is(com.mantahcorp.technology.block.ModBlocks.DOME_PANEL.get())) continue;
                    ceiling = roof;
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
                float sway = snow ? (float) Math.sin(tick * (storm ? 0.12F : 0.05F) + jitter * 6.0F) * (storm ? 0.3F : 0.12F) : 0.0F;
                float u0 = jitter + sway;
                float u1 = u0 + 1.0F;
                float scroll = tick * (snow ? (storm ? 0.06F : 0.02F) : 0.25F);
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

                float height = (float) (top - bottom);
                float shearX = windX * height * 0.25F;
                float shearZ = windZ * height * 0.25F;
                float x1 = (float) (cx - cam.x) + px;
                float z1 = (float) (cz - cam.z) + pz;
                float x2 = (float) (cx - cam.x) - px;
                float z2 = (float) (cz - cam.z) - pz;
                float yTop = (float) (top - cam.y);
                float yBottom = (float) (bottom - cam.y);

                buffer.addVertex(x1 + shearX, yTop, z1 + shearZ).setUv(u0, vTop).setColor(red, green, blue, alpha).setLight(light);
                buffer.addVertex(x2 + shearX, yTop, z2 + shearZ).setUv(u1, vTop).setColor(red, green, blue, alpha).setLight(light);
                buffer.addVertex(x2, yBottom, z2).setUv(u1, vBottom).setColor(red, green, blue, alpha).setLight(light);
                buffer.addVertex(x1, yBottom, z1).setUv(u0, vBottom).setColor(red, green, blue, alpha).setLight(light);
            }
        }
        // build() also closes an empty batch when no panels are present.
        MeshData mesh = buffer.build();
        if (mesh == null) {
            return;
        }

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            minecraft.gameRenderer.lightTexture().turnOnLightLayer();
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, snow ? SNOW : RAIN);
            BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            minecraft.gameRenderer.lightTexture().turnOffLightLayer();
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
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
