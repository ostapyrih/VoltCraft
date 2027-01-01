package com.ostapyrih.voltcraft.screen;

import com.ostapyrih.voltcraft.screen.handler.BatteryBenchScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.OscilloscopeScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.SettingsScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.BatteryBayScreenHandler;
import net.minecraft.world.InteractionHand;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.CreativeGeneratorScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.CreativeLoadScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.EuConverterScreenHandler;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;

/**
 * ScreenHandlerType registry for VoltCraft graphical interfaces.
 */
public class VoltcraftScreenHandlers {

    public static final MenuType<ConverterScreenHandler> CONVERTER_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "converter"),
            IMenuTypeExtension.create((id, inventory, buf) -> new ConverterScreenHandler(id, inventory, buf.readBlockPos()))
        );

    public static final MenuType<EuConverterScreenHandler> EU_CONVERTER_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "converter_eu"),
            IMenuTypeExtension.create((id, inventory, buf) -> new EuConverterScreenHandler(id, inventory, buf.readBlockPos()))
        );

    public static final MenuType<CreativeGeneratorScreenHandler> CREATIVE_GENERATOR_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "creative_generator"),
            IMenuTypeExtension.create((id, inventory, buf) -> new CreativeGeneratorScreenHandler(id, inventory, buf.readBlockPos()))
        );

    public static final MenuType<CreativeLoadScreenHandler> CREATIVE_LOAD_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "creative_load"),
            IMenuTypeExtension.create((id, inventory, buf) -> new CreativeLoadScreenHandler(id, inventory, buf.readBlockPos()))
        );

    public static final MenuType<BatteryBayScreenHandler> BATTERY_BAY_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "battery_bay"),
            IMenuTypeExtension.create((id, inventory, buf) -> new BatteryBayScreenHandler(id, inventory, buf.readEnum(InteractionHand.class)))
        );

    public static final MenuType<BatteryChargerScreenHandler> BATTERY_CHARGER_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "battery_charger"),
            IMenuTypeExtension.create((id, inventory, buf) -> new BatteryChargerScreenHandler(id, inventory))
        );

    public static final MenuType<OscilloscopeScreenHandler> OSCILLOSCOPE_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "oscilloscope"),
            IMenuTypeExtension.create((id, inventory, buf) -> new OscilloscopeScreenHandler(id, inventory))
        );

    public static final MenuType<BatteryBenchScreenHandler> BATTERY_BENCH_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "battery_bench"),
            IMenuTypeExtension.create((id, inventory, buf) -> new BatteryBenchScreenHandler(id, inventory))
        );

    public static final MenuType<SettingsScreenHandler> SETTINGS_SCREEN_HANDLER =
        Registry.register(
            BuiltInRegistries.MENU,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "settings"),
            IMenuTypeExtension.create((id, inventory, buf) -> new SettingsScreenHandler(id, inventory, buf.readBlockPos(), buf.readVarInt()))
        );

    public static void initialize() {
        // Triggers static field registration
    }
}
