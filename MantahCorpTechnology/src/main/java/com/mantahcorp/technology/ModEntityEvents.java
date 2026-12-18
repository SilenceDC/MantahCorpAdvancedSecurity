package com.mantahcorp.technology;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.entity.ModEntities;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

public final class ModEntityEvents {
    private ModEntityEvents() {}

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.BRAD.get(), BradEntity.createAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 22.0).build());
        event.put(ModEntities.BRAD_X.get(), BradEntity.createAttributes().build());
        event.put(ModEntities.CAPTURE_DRONE.get(), CaptureDroneEntity.createAttributes().build());
    }
}
