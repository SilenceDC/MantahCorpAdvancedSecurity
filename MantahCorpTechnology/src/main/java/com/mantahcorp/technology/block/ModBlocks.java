package com.mantahcorp.technology.block;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MantahCorpTechnology.MOD_ID);

    public static final Supplier<Block> SECURITY_MONITOR = BLOCKS.register("security_monitor",
            () -> new SecurityMonitorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(4.0F, 8.0F).sound(SoundType.METAL).lightLevel(state -> 7)));

    public static final Supplier<Block> SECURITY_CONTROL_STATION = BLOCKS.register("security_control_station",
            () -> new SecurityControlBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(4.0F, 8.0F).sound(SoundType.METAL).lightLevel(state -> 5)));

    public static final Supplier<Block> BRAD_DOCK = BLOCKS.register("brad_charging_dock",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 5)));

    private ModBlocks() {}
}
