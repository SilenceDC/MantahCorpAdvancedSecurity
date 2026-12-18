package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class DroneModel extends GeoModel<CaptureDroneEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "geo/containment_drone.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "textures/entity/containment_drone.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "animations/containment_drone.animation.json");

    @Override public ResourceLocation getModelResource(CaptureDroneEntity animatable) { return MODEL; }
    @Override public ResourceLocation getTextureResource(CaptureDroneEntity animatable) { return ProceduralTextures.ready() ? ProceduralTextures.DRONE : TEXTURE; }
    @Override public ResourceLocation getAnimationResource(CaptureDroneEntity animatable) { return ANIMATION; }
}
