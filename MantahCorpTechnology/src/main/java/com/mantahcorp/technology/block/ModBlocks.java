package com.mantahcorp.technology.block;

import com.mantahcorp.technology.MantahCorpTechnology;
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
                    .mapColor(MapColor.COLOR_GRAY).strength(4.0F, 8.0F).sound(SoundType.METAL)
                    .lightLevel(state -> 7).noOcclusion()));

    public static final Supplier<Block> SECURITY_CONTROL_STATION = BLOCKS.register("security_control_station",
            () -> new SecurityControlBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(4.0F, 8.0F).sound(SoundType.METAL).lightLevel(state -> 5).noOcclusion()));

    public static final Supplier<Block> SECURITY_KEYBOARD = BLOCKS.register("security_keyboard",
            () -> new SecurityKeyboardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    public static final Supplier<Block> SECURITY_CAMERA = BLOCKS.register("security_camera",
            () -> new SecurityCameraBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    public static final Supplier<Block> EMERGENCY_CONTROL = BLOCKS.register("emergency_control_panel",
            () -> new EmergencyControlBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(4.0F, 8.0F).sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(EmergencyControlBlock.LIT) ? 15 : 3)));

    public static final Supplier<Block> BRAD_DOCK = BLOCKS.register("brad_charging_dock",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(4.0F, 8.0F).sound(SoundType.METAL)
                    .lightLevel(state -> 5)));

    private ModBlocks() {}
}
