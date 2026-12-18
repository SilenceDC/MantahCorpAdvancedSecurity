package com.mantahcorp.technology.network;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.client.climate.ClientDomeState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the dome sync packet (server to client only). */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class DomeNetworkRegistration {
    private DomeNetworkRegistration() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");
        registrar.playToClient(OpenStation.TYPE, OpenStation.CODEC,
                (packet, context) -> com.mantahcorp.technology.client.StationScreen.open(packet));
        registrar.playToClient(DomeSyncPayload.TYPE, DomeSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientDomeState.applySync(payload));
    }
}
