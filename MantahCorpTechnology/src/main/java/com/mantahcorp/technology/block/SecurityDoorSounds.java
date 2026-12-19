package com.mantahcorp.technology.block;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class SecurityDoorSounds {
    public static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, MantahCorpTechnology.MOD_ID);

    static final Supplier<SoundEvent> OPEN = register("security_door.open");
    static final Supplier<SoundEvent> CLOSE = register("security_door.close");
    static final Supplier<SoundEvent> DENIED = register("security_door.denied");

    private static Supplier<SoundEvent> register(String id) {
        return EVENTS.register(id, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, id)));
    }

    private SecurityDoorSounds() {}
}
