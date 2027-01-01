package com.ostapyrih.voltcraft.client;

import com.ostapyrih.voltcraft.client.screen.SettingsScreen;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.client.screen.BatteryBenchScreen;
import com.ostapyrih.voltcraft.client.screen.OscilloscopeScreen;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.block.BlockModelShaper;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.item.WireItem;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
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
        LoopingDevice.Client.ticker = DeviceLoops::tick;
        modBus.addListener(ModelEvent.RegisterAdditional.class, event -> ModularPanelRenderer.registerModels(event::register));
        modBus.addListener(ModelEvent.ModifyBakingResult.class, event ->
            VoltcraftBlocks.WIRING.getStateDefinition().getPossibleStates().forEach(state -> event.getModels().computeIfPresent(
                BlockModelShaper.stateToModelLocation(state), (id, model) -> new WiringModel(model))));
        modBus.addListener(RegisterColorHandlersEvent.Block.class, event -> event.register(
            (state, level, pos, tint) -> tint >= 0 && tint < WireColor.values().length ? WireColor.values()[tint].rgb() : -1,
            VoltcraftBlocks.WIRING));
        modBus.addListener(RegisterColorHandlersEvent.Item.class, event -> event.register(
            (stack, layer) -> layer == 0 && stack.getItem() instanceof WireItem wire ? 0xFF000000 | wire.color(stack).rgb() : -1,
            VoltcraftItems.CABLE_COPPER_INSULATED, VoltcraftItems.CABLE_COPPER_HEAVY, VoltcraftItems.CABLE_SILVER_PRECISION,
            VoltcraftItems.CABLE_GOLD_BUS));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            event -> {
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.OUTLET, CordRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.FE_INVERTER, CordRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.FOLDING_PANEL, CordRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.PORTABLE_POWER, PortablePowerRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.BATTERY_CHARGER_BLOCK_ENTITY, ChargerRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.BATTERY_BLOCK_ENTITY, BatteryRenderer.Lamps::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.BATTERY_RACK_BLOCK_ENTITY, BatteryRenderer.Rack::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.MODULAR_PANEL, ModularPanelRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.TIMER_SWITCH, FixtureText.Timer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.METER_SOCKET, FixtureText.Meter::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.ENERGY_METER, EnergyMeterRenderer::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.INVERTER_BLOCK_ENTITY, MovingPartsRenderer.Fan::new);
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.PORTABLE_GENERATOR_BLOCK_ENTITY,
                    context -> new MovingPartsRenderer.Engine<>(context, new Vec3(2.8, 4.5, 8.3), 1.9, new Vec3(2.6, 7.4, 6.0), -1));
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.THREE_PHASE_GENERATOR_BLOCK_ENTITY,
                    context -> new MovingPartsRenderer.Engine<>(context, new Vec3(14.0, 5.2, 8.0), 2.2, new Vec3(14.2, 8.4, 6.0), 1));
                event.registerBlockEntityRenderer(VoltcraftBlockEntityTypes.HAND_CRANK_GENERATOR_BLOCK_ENTITY, MovingPartsRenderer.Crank::new);
            });
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "terminal_label"), TerminalLabel::render));
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "thermal_scale"), ThermalView::renderScale));
        NeoForge.EVENT_BUS.addListener(RenderHighlightEvent.Block.class, WirePreview::render);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, ThermalView::renderBlocks);
        modBus.addListener(RegisterMenuScreensEvent.class, event -> {
            event.register(VoltcraftScreenHandlers.SETTINGS_SCREEN_HANDLER, SettingsScreen::new);
            event.register(VoltcraftScreenHandlers.CONVERTER_SCREEN_HANDLER, ConverterScreen::new);
            event.register(VoltcraftScreenHandlers.EU_CONVERTER_SCREEN_HANDLER, EuConverterScreen::new);
            event.register(VoltcraftScreenHandlers.CREATIVE_GENERATOR_SCREEN_HANDLER, CreativeGeneratorScreen::new);
            event.register(VoltcraftScreenHandlers.CREATIVE_LOAD_SCREEN_HANDLER, CreativeLoadScreen::new);
            event.register(VoltcraftScreenHandlers.BATTERY_BAY_SCREEN_HANDLER, BatteryBayScreen::new);
            event.register(VoltcraftScreenHandlers.BATTERY_CHARGER_SCREEN_HANDLER, BatteryChargerScreen::new);
            event.register(VoltcraftScreenHandlers.OSCILLOSCOPE_SCREEN_HANDLER, OscilloscopeScreen::new);
            event.register(VoltcraftScreenHandlers.BATTERY_BENCH_SCREEN_HANDLER, BatteryBenchScreen::new);
        });
    }
}
