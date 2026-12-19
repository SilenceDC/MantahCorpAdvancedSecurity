package com.mantahcorp.technology.item;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.block.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MantahCorpTechnology.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, MantahCorpTechnology.MOD_ID);

    public static final Supplier<Item> BRAD_BEACON = ITEMS.register("brad_x_deployment_beacon",
            () -> new BradBeaconItem(new Item.Properties().stacksTo(1), true));
    public static final Supplier<Item> STANDARD_BEACON = ITEMS.register("brad_deployment_beacon",
            () -> new BradBeaconItem(new Item.Properties().stacksTo(1), false));
    public static final Supplier<Item> COMMAND_TABLET = ITEMS.register("mc_command_tablet",
            () -> new CommandTabletItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> CONTAINMENT_CONTROLLER = ITEMS.register("containment_controller",
            () -> new ContainmentControllerItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> TRACKING_TAG = ITEMS.register("dinosaur_tracking_tag",
            () -> new TrackingTagItem(new Item.Properties().stacksTo(16)));
    public static final Supplier<Item> EMERGENCY_CONTROL_ITEM = ITEMS.register("emergency_control_panel",
            () -> new BlockItem(ModBlocks.EMERGENCY_CONTROL.get(), new Item.Properties()));
    public static final Supplier<Item> BRAD_DOCK_ITEM = ITEMS.register("brad_charging_dock",
            () -> new BlockItem(ModBlocks.BRAD_DOCK.get(), new Item.Properties()));
    public static final Supplier<Item> PADDOCK_PERIMETER_TOOL = ITEMS.register("paddock_perimeter_tool",
            () -> new PaddockPerimeterToolItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> DOME_PANEL_ITEM = ITEMS.register("dome_panel",
            () -> new BlockItem(ModBlocks.DOME_PANEL.get(), new Item.Properties()));
    public static final Supplier<Item> DOME_FRAME_ITEM = ITEMS.register("dome_frame",
            () -> new BlockItem(ModBlocks.DOME_FRAME.get(), new Item.Properties()));

    public static final Supplier<Item> MONITOR = ITEMS.register("operations_monitor",
            () -> new BlockItem(ModBlocks.MONITOR.get(), new Item.Properties()));
    public static final Supplier<Item> KEYBOARD = ITEMS.register("operations_keyboard",
            () -> new BlockItem(ModBlocks.KEYBOARD.get(), new Item.Properties()));
    public static final Supplier<Item> LINKER = ITEMS.register("console_link",
            () -> new ConsoleLinkItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> FACILITY_PANEL = ITEMS.register("facility_panel",
            () -> new BlockItem(ModBlocks.FACILITY_PANEL.get(), new Item.Properties()));
    public static final Supplier<Item> HAZARD_FLOOR = ITEMS.register("hazard_floor",
            () -> new BlockItem(ModBlocks.HAZARD_FLOOR.get(), new Item.Properties()));
    public static final Supplier<Item> SERVICE_LIGHT = ITEMS.register("service_light",
            () -> new BlockItem(ModBlocks.SERVICE_LIGHT.get(), new Item.Properties()));
    public static final Supplier<Item> BULKHEAD = ITEMS.register("security_bulkhead",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.BULKHEAD.get(), new Item.Properties()));

    public static final Supplier<Item> SLIDING_DOOR = ITEMS.register("sliding_security_door",
            () -> new SecurityDoorItem(ModBlocks.SLIDING_DOOR.get(), new Item.Properties(), 0));
    public static final Supplier<Item> CONTAINMENT_DOOR = ITEMS.register("containment_security_door",
            () -> new SecurityDoorItem(ModBlocks.CONTAINMENT_DOOR.get(), new Item.Properties(), 1));
    public static final Supplier<Item> DOME_ENTRANCE = ITEMS.register("dome_entrance_door",
            () -> new SecurityDoorItem(ModBlocks.DOME_ENTRANCE.get(), new Item.Properties(), 2));
    public static final Supplier<Item> DOOR_KEYCARD = ITEMS.register("security_keycard",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final Supplier<CreativeModeTab> TAB = CREATIVE_TABS.register("mantah_corp_technology",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mantahcorptech.main"))
                    .icon(() -> new ItemStack(COMMAND_TABLET.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(STANDARD_BEACON.get());
                        output.accept(BRAD_BEACON.get());
                        output.accept(TRACKING_TAG.get());
                        output.accept(EMERGENCY_CONTROL_ITEM.get());
                        output.accept(COMMAND_TABLET.get());
                        output.accept(FACILITY_PANEL.get());
                        output.accept(HAZARD_FLOOR.get());
                        output.accept(SERVICE_LIGHT.get());
                        output.accept(BULKHEAD.get());
                        output.accept(SLIDING_DOOR.get());
                        output.accept(CONTAINMENT_DOOR.get());
                        output.accept(DOME_ENTRANCE.get());
                        output.accept(DOOR_KEYCARD.get());
                        output.accept(MONITOR.get());
                        output.accept(KEYBOARD.get());
                        output.accept(LINKER.get());
                        output.accept(CONTAINMENT_CONTROLLER.get());
                        output.accept(BRAD_DOCK_ITEM.get());
                        output.accept(PADDOCK_PERIMETER_TOOL.get());
                        output.accept(DOME_PANEL_ITEM.get());
                        output.accept(DOME_FRAME_ITEM.get());
                    })
                    .build());

    private ModItems() {}
}
