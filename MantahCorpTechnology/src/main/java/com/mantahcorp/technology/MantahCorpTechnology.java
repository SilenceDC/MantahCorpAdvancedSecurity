package com.mantahcorp.technology;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.entity.ModEntities;
import com.mantahcorp.technology.item.ModItems;
import com.mantahcorp.technology.ModEntityEvents;
import software.bernie.geckolib.GeckoLib;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(MantahCorpTechnology.MOD_ID)
public final class MantahCorpTechnology {
    public static final String MOD_ID = "mantahcorptech";

    public MantahCorpTechnology(IEventBus modEventBus) {
        GeckoLib.initialize();
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModItems.CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(ModEntityEvents::registerAttributes);
    }
}
