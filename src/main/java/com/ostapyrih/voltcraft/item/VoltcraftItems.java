package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import java.util.Arrays;
import java.util.List;
import com.ostapyrih.voltcraft.item.tool.FuseCartridgeItem;
import com.ostapyrih.voltcraft.item.tool.WireStripperItem;
import com.ostapyrih.voltcraft.item.tool.ThermalCameraItem;
import com.ostapyrih.voltcraft.item.tool.OscilloscopeItem;
import com.ostapyrih.voltcraft.item.tool.ClampMeterItem;
import com.ostapyrih.voltcraft.item.tool.ElectricianGlovesItem;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.item.tool.MultimeterItem;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Registry of all raw metallurgy, semiconductor substrates, discrete components,
 * portable battery cells, and block items.
 */
public class VoltcraftItems {

    public static final Map<ResourceLocation, Item> ALL_ITEMS = new LinkedHashMap<>();

    // --- Block Items for Ores ---
    public static final Item ORE_BAUXITE = registerBlockItem("ore_bauxite", VoltcraftBlocks.ORE_BAUXITE);
    public static final Item DEEPSLATE_ORE_BAUXITE = registerBlockItem("deepslate_ore_bauxite", VoltcraftBlocks.DEEPSLATE_ORE_BAUXITE);
    public static final Item ORE_GALENA = registerBlockItem("ore_galena", VoltcraftBlocks.ORE_GALENA);
    public static final Item DEEPSLATE_ORE_GALENA = registerBlockItem("deepslate_ore_galena", VoltcraftBlocks.DEEPSLATE_ORE_GALENA);
    public static final Item ORE_SPHALERITE = registerBlockItem("ore_sphalerite", VoltcraftBlocks.ORE_SPHALERITE);
    public static final Item DEEPSLATE_ORE_SPHALERITE = registerBlockItem("deepslate_ore_sphalerite", VoltcraftBlocks.DEEPSLATE_ORE_SPHALERITE);
    public static final Item ORE_SPODUMENE = registerBlockItem("ore_spodumene", VoltcraftBlocks.ORE_SPODUMENE);
    public static final Item DEEPSLATE_ORE_SPODUMENE = registerBlockItem("deepslate_ore_spodumene", VoltcraftBlocks.DEEPSLATE_ORE_SPODUMENE);
    public static final Item ORE_PENTLANDITE = registerBlockItem("ore_pentlandite", VoltcraftBlocks.ORE_PENTLANDITE);
    public static final Item DEEPSLATE_ORE_PENTLANDITE = registerBlockItem("deepslate_ore_pentlandite", VoltcraftBlocks.DEEPSLATE_ORE_PENTLANDITE);
    public static final Item ORE_HIGH_PURITY_QUARTZ = registerBlockItem("ore_high_purity_quartz", VoltcraftBlocks.ORE_HIGH_PURITY_QUARTZ);
    public static final Item DEEPSLATE_ORE_QUARTZ = registerBlockItem("deepslate_ore_quartz", VoltcraftBlocks.DEEPSLATE_ORE_QUARTZ);

    // --- Conductors & Transmission Lines ---
    public static final Item CABLE_COPPER_BARE = registerBlockItem("cable_copper_bare", VoltcraftBlocks.CABLE_COPPER_BARE);
    public static final Item CABLE_COPPER_INSULATED = registerItem("cable_copper_insulated", s -> new WireItem(ConductorType.INSULATED_COPPER, s));
    public static final Item CABLE_COPPER_HEAVY = registerItem("cable_copper_heavy", s -> new WireItem(ConductorType.HEAVY_COPPER, s));
    public static final Item CABLE_MAINS = registerItem("cable_mains", s -> new WireItem(ConductorType.MAINS_CABLE, s));
    public static final Item CORD_EURO = registerItem("cord_euro", s -> new CordItem(PlugType.EURO, s));
    public static final Item CORD_SCHUKO = registerItem("cord_schuko", s -> new CordItem(PlugType.SCHUKO, s));
    public static final Item CORD_CEE_16 = registerItem("cord_cee_16", s -> new CordItem(PlugType.CEE_16, s));
    public static final Item CORD_CEE_32 = registerItem("cord_cee_32", s -> new CordItem(PlugType.CEE_32, s));
    public static final Item CORD_USB = registerItem("cord_usb", s -> new CordItem(PlugType.USB, s));
    public static final Item ADAPTER_USB = registerItem("adapter_usb", s -> new AdapterItem(PowerAdapter.Kind.USB, s));
    public static final Item ADAPTER_USB_C = registerItem("adapter_usb_c", s -> new AdapterItem(PowerAdapter.Kind.USB_C, s));
    public static final Item ADAPTER_DC_12 = registerItem("adapter_dc_12", s -> new AdapterItem(PowerAdapter.Kind.DC_12, s));
    public static final Item ADAPTER_DC_24 = registerItem("adapter_dc_24", s -> new AdapterItem(PowerAdapter.Kind.DC_24, s));
    public static final Item CORD_USB_C = registerItem("cord_usb_c", s -> new CordItem(PlugType.USB_C, s));
    public static final Item CORD_DC_12 = registerItem("cord_dc_12", s -> new CordItem(PlugType.DC_12, s));
    public static final Item CORD_DC_24 = registerItem("cord_dc_24", s -> new CordItem(PlugType.DC_24, s));
    public static final Item CORD_SOLAR = registerItem("cord_solar", s -> new CordItem(PlugType.SOLAR, s));
    public static final Item SOLAR_PANEL_FOLDING_25 = registerBlockItem("solar_panel_folding_25", VoltcraftBlocks.SOLAR_PANEL_FOLDING_25);
    public static final Item SOLAR_PANEL_FOLDING_50 = registerBlockItem("solar_panel_folding_50", VoltcraftBlocks.SOLAR_PANEL_FOLDING_50);
    public static final Item SOLAR_PANEL_FOLDING_100 = registerBlockItem("solar_panel_folding_100", VoltcraftBlocks.SOLAR_PANEL_FOLDING_100);
    public static final Item POWER_BANK_37 = registerItem("power_bank_37", s -> new PowerBankItem(VoltcraftBlocks.POWER_BANK_37, s));
    public static final Item POWER_BANK_74 = registerItem("power_bank_74", s -> new PowerBankItem(VoltcraftBlocks.POWER_BANK_74, s));
    public static final Item POWER_STATION_256 = registerItem("power_station_256", s -> new PowerStationItem(VoltcraftBlocks.POWER_STATION_256, s));
    public static final Item POWER_STATION_1024 = registerItem("power_station_1024", s -> new PowerStationItem(VoltcraftBlocks.POWER_STATION_1024, s));
    public static final Item POWER_STATION_3600 = registerItem("power_station_3600", s -> new PowerStationItem(VoltcraftBlocks.POWER_STATION_3600, s));
    public static final Item CABLE_LOW_VOLTAGE = registerItem("cable_low_voltage", s -> new WireItem(ConductorType.LOW_VOLTAGE_CABLE, s));
    public static final Item CABLE_ALUMINUM_TRANSMISSION = registerBlockItem("cable_aluminum_transmission", VoltcraftBlocks.CABLE_ALUMINUM_TRANSMISSION);
    public static final Item CABLE_SILVER_PRECISION = registerItem("cable_silver_precision", s -> new WireItem(ConductorType.SILVER_PRECISION, s));
    public static final Item CABLE_GOLD_BUS = registerItem("cable_gold_bus", s -> new WireItem(ConductorType.GOLD_BUS, s));
    public static final Item CABLE_STEEL_FENCE = registerBlockItem("cable_steel_fence", VoltcraftBlocks.CABLE_STEEL_FENCE);
    public static final Item CABLE_NICHROME_HEATING = registerBlockItem("cable_nichrome_heating", VoltcraftBlocks.CABLE_NICHROME_HEATING);
    public static final Item CONDUIT_SUPERCONDUCTOR = registerBlockItem("conduit_superconductor", VoltcraftBlocks.CONDUIT_SUPERCONDUCTOR);

    // --- Switchgear & Safety Hardware ---
    public static final Item COPPER_BUSBAR = registerBlockItem("copper_busbar", VoltcraftBlocks.COPPER_BUSBAR);
    public static final Item JUNCTION_BOX = registerBlockItem("junction_box", VoltcraftBlocks.JUNCTION_BOX);
    public static final Item WALL_GLAND = registerBlockItem("wall_gland", VoltcraftBlocks.WALL_GLAND);
    public static final Item LIGHT_SWITCH = registerBlockItem("light_switch", VoltcraftBlocks.LIGHT_SWITCH);
    public static final Item JUNCTION_BOX_OUTDOOR = registerBlockItem("junction_box_outdoor", VoltcraftBlocks.JUNCTION_BOX_OUTDOOR);
    public static final Item SWITCH_TWO_WAY = registerBlockItem("switch_two_way", VoltcraftBlocks.SWITCH_TWO_WAY);
    public static final Item SWITCH_CROSSOVER = registerBlockItem("switch_crossover", VoltcraftBlocks.SWITCH_CROSSOVER);
    public static final Item DIMMER = registerBlockItem("dimmer", VoltcraftBlocks.DIMMER);
    public static final Item TIMER_SWITCH = registerBlockItem("timer_switch", VoltcraftBlocks.TIMER_SWITCH);
    public static final Item SOCKET_OUTDOOR = registerBlockItem("socket_outdoor", VoltcraftBlocks.SOCKET_OUTDOOR);
    public static final Item SOCKET_METER = registerBlockItem("socket_meter", VoltcraftBlocks.SOCKET_METER);
    public static final Item SOCKET_SINGLE = registerBlockItem("socket_single", VoltcraftBlocks.SOCKET_SINGLE);
    public static final Item SOCKET_DOUBLE = registerBlockItem("socket_double", VoltcraftBlocks.SOCKET_DOUBLE);
    public static final Item SOCKET_USB = registerBlockItem("socket_usb", VoltcraftBlocks.SOCKET_USB);
    public static final Item SOCKET_USB_DC = registerBlockItem("socket_usb_dc", VoltcraftBlocks.SOCKET_USB_DC);
    public static final Item DC_TERMINAL = registerBlockItem("dc_terminal", VoltcraftBlocks.DC_TERMINAL);
    public static final Item SOCKET_CEE_16 = registerBlockItem("socket_cee_16", VoltcraftBlocks.SOCKET_CEE_16);
    public static final Item SOCKET_CEE_32 = registerBlockItem("socket_cee_32", VoltcraftBlocks.SOCKET_CEE_32);
    public static final Item EXTENSION_LEAD_5 = registerBlockItem("extension_lead_5", VoltcraftBlocks.EXTENSION_LEAD_5);
    public static final Item EXTENSION_LEAD_10 = registerBlockItem("extension_lead_10", VoltcraftBlocks.EXTENSION_LEAD_10);
    public static final Item ENERGY_METER = registerBlockItem("energy_meter", VoltcraftBlocks.ENERGY_METER);
    public static final Item DISTRIBUTION_PANEL = registerBlockItem("distribution_panel", VoltcraftBlocks.DISTRIBUTION_PANEL);
    public static final Item MODULAR_PANEL_6 = registerBlockItem("modular_panel_6", VoltcraftBlocks.MODULAR_PANEL_6);
    public static final Item MODULAR_PANEL_12 = registerBlockItem("modular_panel_12", VoltcraftBlocks.MODULAR_PANEL_12);
    /** Every {@link PanelModule}, in its order. */
    public static final List<Item> PANEL_MODULES = Arrays.stream(PanelModule.values())
        .map(module -> registerItem("panel_module_" + module.getSerializedName(), s -> new PanelModuleItem(module, s))).toList();
    public static final Item GROUND_ROD = registerBlockItem("ground_rod", VoltcraftBlocks.GROUND_ROD);
    public static final Item KNIFE_SWITCH = registerBlockItem("knife_switch", VoltcraftBlocks.KNIFE_SWITCH);
    public static final Item CIRCUIT_BREAKER = registerBlockItem("circuit_breaker", VoltcraftBlocks.CIRCUIT_BREAKER);
    public static final Item RESIDUAL_CURRENT_BREAKER = registerBlockItem("residual_current_breaker", VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
    public static final Item FUSE_BOX = registerBlockItem("fuse_box", VoltcraftBlocks.FUSE_BOX);
    public static final Item CONTACTOR_RELAY = registerBlockItem("contactor_relay", VoltcraftBlocks.CONTACTOR_RELAY);

    // --- Stationary Energy Storage (BESS) ---
    public static final Item BATTERY_BLOCK_LIFEPO4 = registerBlockItem("battery_block_lifepo4", VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
    public static final Item BATTERY_BLOCK_LEAD_ACID = registerBlockItem("battery_block_lead_acid", VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID);
    public static final Item BATTERY_BLOCK_LTO = registerBlockItem("battery_block_lto", VoltcraftBlocks.BATTERY_BLOCK_LTO);
    public static final Item BATTERY_RACK_MODULAR = registerBlockItem("battery_rack_modular", VoltcraftBlocks.BATTERY_RACK_MODULAR);
    public static final Item BATTERY_BENCH = registerBlockItem("battery_bench", VoltcraftBlocks.BATTERY_BENCH);
    public static final Item BATTERY_CHARGER_MAINS = registerBlockItem("battery_charger_mains", VoltcraftBlocks.BATTERY_CHARGER_MAINS);
    public static final Item BATTERY_CHARGER = registerBlockItem("battery_charger", VoltcraftBlocks.BATTERY_CHARGER);
    public static final Item CAPACITOR_BANK = registerBlockItem("capacitor_bank", VoltcraftBlocks.CAPACITOR_BANK);
    public static final Item BATTERY_BLOCK_NIMH = registerBlockItem("battery_block_nimh", VoltcraftBlocks.BATTERY_BLOCK_NIMH);
    public static final Item BATTERY_BLOCK_NICD = registerBlockItem("battery_block_nicd", VoltcraftBlocks.BATTERY_BLOCK_NICD);

    // --- Power Conversion: DC-DC Converters & Linear LDO ---
    public static final Item CONVERTER_DC_BUCK = registerBlockItem("converter_dc_buck", VoltcraftBlocks.CONVERTER_DC_BUCK);
    public static final Item CONVERTER_DC_BOOST = registerBlockItem("converter_dc_boost", VoltcraftBlocks.CONVERTER_DC_BOOST);
    public static final Item CONVERTER_DC_BUCK_BOOST = registerBlockItem("converter_dc_buck_boost", VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST);
    public static final Item REGULATOR_LINEAR_LDO = registerBlockItem("regulator_linear_ldo", VoltcraftBlocks.REGULATOR_LINEAR_LDO);

    public static final Item TRANSFORMER_AC_STEP_DOWN = registerBlockItem("transformer_ac_step_down", VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN);
    public static final Item TRANSFORMER_AC_STEP_UP = registerBlockItem("transformer_ac_step_up", VoltcraftBlocks.TRANSFORMER_AC_STEP_UP);

    public static final Item RECTIFIER_BRIDGE = registerBlockItem("rectifier_bridge", VoltcraftBlocks.RECTIFIER_BRIDGE);
    public static final Item RECTIFIER_THREE_PHASE = registerBlockItem("rectifier_three_phase", VoltcraftBlocks.RECTIFIER_THREE_PHASE);
    public static final Item RECTIFIER_ACTIVE_SYNCHRONOUS = registerBlockItem("rectifier_active_synchronous", VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS);

    public static final Item INVERTER_SQUARE_WAVE = registerBlockItem("inverter_square_wave", VoltcraftBlocks.INVERTER_SQUARE_WAVE);
    public static final Item INVERTER_MODIFIED_SINE = registerBlockItem("inverter_modified_sine", VoltcraftBlocks.INVERTER_MODIFIED_SINE);
    public static final Item INVERTER_PURE_SINE = registerBlockItem("inverter_pure_sine", VoltcraftBlocks.INVERTER_PURE_SINE);
    public static final Item INVERTER_GRID_TIE = registerBlockItem("inverter_grid_tie", VoltcraftBlocks.INVERTER_GRID_TIE);
    public static final Item INVERTER_HYBRID_ESS = registerBlockItem("inverter_hybrid_ess", VoltcraftBlocks.INVERTER_HYBRID_ESS);

    public static final Item CONVERTER_FE = registerBlockItem("converter_fe", VoltcraftBlocks.CONVERTER_FE);
    public static final Item CONVERTER_EU = registerBlockItem("converter_eu", VoltcraftBlocks.CONVERTER_EU);

    // --- Power Generation & Renewable Systems ---
    public static final Item SOLAR_PANEL_MONOCRYSTALLINE = registerBlockItem("solar_panel_monocrystalline", VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE);
    public static final Item SOLAR_PANEL_POLYCRYSTALLINE = registerBlockItem("solar_panel_polycrystalline", VoltcraftBlocks.SOLAR_PANEL_POLYCRYSTALLINE);
    public static final Item SOLAR_PANEL_THIN_FILM = registerBlockItem("solar_panel_thin_film", VoltcraftBlocks.SOLAR_PANEL_THIN_FILM);
    public static final Item SOLAR_PANEL_CONCENTRATOR = registerBlockItem("solar_panel_concentrator", VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR);
    public static final Item CHARGE_CONTROLLER_MPPT = registerBlockItem("charge_controller_mppt", VoltcraftBlocks.CHARGE_CONTROLLER_MPPT);
    public static final Item GENERATOR_HAND_CRANK = registerBlockItem("generator_hand_crank", VoltcraftBlocks.GENERATOR_HAND_CRANK);
    public static final Item GENERATOR_PORTABLE_INVERTER = registerBlockItem("generator_portable_inverter", VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER);
    public static final Item GENERATOR_THREE_PHASE = registerBlockItem("generator_three_phase", VoltcraftBlocks.GENERATOR_THREE_PHASE);

    // --- Testing & Creative Hardware ---
    public static final Item CREATIVE_GENERATOR = registerBlockItem("creative_generator", VoltcraftBlocks.CREATIVE_GENERATOR);
    public static final Item CREATIVE_LOAD = registerBlockItem("creative_load", VoltcraftBlocks.CREATIVE_LOAD);

    // --- Raw Ores ---
    public static final Item RAW_BAUXITE = registerItem("raw_bauxite", Item::new);
    public static final Item RAW_GALENA = registerItem("raw_galena", Item::new);
    public static final Item RAW_SPHALERITE = registerItem("raw_sphalerite", Item::new);
    public static final Item RAW_SPODUMENE = registerItem("raw_spodumene", Item::new);
    public static final Item RAW_PENTLANDITE = registerItem("raw_pentlandite", Item::new);

    // --- Refined Ingots, Dusts & Nuggets ---
    public static final Item ALUMINUM_INGOT = registerItem("aluminum_ingot", Item::new);
    public static final Item LEAD_INGOT = registerItem("lead_ingot", Item::new);
    public static final Item ZINC_INGOT = registerItem("zinc_ingot", Item::new);
    public static final Item LITHIUM_INGOT = registerItem("lithium_ingot", Item::new);
    public static final Item NICKEL_INGOT = registerItem("nickel_ingot", Item::new);
    public static final Item SILVER_INGOT = registerItem("silver_ingot", Item::new);
    public static final Item SILVER_NUGGET = registerItem("silver_nugget", Item::new);
    public static final Item PURE_SILICA_DUST = registerItem("pure_silica_dust", Item::new);

    // --- Specialized Alloys & Polymers ---
    public static final Item NICHROME_INGOT = registerItem("nichrome_ingot", Item::new);
    public static final Item FUSE_ALLOY_INGOT = registerItem("fuse_alloy_ingot", Item::new);
    public static final Item RUBBER_SHEET = registerItem("rubber_sheet", Item::new);

    // --- Semiconductor Chain ---
    public static final Item SILICON_BOULE = registerItem("silicon_boule", Item::new);
    public static final Item SILICON_WAFER = registerItem("silicon_wafer", Item::new);
    public static final Item DOPED_WAFER_P = registerItem("doped_wafer_p", Item::new);
    public static final Item DOPED_WAFER_N = registerItem("doped_wafer_n", Item::new);
    public static final Item PHOTOVOLTAIC_CELL = registerItem("photovoltaic_cell", Item::new);

    // --- Discrete Electronic Components ---
    public static final Item MOSFET_POWER_TRANSISTOR = registerItem("mosfet_power_transistor", Item::new);
    public static final Item SCHOTTKY_DIODE = registerItem("schottky_diode", Item::new);
    public static final Item FILTER_CAPACITOR_ELECTROLYTIC = registerItem("filter_capacitor_electrolytic", Item::new);
    public static final Item COPPER_MAGNET_WIRE = registerItem("copper_magnet_wire", Item::new);
    public static final Item TRANSFORMER_CORE_LAMINATED = registerItem("transformer_core_laminated", Item::new);
    public static final Item BMS_LOGIC_BOARD = registerItem("bms_logic_board", Item::new);

    // --- Portable Battery Cells (Item Form) ---
    public static final Item BATTERY_18650_LI_ION = registerItem("battery_18650_li_ion", s -> new BatteryCellItem(s, BatteryChemistry.LI_ION_18650));
    public static final Item BATTERY_21700_HIGH_DRAIN = registerItem("battery_21700_high_drain", s -> new BatteryCellItem(s, BatteryChemistry.LI_ION_21700));
    public static final Item BATTERY_CELL_ALKALINE = registerItem("battery_cell_alkaline", s -> new BatteryCellItem(s, BatteryChemistry.ALKALINE));
    public static final Item BATTERY_CELL_ALKALINE_AAA = registerItem("battery_cell_alkaline_aaa", s -> new BatteryCellItem(s, BatteryChemistry.ALKALINE_AAA));
    public static final Item BATTERY_CELL_NIMH_AAA = registerItem("battery_cell_nimh_aaa", s -> new BatteryCellItem(s, BatteryChemistry.NIMH_AAA));
    public static final Item BATTERY_CELL_ZINC_CARBON = registerItem("battery_cell_zinc_carbon", s -> new BatteryCellItem(s, BatteryChemistry.ZINC_CARBON));
    public static final Item BATTERY_COIN_CR2032 = registerItem("battery_coin_cr2032", s -> new BatteryCellItem(s, BatteryChemistry.COIN_CR2032));
    public static final Item BATTERY_CELL_LISOCL2 = registerItem("battery_cell_lisocl2", s -> new BatteryCellItem(s, BatteryChemistry.LITHIUM_THIONYL));
    public static final Item BATTERY_CELL_NICD = registerItem("battery_cell_nicd", s -> new BatteryCellItem(s, BatteryChemistry.NICD));
    public static final Item BATTERY_CELL_NIMH = registerItem("battery_cell_nimh", s -> new BatteryCellItem(s, BatteryChemistry.NIMH));

    // --- Instruments ---
    public static final Item MULTIMETER = registerItem("multimeter", MultimeterItem::new);
    public static final Item ELECTRICIAN_GLOVES = registerItem("electrician_gloves", ElectricianGlovesItem::new);

    public static final Item CLAMP_METER = registerItem("clamp_meter", ClampMeterItem::new);
    public static final Item OSCILLOSCOPE_TABLET = registerItem("oscilloscope_tablet", OscilloscopeItem::new);
    public static final Item THERMAL_IMAGING_CAMERA = registerItem("thermal_imaging_camera", ThermalCameraItem::new);
    public static final Item WIRE_STRIPPER_PLIERS = registerItem("wire_stripper_pliers", WireStripperItem::new);
    public static final Item FUSE_CARTRIDGE_10A = registerItem("fuse_cartridge_10a", s -> new FuseCartridgeItem(s, 10));
    public static final Item FUSE_CARTRIDGE_16A = registerItem("fuse_cartridge_16a", s -> new FuseCartridgeItem(s, 16));
    public static final Item FUSE_CARTRIDGE_32A = registerItem("fuse_cartridge_32a", s -> new FuseCartridgeItem(s, 32));
    public static final Item FUSE_CARTRIDGE_64A = registerItem("fuse_cartridge_64a", s -> new FuseCartridgeItem(s, 64));
    public static final List<Item> FUSE_CARTRIDGES = List.of(FUSE_CARTRIDGE_10A, FUSE_CARTRIDGE_16A, FUSE_CARTRIDGE_32A, FUSE_CARTRIDGE_64A);

    private static Item registerItem(String name, Function<Item.Properties, Item> itemFactory) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item item = itemFactory.apply(new Item.Properties());
        ALL_ITEMS.put(id, item);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Item registerBlockItem(String name, Block block) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        BlockItem item = new BlockItem(block, new Item.Properties());
        ALL_ITEMS.put(id, item);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void initialize() {
        // Trigger static init
    }
}
