package com.mantahcorp.technology.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws the model a second time with a glow mask at full brightness, so eyes and LEDs glow in the dark.
 * Only the pixels that are bright in the glow texture show up; everything else is black and invisible.
 */
public final class ProceduralGlowLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    private final ResourceLocation glowTexture;

    public ProceduralGlowLayer(GeoRenderer<T> renderer, ResourceLocation glowTexture) {
        super(renderer);
        this.glowTexture = glowTexture;
    }

    @Override
    public void render(PoseStack poseStack, T animatable, BakedGeoModel bakedModel, RenderType renderType,
                       MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
                       int packedLight, int packedOverlay) {
        if (!ProceduralTextures.ready()) {
            return;
        }
        RenderType glow = RenderType.eyes(glowTexture);
        int tint = glowTexture.equals(ProceduralTextures.BRAD_GLOW) ? 0xFFACACAC : 0xFFFFFFFF;
        getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glow,
                bufferSource.getBuffer(glow), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, tint);
    }
}
