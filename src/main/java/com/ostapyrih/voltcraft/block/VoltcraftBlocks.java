package com.ostapyrih.voltcraft.block;

import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.conversion.FeInverterBlock;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.storage.BatteryBenchBlock;
import com.ostapyrih.voltcraft.block.storage.MainsChargerBlock;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.block.storage.CapacitorBankBlock;
import com.ostapyrih.voltcraft.block.generation.ThreePhaseGeneratorBlock;
import com.ostapyrih.voltcraft.block.conversion.ThreePhaseRectifierBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.cable.InsulatedCableBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.conversion.ConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.InverterBlock;
import com.ostapyrih.voltcraft.block.conversion.RectifierBlock;
import com.ostapyrih.voltcraft.block.conversion.TransformerBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.generation.ChargeControllerBlock;
import com.ostapyrih.voltcraft.block.generation.HandCrankGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryRackBlock;
import com.ostapyrih.voltcraft.block.switchgear.*;
import com.ostapyrih.voltcraft.block.wiring.*;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.conversion.ConverterType;
import com.ostapyrih.voltcraft.simulation.conversion.InverterType;
import com.ostapyrih.voltcraft.simulation.conversion.RectifierType;
import com.ostapyrih.voltcraft.simulation.conversion.TransformerType;
import com.ostapyrih.voltcraft.simulation.generation.SolarPanelType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Natural mineral ores, conductors, switchgear, stationary BESS storage, power conversion,
 * power generation & renewables, and creative testing blocks introduced by VoltCraft.
 */
public class VoltcraftBlocks {

    public static final Map<ResourceLocation, Block> ALL_BLOCKS = new LinkedHashMap<>();

    // Standard stone settings
    private static BlockBehaviour.Properties stoneOreSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .instrument(NoteBlockInstrument.BASEDRUM)
            .requiresCorrectToolForDrops()
            .strength(3.0f, 3.0f);
    }

    // Deepslate settings
    private static BlockBehaviour.Properties deepslateOreSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.DEEPSLATE)
            .instrument(NoteBlockInstrument.BASEDRUM)
            .requiresCorrectToolForDrops()
            .strength(4.5f, 3.0f)
            .sound(SoundType.DEEPSLATE);
    }

    // Cable settings
    private static BlockBehaviour.Properties cableSettings(boolean heavy) {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .noOcclusion()
            .strength(heavy ? 1.5f : 0.5f)
            .sound(heavy ? SoundType.METAL : SoundType.WOOL);
    }

    // Switchgear settings
    private static BlockBehaviour.Properties switchgearSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .requiresCorrectToolForDrops()
            .strength(2.0f, 3.0f)
            .noOcclusion()
            .sound(SoundType.COPPER);
    }

    // Things on a wall, taken off by hand
    /** Running water does not wash them off the wall. */
    private static BlockBehaviour.Properties fixtureSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE)
            .strength(0.6f)
            .forceSolidOn()
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY)
            .sound(SoundType.STONE);
    }

    // Stationary BESS storage settings
    private static BlockBehaviour.Properties batterySettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .requiresCorrectToolForDrops()
            .strength(3.5f, 6.0f)
            .noOcclusion()
            .sound(SoundType.METAL);
    }

    /** Things from the backpack: picked up with one stroke of the hand. */
    private static BlockBehaviour.Properties portableSettings(SoundType sound) {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE)
            .instabreak()
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY)
            .sound(sound);
    }

    // Power conversion hardware settings
    private static BlockBehaviour.Properties conversionSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .requiresCorrectToolForDrops()
            .strength(2.5f, 5.0f)
            .noOcclusion()
            .sound(SoundType.METAL);
    }

    // Solar PV settings
    private static BlockBehaviour.Properties solarSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.LAPIS)
            .requiresCorrectToolForDrops()
            .noOcclusion()
            .strength(1.5f, 3.0f)
            .sound(SoundType.GLASS);
    }

    // Mechanical & combustion generator settings
    private static BlockBehaviour.Properties generatorSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .requiresCorrectToolForDrops()
            .strength(3.0f, 6.0f)
            .sound(SoundType.METAL);
    }

    // Testing & Creative Hardware settings
    private static BlockBehaviour.Properties creativeSettings() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(-1.0f, 3600000.0f)
            .sound(SoundType.METAL);
    }

    // --- Natural Ores ---
    public static final Block ORE_BAUXITE = register("ore_bauxite", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_BAUXITE = register("deepslate_ore_bauxite", s -> new Block(s), deepslateOreSettings());
    public static final Block ORE_GALENA = register("ore_galena", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_GALENA = register("deepslate_ore_galena", s -> new Block(s), deepslateOreSettings());
    public static final Block ORE_SPHALERITE = register("ore_sphalerite", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_SPHALERITE = register("deepslate_ore_sphalerite", s -> new Block(s), deepslateOreSettings());
    public static final Block ORE_SPODUMENE = register("ore_spodumene", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_SPODUMENE = register("deepslate_ore_spodumene", s -> new Block(s), deepslateOreSettings());
    public static final Block ORE_PENTLANDITE = register("ore_pentlandite", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_PENTLANDITE = register("deepslate_ore_pentlandite", s -> new Block(s), deepslateOreSettings());
    public static final Block ORE_HIGH_PURITY_QUARTZ = register("ore_high_purity_quartz", s -> new Block(s), stoneOreSettings());
    public static final Block DEEPSLATE_ORE_QUARTZ = register("deepslate_ore_quartz", s -> new Block(s), deepslateOreSettings());

    // --- Conductors & Cables (Strict No-Wire-Ticking Architecture) ---
    public static final Block CABLE_COPPER_BARE = register(
        "cable_copper_bare", s -> new CableBlock(ConductorType.BARE_COPPER, s), cableSettings(false)
    );
    public static final Block CABLE_ALUMINUM_TRANSMISSION = register(
        "cable_aluminum_transmission", s -> new CableBlock(ConductorType.ALUMINUM_TRANSMISSION, s), cableSettings(false)
    );
    public static final Block CABLE_STEEL_FENCE = register(
        "cable_steel_fence", s -> new CableBlock(ConductorType.STEEL_FENCE, s), cableSettings(false)
    );
    public static final Block CABLE_NICHROME_HEATING = register(
        "cable_nichrome_heating", s -> new CableBlock(ConductorType.NICHROME_HEATING, s), cableSettings(false)
    );
    public static final Block CONDUIT_SUPERCONDUCTOR = register(
        "conduit_superconductor", s -> new InsulatedCableBlock(ConductorType.SUPERCONDUCTOR_CONDUIT, s), cableSettings(true)
    );

    // --- Switchgear & Distribution Hardware ---
    public static final Block COPPER_BUSBAR = register(
        "copper_busbar", CopperBusbarBlock::new, switchgearSettings()
    );
    public static final Block JUNCTION_BOX = register(
        "junction_box", s -> new WireBoxBlock(s, false), fixtureSettings()
    );
    public static final Block WALL_GLAND = register("wall_gland", WallGlandBlock::new, fixtureSettings());
    /** Holds the thin wires; the wires themselves are items. */
    public static final Block WIRING = register("wiring", WiringBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.NONE).strength(0.2f).noCollission().noOcclusion().noLootTable()
        .pushReaction(PushReaction.DESTROY).sound(SoundType.WOOL));
    public static final Block LIGHT_SWITCH = register("light_switch", LightSwitchBlock::new, fixtureSettings());
    public static final Block JUNCTION_BOX_OUTDOOR = register("junction_box_outdoor", s -> new WireBoxBlock(s, true), fixtureSettings());
    public static final Block SWITCH_TWO_WAY = register("switch_two_way", s -> new ChangeoverSwitchBlock(s, false), fixtureSettings());
    public static final Block SWITCH_CROSSOVER = register("switch_crossover", s -> new ChangeoverSwitchBlock(s, true), fixtureSettings());
    public static final Block DIMMER = register("dimmer", DimmerBlock::new, fixtureSettings());
    public static final Block TIMER_SWITCH = register("timer_switch", TimerSwitchBlock::new, fixtureSettings());
    public static final Block SOCKET_OUTDOOR = register("socket_outdoor", OutletBlock::outdoor, fixtureSettings());
    public static final Block SOCKET_METER = register("socket_meter", MeterSocketBlock::new, fixtureSettings());
    public static final Block SOCKET_SINGLE = register("socket_single", s -> new OutletBlock(s, 1, 0), fixtureSettings());
    public static final Block SOCKET_DOUBLE = register("socket_double", s -> new OutletBlock(s, 2, 0), fixtureSettings());
    public static final Block SOCKET_USB = register("socket_usb", s -> new OutletBlock(s, PowerAdapter.Kind.USB_SOCKET), fixtureSettings());
    public static final Block SOCKET_USB_DC = register("socket_usb_dc", s -> new OutletBlock(s, PowerAdapter.Kind.USB_SOCKET_DC), fixtureSettings());
    public static final Block DC_TERMINAL = register("dc_terminal", DcTerminalBlock::new, fixtureSettings());
    public static final Block SOCKET_CEE_16 = register("socket_cee_16", s -> new OutletBlock(s, PlugType.CEE_16), fixtureSettings());
    public static final Block SOCKET_CEE_32 = register("socket_cee_32", s -> new OutletBlock(s, PlugType.CEE_32), fixtureSettings());
    public static final Block EXTENSION_LEAD_5 = register("extension_lead_5", s -> new OutletBlock(s, 4, 5), fixtureSettings());
    public static final Block EXTENSION_LEAD_10 = register("extension_lead_10", s -> new OutletBlock(s, 4, 10), fixtureSettings());
    public static final Block ENERGY_METER = register("energy_meter", EnergyMeterBlock::new, fixtureSettings());
    public static final Block DISTRIBUTION_PANEL = register("distribution_panel", PanelBlock::new, fixtureSettings());
    public static final Block MODULAR_PANEL_6 = register("modular_panel_6", s -> new ModularPanelBlock(s, 6), fixtureSettings());
    public static final Block MODULAR_PANEL_12 = register("modular_panel_12", s -> new ModularPanelBlock(s, 12), fixtureSettings());
    public static final Block GROUND_ROD = register("ground_rod", GroundRodBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.METAL).strength(1.5f, 6.0f).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).sound(SoundType.COPPER));
    public static final Block KNIFE_SWITCH = register(
        "knife_switch", KnifeSwitchBlock::new, switchgearSettings()
    );
    public static final Block CIRCUIT_BREAKER = register(
        "circuit_breaker", CircuitBreakerBlock::new, switchgearSettings()
    );
    /** The same breaker that also opens on a shock. */
    public static final Block RESIDUAL_CURRENT_BREAKER = register(
        "residual_current_breaker", CircuitBreakerBlock::new, switchgearSettings()
    );
    public static final Block FUSE_BOX = register(
        "fuse_box", FuseBoxBlock::new, switchgearSettings()
    );
    public static final Block CONTACTOR_RELAY = register(
        "contactor_relay", ContactorRelayBlock::new, switchgearSettings()
    );

    // --- Stationary Energy Storage Systems (BESS) ---
    public static final Block BATTERY_BLOCK_LIFEPO4 = register(
        "battery_block_lifepo4", s -> new BatteryBlock(s, BatteryChemistry.LIFEPO4, 15, 1), batterySettings()
    );
    public static final Block BATTERY_BLOCK_LEAD_ACID = register(
        "battery_block_lead_acid", s -> new BatteryBlock(s, BatteryChemistry.LEAD_ACID, 6, 1), batterySettings()
    );
    public static final Block BATTERY_BLOCK_LTO = register(
        "battery_block_lto", s -> new BatteryBlock(s, BatteryChemistry.LTO, 10, 1), batterySettings()
    );
    public static final Block BATTERY_RACK_MODULAR = register(
        "battery_rack_modular", BatteryRackBlock::new, batterySettings()
    );

    public static final Block CAPACITOR_BANK = register(
        "capacitor_bank", CapacitorBankBlock::new, conversionSettings()
    );
    public static final Block BATTERY_BENCH = register(
        "battery_bench", BatteryBenchBlock::new, batterySettings()
    );
    public static final Block BATTERY_CHARGER_MAINS = register(
        "battery_charger_mains", MainsChargerBlock::new, conversionSettings()
    );
    public static final Block BATTERY_CHARGER = register(
        "battery_charger", BatteryChargerBlock::new, fixtureSettings()
    );
    public static final Block BATTERY_BLOCK_NIMH = register(
        "battery_block_nimh", s -> new BatteryBlock(s, BatteryChemistry.NIMH, 20, 20), batterySettings()
    );
    public static final Block BATTERY_BLOCK_NICD = register(
        "battery_block_nicd", s -> new BatteryBlock(s, BatteryChemistry.NICD, 20, 25), batterySettings()
    );

    // --- Power Conversion: DC-DC Switched-Mode Converters & Linear LDO ---
    public static final Block CONVERTER_DC_BUCK = register(
        "converter_dc_buck", s -> new ConverterBlock(s, ConverterType.BUCK), conversionSettings()
    );
    public static final Block CONVERTER_DC_BOOST = register(
        "converter_dc_boost", s -> new ConverterBlock(s, ConverterType.BOOST), conversionSettings()
    );
    public static final Block CONVERTER_DC_BUCK_BOOST = register(
        "converter_dc_buck_boost", s -> new ConverterBlock(s, ConverterType.BUCK_BOOST), conversionSettings()
    );
    public static final Block REGULATOR_LINEAR_LDO = register(
        "regulator_linear_ldo", s -> new ConverterBlock(s, ConverterType.LINEAR_LDO), conversionSettings()
    );

    // --- Power Conversion: AC Transformers ---
    public static final Block TRANSFORMER_AC_STEP_DOWN = register(
        "transformer_ac_step_down", s -> new TransformerBlock(s, TransformerType.STEP_DOWN), conversionSettings()
    );
    public static final Block TRANSFORMER_AC_STEP_UP = register(
        "transformer_ac_step_up", s -> new TransformerBlock(s, TransformerType.STEP_UP), conversionSettings()
    );

    // --- Power Conversion: AC-DC Rectifiers ---
    public static final Block RECTIFIER_BRIDGE = register(
        "rectifier_bridge", s -> new RectifierBlock(s, RectifierType.BRIDGE), conversionSettings()
    );
    public static final Block RECTIFIER_ACTIVE_SYNCHRONOUS = register(
        "rectifier_active_synchronous", s -> new RectifierBlock(s, RectifierType.ACTIVE_SYNCHRONOUS), conversionSettings()
    );

    public static final Block RECTIFIER_THREE_PHASE = register(
        "rectifier_three_phase", ThreePhaseRectifierBlock::new, conversionSettings()
    );

    // --- Power Conversion: DC-AC Inverters ---
    public static final Block INVERTER_SQUARE_WAVE = register(
        "inverter_square_wave", s -> new InverterBlock(s, InverterType.SQUARE_WAVE), conversionSettings()
    );
    public static final Block INVERTER_MODIFIED_SINE = register(
        "inverter_modified_sine", s -> new InverterBlock(s, InverterType.MODIFIED_SINE), conversionSettings()
    );
    public static final Block INVERTER_PURE_SINE = register(
        "inverter_pure_sine", s -> new InverterBlock(s, InverterType.PURE_SINE), conversionSettings()
    );
    public static final Block INVERTER_GRID_TIE = register(
        "inverter_grid_tie", s -> new InverterBlock(s, InverterType.GRID_TIE), conversionSettings()
    );
    public static final Block INVERTER_HYBRID_ESS = register(
        "inverter_hybrid_ess", s -> new InverterBlock(s, InverterType.HYBRID_ESS), conversionSettings()
    );

    // --- Power Conversion: 230V AC to EU Converter ---
    public static final Block CONVERTER_FE = register("converter_fe", FeInverterBlock::new, conversionSettings());
    public static final Block CONVERTER_EU = register(
        "converter_eu", EuConverterBlock::new, conversionSettings()
    );

    // --- Power Generation & Renewable Systems ---
    public static final Block SOLAR_PANEL_MONOCRYSTALLINE = register(
        "solar_panel_monocrystalline", s -> new SolarPanelBlock(s, SolarPanelType.MONOCRYSTALLINE_PERC), solarSettings()
    );
    public static final Block SOLAR_PANEL_POLYCRYSTALLINE = register(
        "solar_panel_polycrystalline", s -> new SolarPanelBlock(s, SolarPanelType.POLYCRYSTALLINE), solarSettings()
    );
    public static final Block SOLAR_PANEL_THIN_FILM = register(
        "solar_panel_thin_film", s -> new SolarPanelBlock(s, SolarPanelType.THIN_FILM_CDTE), solarSettings()
    );
    public static final Block SOLAR_PANEL_CONCENTRATOR = register(
        "solar_panel_concentrator", s -> new SolarPanelBlock(s, SolarPanelType.CONCENTRATOR_CPV), solarSettings()
    );
    public static final Block CHARGE_CONTROLLER_MPPT = register(
        "charge_controller_mppt", ChargeControllerBlock::new, conversionSettings()
    );
    public static final Block GENERATOR_HAND_CRANK = register(
        "generator_hand_crank", HandCrankGeneratorBlock::new, generatorSettings()
    );
    public static final Block GENERATOR_PORTABLE_INVERTER = register(
        "generator_portable_inverter", PortableGeneratorBlock::new, generatorSettings()
    );

    public static final Block GENERATOR_THREE_PHASE = register(
        "generator_three_phase", ThreePhaseGeneratorBlock::new, generatorSettings()
    );

    // --- Portable power ---
    public static final Block SOLAR_PANEL_FOLDING_25 = register(
        "solar_panel_folding_25", s -> new FoldingPanelBlock(s, 25, 6.0, 9.0), portableSettings(SoundType.WOOL)
    );
    public static final Block SOLAR_PANEL_FOLDING_50 = register(
        "solar_panel_folding_50", s -> new FoldingPanelBlock(s, 50, 8.0, 12.0), portableSettings(SoundType.WOOL)
    );
    public static final Block SOLAR_PANEL_FOLDING_100 = register(
        "solar_panel_folding_100", s -> new FoldingPanelBlock(s, 100, 10.0, 15.0), portableSettings(SoundType.WOOL)
    );
    public static final PortablePowerBlock POWER_BANK_37 = (PortablePowerBlock) register(
        "power_bank_37", s -> new PortablePowerBlock(s, PortablePower.BANK_SMALL), portableSettings(SoundType.METAL)
    );
    public static final PortablePowerBlock POWER_BANK_74 = (PortablePowerBlock) register(
        "power_bank_74", s -> new PortablePowerBlock(s, PortablePower.BANK_LARGE), portableSettings(SoundType.METAL)
    );

    public static final PortablePowerBlock POWER_STATION_256 = (PortablePowerBlock) register(
        "power_station_256", s -> new PortablePowerBlock(s, PortablePower.STATION_SMALL), portableSettings(SoundType.METAL)
    );
    public static final PortablePowerBlock POWER_STATION_1024 = (PortablePowerBlock) register(
        "power_station_1024", s -> new PortablePowerBlock(s, PortablePower.STATION_MEDIUM), portableSettings(SoundType.METAL)
    );
    public static final PortablePowerBlock POWER_STATION_3600 = (PortablePowerBlock) register(
        "power_station_3600", s -> new PortablePowerBlock(s, PortablePower.STATION_LARGE), portableSettings(SoundType.METAL).strength(0.6f)
    );

    // --- Testing & Creative Hardware ---
    public static final Block CREATIVE_GENERATOR = register(
        "creative_generator", CreativeGeneratorBlock::new, creativeSettings()
    );
    public static final Block CREATIVE_LOAD = register(
        "creative_load", CreativeLoadBlock::new, creativeSettings()
    );

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> blockFactory, BlockBehaviour.Properties baseSettings) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name);
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
        Block block = blockFactory.apply(baseSettings);
        ALL_BLOCKS.put(id, block);
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    public static void initialize() {
        // Classloading trigger
    }
}
