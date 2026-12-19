package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class BradRenderer extends GeoEntityRenderer<BradEntity> {
    public BradRenderer(EntityRendererProvider.Context context) {
        super(context, new BradModel());
        this.shadowRadius = 0.48F;
        addRenderLayer(new ProceduralGlowLayer<>(this, ProceduralTextures.BRAD_GLOW));
    }
}
