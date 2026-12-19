package com.mantahcorp.technology.block;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MantahCorpTechnology.MOD_ID);

    public static final Supplier<Block> EMERGENCY_CONTROL = BLOCKS.register("emergency_control_panel",
            () -> new EmergencyControlBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(4.0F, 8.0F).sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(EmergencyControlBlock.LIT) ? 15 : 3)));

    public static final Supplier<Block> BRAD_DOCK = BLOCKS.register("brad_charging_dock",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 5)));

    /** Translucent glass-like dome panel. Drops nothing; a dome is repaired with /mctech dome resume. */
    public static final Supplier<Block> DOME_PANEL = BLOCKS.register("dome_panel",
            () -> new net.minecraft.world.level.block.TransparentBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(3.0F, 12.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    /** Metal frame for the dome's base ring and ribs. Drops nothing. */
    public static final Supplier<Block> DOME_FRAME = BLOCKS.register("dome_frame",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)));

    public static final Supplier<Block> FACILITY_PANEL = BLOCKS.register("facility_panel",
            () -> new Block(BlockBehaviour.Properties.of().strength(4, 8).sound(SoundType.METAL)));
    public static final Supplier<Block> HAZARD_FLOOR = BLOCKS.register("hazard_floor",
            () -> new Block(BlockBehaviour.Properties.of().strength(3, 6).sound(SoundType.METAL)));
    public static final Supplier<Block> SERVICE_LIGHT = BLOCKS.register("service_light",
            () -> new Block(BlockBehaviour.Properties.of().strength(2).sound(SoundType.GLASS).lightLevel(state -> 14)));
    public static final Supplier<Block> BULKHEAD = BLOCKS.register("security_bulkhead",
            () -> new net.minecraft.world.level.block.DoorBlock(
                    net.minecraft.world.level.block.state.properties.BlockSetType.IRON,
                    BlockBehaviour.Properties.of().strength(5, 12).sound(SoundType.METAL).noOcclusion()));

    public static final Supplier<Block> MONITOR = BLOCKS.register("operations_monitor",
            () -> new MonitorBlock(BlockBehaviour.Properties.of().strength(2).sound(SoundType.METAL)
                    .noOcclusion().lightLevel(state -> 6)));
    public static final Supplier<Block> KEYBOARD = BLOCKS.register("operations_keyboard",
            () -> new OperationsBlock(BlockBehaviour.Properties.of().strength(1).sound(SoundType.METAL).noOcclusion()));

    public static final Supplier<Block> SLIDING_DOOR = securityDoor("sliding_security_door", 2, 3);
    public static final Supplier<Block> CONTAINMENT_DOOR = securityDoor("containment_security_door", 4, 4);
    public static final Supplier<Block> DOME_ENTRANCE = securityDoor("dome_entrance_door", 4, 3);
    public static final Supplier<Block> MODULAR_DOOR = BLOCKS.register("modular_security_door",
            () -> new ModularDoorBlock(doorProperties()));

    private static Supplier<Block> securityDoor(String id, int width, int height) {
        return BLOCKS.register(id, () -> new SecurityDoorBlock(doorProperties(), width, height));
    }

    private static BlockBehaviour.Properties doorProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(6, 3600000).sound(SoundType.METAL).noOcclusion()
                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
    }

    public static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MantahCorpTechnology.MOD_ID);
    public static final Supplier<BlockEntityType<MonitorBlock.Panel>> PANEL_ENTITY = ENTITIES.register("monitor_panel",
            () -> BlockEntityType.Builder.of(MonitorBlock.Panel::new, MONITOR.get()).build(null));
    public static final Supplier<BlockEntityType<SecurityDoorController>> DOOR_CONTROLLER = ENTITIES.register(
            "security_door_controller", () -> BlockEntityType.Builder.of(SecurityDoorController::new,
                    SLIDING_DOOR.get(), CONTAINMENT_DOOR.get(), DOME_ENTRANCE.get(), MODULAR_DOOR.get()).build(null));
    public static final Supplier<BlockEntityType<ModularDoorPart>> MODULAR_DOOR_PART = ENTITIES.register(
            "modular_door_part", () -> BlockEntityType.Builder.of(ModularDoorPart::new, MODULAR_DOOR.get()).build(null));

    private ModBlocks() {}
}
