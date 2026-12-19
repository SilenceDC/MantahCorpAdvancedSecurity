package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.entity.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientRegistration {
    @SubscribeEvent
    public static void panelModels(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((key, model) ->
                key.id().getNamespace().equals(MantahCorpTechnology.MOD_ID)
                        && key.id().getPath().equals("dome_panel") && !key.variant().equals("inventory")
                        ? new com.mantahcorp.technology.client.climate.PanelModel(model) : model);
    }

    @SubscribeEvent
    public static void registerPanels(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.mantahcorp.technology.block.ModBlocks.PANEL_ENTITY.get(),
                context -> new MonitorRenderer());
    }

    private ClientRegistration() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BRAD.get(), BradRenderer::new);
        event.registerEntityRenderer(ModEntities.BRAD_X.get(), BradRenderer::new);
        event.registerEntityRenderer(ModEntities.CAPTURE_DRONE.get(), DroneRenderer::new);
    }
}
