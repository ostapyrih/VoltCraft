package com.ostapyrih.voltcraft.client;

import com.ostapyrih.voltcraft.client.screen.BatteryChargerScreen;
import com.ostapyrih.voltcraft.client.screen.BatteryBayScreen;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.client.screen.ConverterScreen;
import com.ostapyrih.voltcraft.client.screen.CreativeGeneratorScreen;
import com.ostapyrih.voltcraft.client.screen.CreativeLoadScreen;
import com.ostapyrih.voltcraft.client.screen.EuConverterScreen;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only entry point; never loaded on a dedicated server. */
@Mod(value = Voltcraft.MOD_ID, dist = Dist.CLIENT)
public class VoltcraftClient {

    public VoltcraftClient(IEventBus modBus) {
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "terminal_label"), TerminalLabel::render));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> {
            event.register(VoltcraftScreenHandlers.CONVERTER_SCREEN_HANDLER, ConverterScreen::new);
            event.register(VoltcraftScreenHandlers.EU_CONVERTER_SCREEN_HANDLER, EuConverterScreen::new);
            event.register(VoltcraftScreenHandlers.CREATIVE_GENERATOR_SCREEN_HANDLER, CreativeGeneratorScreen::new);
            event.register(VoltcraftScreenHandlers.CREATIVE_LOAD_SCREEN_HANDLER, CreativeLoadScreen::new);
            event.register(VoltcraftScreenHandlers.BATTERY_BAY_SCREEN_HANDLER, BatteryBayScreen::new);
            event.register(VoltcraftScreenHandlers.BATTERY_CHARGER_SCREEN_HANDLER, BatteryChargerScreen::new);
        });
    }
}
