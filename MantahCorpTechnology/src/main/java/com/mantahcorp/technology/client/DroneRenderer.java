package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class DroneRenderer extends GeoEntityRenderer<CaptureDroneEntity> {
    public DroneRenderer(EntityRendererProvider.Context context) {
        super(context, new DroneModel());
        this.shadowRadius = 0.18F;
        addRenderLayer(new ProceduralGlowLayer<>(this, ProceduralTextures.DRONE_GLOW));
    }
}
