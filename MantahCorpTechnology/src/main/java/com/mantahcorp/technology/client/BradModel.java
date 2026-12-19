package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.entity.BradEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.animation.AnimationState;

public final class BradModel extends GeoModel<BradEntity> {
    private static final ResourceLocation STANDARD = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "geo/brad.geo.json");
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "geo/brad_x.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "textures/entity/brad_x.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "animations/brad_x.animation.json");
    private static final ResourceLocation STANDARD_ANIMATION = ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "animations/brad.animation.json");

    @Override
    public void setCustomAnimations(BradEntity brad, long instanceId, AnimationState<BradEntity> state) {
        super.setCustomAnimations(brad, instanceId, state);
        getBone("eyes_white").ifPresent(bone -> bone.setHidden(brad.isFiring()));
        getBone("eyes_red").ifPresent(bone -> bone.setHidden(!brad.isFiring()));
    }

    @Override public ResourceLocation getModelResource(BradEntity animatable) { return animatable.isElite() ? MODEL : STANDARD; }
    @Override public ResourceLocation getTextureResource(BradEntity animatable) { return ProceduralTextures.ready() ? ProceduralTextures.BRAD : TEXTURE; }
    @Override public ResourceLocation getAnimationResource(BradEntity animatable) { return animatable.isElite() ? ANIMATION : STANDARD_ANIMATION; }
}
