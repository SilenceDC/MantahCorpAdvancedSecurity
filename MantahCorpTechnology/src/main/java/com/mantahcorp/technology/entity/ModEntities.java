package com.mantahcorp.technology.entity;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MantahCorpTechnology.MOD_ID);

    public static final Supplier<EntityType<BradEntity>> BRAD_X = ENTITY_TYPES.register("brad_x",
            () -> EntityType.Builder.<BradEntity>of(BradEntity::new, MobCategory.CREATURE)
                    .sized(0.80F, 1.15F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("brad_x"));

    public static final Supplier<EntityType<BradEntity>> BRAD = ENTITY_TYPES.register("brad",
            () -> EntityType.Builder.<BradEntity>of(BradEntity::new, MobCategory.CREATURE)
                    .sized(0.74F, 1.02F).clientTrackingRange(12).updateInterval(2).build("brad"));

    public static final Supplier<EntityType<CaptureDroneEntity>> CAPTURE_DRONE = ENTITY_TYPES.register("capture_drone",
            () -> EntityType.Builder.<CaptureDroneEntity>of(CaptureDroneEntity::new, MobCategory.MISC)
                    .sized(1.05F, 0.55F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .fireImmune()
                    .build("capture_drone"));

    private ModEntities() {}
}
