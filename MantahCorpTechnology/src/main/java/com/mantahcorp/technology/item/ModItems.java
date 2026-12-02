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
            () -> new BradBeaconItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> COMMAND_TABLET = ITEMS.register("mc_command_tablet",
            () -> new CommandTabletItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> CONTAINMENT_CONTROLLER = ITEMS.register("containment_controller",
            () -> new ContainmentControllerItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> SECURITY_MONITOR_ITEM = ITEMS.register("security_monitor",
            () -> new BlockItem(ModBlocks.SECURITY_MONITOR.get(), new Item.Properties()));
    public static final Supplier<Item> SECURITY_CONTROL_STATION_ITEM = ITEMS.register("security_control_station",
            () -> new BlockItem(ModBlocks.SECURITY_CONTROL_STATION.get(), new Item.Properties()));
    public static final Supplier<Item> SECURITY_KEYBOARD_ITEM = ITEMS.register("security_keyboard",
            () -> new BlockItem(ModBlocks.SECURITY_KEYBOARD.get(), new Item.Properties()));
    public static final Supplier<Item> TRACKING_TAG = ITEMS.register("dinosaur_tracking_tag",
            () -> new TrackingTagItem(new Item.Properties().stacksTo(16)));
    public static final Supplier<Item> SECURITY_CAMERA_ITEM = ITEMS.register("security_camera",
            () -> new BlockItem(ModBlocks.SECURITY_CAMERA.get(), new Item.Properties()));
    public static final Supplier<Item> EMERGENCY_CONTROL_ITEM = ITEMS.register("emergency_control_panel",
            () -> new BlockItem(ModBlocks.EMERGENCY_CONTROL.get(), new Item.Properties()));
    public static final Supplier<Item> BRAD_DOCK_ITEM = ITEMS.register("brad_charging_dock",
            () -> new BlockItem(ModBlocks.BRAD_DOCK.get(), new Item.Properties()));
    public static final Supplier<Item> SECURITY_CONNECTOR = ITEMS.register("security_connector",
            () -> new SecurityConnectorItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> PADDOCK_PERIMETER_TOOL = ITEMS.register("paddock_perimeter_tool",
            () -> new PaddockPerimeterToolItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<CreativeModeTab> TAB = CREATIVE_TABS.register("mantah_corp_technology",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mantahcorptech.main"))
                    .icon(() -> new ItemStack(COMMAND_TABLET.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(BRAD_BEACON.get());
                        output.accept(TRACKING_TAG.get());
                        output.accept(SECURITY_CAMERA_ITEM.get());
                        output.accept(EMERGENCY_CONTROL_ITEM.get());
                        output.accept(COMMAND_TABLET.get());
                        output.accept(CONTAINMENT_CONTROLLER.get());
                        output.accept(BRAD_DOCK_ITEM.get());
                        output.accept(SECURITY_MONITOR_ITEM.get());
                        output.accept(SECURITY_CONTROL_STATION_ITEM.get());
                        output.accept(SECURITY_KEYBOARD_ITEM.get());
                        output.accept(SECURITY_CONNECTOR.get());
                        output.accept(PADDOCK_PERIMETER_TOOL.get());
                    })
                    .build());

    private ModItems() {}
}
