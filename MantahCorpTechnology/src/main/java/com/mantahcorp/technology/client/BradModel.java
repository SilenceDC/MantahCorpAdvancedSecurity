package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.entity.BradEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class BradModel extends GeoModel<BradEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "geo/brad_x.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "textures/entity/brad_x.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "animations/brad_x.animation.json");

    @Override public ResourceLocation getModelResource(BradEntity animatable) { return MODEL; }
    @Override public ResourceLocation getTextureResource(BradEntity animatable) { return ProceduralTextures.ready() ? ProceduralTextures.BRAD : TEXTURE; }
    @Override public ResourceLocation getAnimationResource(BradEntity animatable) { return ANIMATION; }
}
