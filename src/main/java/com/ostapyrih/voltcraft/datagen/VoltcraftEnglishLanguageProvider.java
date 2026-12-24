package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.minecraft.data.PackOutput;
import com.ostapyrih.voltcraft.item.VoltcraftItems;

/**
 * Generates en_us.json translations for all VoltCraft blocks, items, and creative tabs.
 */
public class VoltcraftEnglishLanguageProvider extends LanguageProvider {

    public VoltcraftEnglishLanguageProvider(PackOutput output) {
        super(output, Voltcraft.MOD_ID, "en_us");
    }

    @Override
    protected void addTranslations() {
        // Creative Tabs
        add("itemGroup.voltcraft.materials", "VoltCraft: Materials & Metallurgy");
        add("itemGroup.voltcraft.components", "VoltCraft: Electronics & Components");
        add("itemGroup.voltcraft.grid", "VoltCraft: Power & Grid");

        registerBlock("ore_bauxite", "Bauxite Ore");
        registerBlock("deepslate_ore_bauxite", "Deepslate Bauxite Ore");
        registerBlock("ore_galena", "Galena Ore");
        registerBlock("deepslate_ore_galena", "Deepslate Galena Ore");
        registerBlock("ore_sphalerite", "Sphalerite Ore");
        registerBlock("deepslate_ore_sphalerite", "Deepslate Sphalerite Ore");
        registerBlock("ore_spodumene", "Spodumene Ore");
        registerBlock("deepslate_ore_spodumene", "Deepslate Spodumene Ore");
        registerBlock("ore_pentlandite", "Pentlandite Ore");
        registerBlock("deepslate_ore_pentlandite", "Deepslate Pentlandite Ore");
        registerBlock("ore_high_purity_quartz", "High-Purity Quartz Ore");
        registerBlock("deepslate_ore_quartz", "Deepslate Quartz Ore");

        // Conductors & Cables
        registerBlock("cable_copper_bare", "Bare Copper Wire");
        registerBlock("cable_copper_insulated", "Insulated Copper Cable");
        registerBlock("cable_copper_heavy", "Heavy Industrial Copper Cable");
        registerBlock("cable_aluminum_transmission", "Aluminum Transmission Line");
        registerBlock("cable_silver_precision", "Silver Precision Wire");
        registerBlock("cable_gold_bus", "Gold Bus Cable");
        registerBlock("cable_steel_fence", "Galvanized Steel Fence Wire");
        registerBlock("cable_nichrome_heating", "Nichrome Heating Wire");
        registerBlock("conduit_superconductor", "Cryogenic Superconductor Conduit");

        // Switchgear & Safety Hardware
        registerBlock("copper_busbar", "Copper Busbar");
        registerBlock("junction_box", "Junction Box");
        registerBlock("knife_switch", "Manual Knife Switch");
        registerBlock("circuit_breaker", "Resettable Circuit Breaker");
        registerBlock("fuse_box", "Cartridge Fuse Box");
        registerBlock("contactor_relay", "Electromagnetic Contactor Relay");

        // Stationary Energy Storage Systems (BESS)
        registerBlock("battery_block_lifepo4", "LiFePO4 Battery Block (48V 100Ah)");
        registerBlock("battery_block_lead_acid", "Heavy Lead-Acid Battery Bank (12V 120Ah)");
        registerBlock("battery_block_lto", "Lithium-Titanate (LTO) Block (24V 60Ah)");
        registerBlock("battery_rack_modular", "Modular 18650 Battery Rack");
        registerBlock("battery_block_nimh", "NiMH Battery Pack Block (24V 50Ah)");
        registerBlock("battery_block_nicd", "NiCd Battery Pack Block (24V 30Ah)");

        // Power Conversion: DC-DC Converters & Linear LDO
        registerBlock("converter_dc_buck", "Buck Step-Down Converter");
        registerBlock("converter_dc_boost", "Boost Step-Up Converter");
        registerBlock("converter_dc_buck_boost", "Buck-Boost SEPIC Converter");
        registerBlock("regulator_linear_ldo", "Linear LDO Voltage Regulator");

        // Power Conversion: AC Transformers
        registerBlock("transformer_ac_step_down", "AC Step-Down Transformer (230V to 24V)");
        registerBlock("transformer_ac_step_up", "AC Step-Up Transformer (24V to 230V)");

        // Power Conversion: AC-DC Rectifiers
        registerBlock("rectifier_bridge", "Full-Wave Bridge Rectifier");
        registerBlock("rectifier_active_synchronous", "Active Synchronous Rectifier");

        // Power Conversion: DC-AC Inverters
        registerBlock("inverter_square_wave", "Square Wave Inverter (1500W)");
        registerBlock("inverter_modified_sine", "Modified Sine Wave Inverter (3000W)");
        registerBlock("inverter_pure_sine", "Pure Sine Wave SPWM Inverter (5000W)");
        registerBlock("inverter_grid_tie", "Synchronous Grid-Tie Inverter (6000W)");
        registerBlock("inverter_hybrid_ess", "Hybrid Multi-Mode Inverter ESS (8000W)");

        // Power Conversion: 230V AC to E Energy Bridge
        registerBlock("converter_eu", "Rotary Energy Bridge (230V AC to FE)");

        // Power Generation & Renewable Systems
        registerBlock("solar_panel_monocrystalline", "Monocrystalline PERC Solar Panel (215W)");
        registerBlock("solar_panel_polycrystalline", "Polycrystalline Solar Panel (170W)");
        registerBlock("solar_panel_thin_film", "Thin-Film CdTe Solar Panel (150W)");
        registerBlock("solar_panel_concentrator", "Concentrated Photovoltaic Panel (380W CPV)");
        registerBlock("charge_controller_mppt", "MPPT Solar Charge Controller (60A)");
        registerBlock("generator_hand_crank", "Hand-Crank DC Dynamo (100W)");
        registerBlock("generator_portable_inverter", "Portable Inverter Generator (1.8kW 230V AC)");

        // Testing & Creative Hardware
        registerBlock("creative_generator", "Creative Power Generator");
        registerBlock("creative_load", "Creative Electrical Load");

        // Raw Ores
        add(VoltcraftItems.RAW_BAUXITE, "Raw Bauxite");
        add(VoltcraftItems.RAW_GALENA, "Raw Galena");
        add(VoltcraftItems.RAW_SPHALERITE, "Raw Sphalerite");
        add(VoltcraftItems.RAW_SPODUMENE, "Raw Spodumene");
        add(VoltcraftItems.RAW_PENTLANDITE, "Raw Pentlandite");

        // Refined Metals & Mineral Dusts
        add(VoltcraftItems.ALUMINUM_INGOT, "Aluminum Ingot");
        add(VoltcraftItems.LEAD_INGOT, "Lead Ingot");
        add(VoltcraftItems.ZINC_INGOT, "Zinc Ingot");
        add(VoltcraftItems.LITHIUM_INGOT, "Lithium Ingot");
        add(VoltcraftItems.NICKEL_INGOT, "Nickel Ingot");
        add(VoltcraftItems.SILVER_INGOT, "Silver Ingot");
        add(VoltcraftItems.SILVER_NUGGET, "Silver Nugget");
        add(VoltcraftItems.PURE_SILICA_DUST, "High-Purity Silica Dust");

        // Engineering Alloys & Insulation
        add(VoltcraftItems.NICHROME_INGOT, "Nichrome Ingot");
        add(VoltcraftItems.FUSE_ALLOY_INGOT, "Eutectic Fuse Alloy Ingot");
        add(VoltcraftItems.RUBBER_SHEET, "Vulcanized Rubber Dielectric Sheet");

        // Semiconductors & Photovoltaics
        add(VoltcraftItems.SILICON_BOULE, "Monocrystalline Silicon Boule");
        add(VoltcraftItems.SILICON_WAFER, "Polished Silicon Wafer");
        add(VoltcraftItems.DOPED_WAFER_P, "P-Doped Silicon Wafer");
        add(VoltcraftItems.DOPED_WAFER_N, "N-Doped Silicon Wafer");
        add(VoltcraftItems.PHOTOVOLTAIC_CELL, "Photovoltaic Solar Cell");

        // Power Electronics & Discrete Components
        add(VoltcraftItems.MOSFET_POWER_TRANSISTOR, "Power MOSFET Transistor");
        add(VoltcraftItems.SCHOTTKY_DIODE, "Schottky Barrier Diode");
        add(VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC, "Electrolytic Filter Capacitor");
        add(VoltcraftItems.COPPER_MAGNET_WIRE, "Enameled Copper Magnet Wire");
        add(VoltcraftItems.TRANSFORMER_CORE_LAMINATED, "Laminated Transformer Core");
        add(VoltcraftItems.BMS_LOGIC_BOARD, "Battery Management System (BMS) Board");

        // Portable Battery Cells (Item Form)
        add(VoltcraftItems.BATTERY_18650_LI_ION, "18650 Li-Ion Cell (3.7V 3000mAh)");
        add(VoltcraftItems.BATTERY_21700_HIGH_DRAIN, "21700 High-Drain Li-Ion Cell (3.7V 5000mAh)");
        add(VoltcraftItems.BATTERY_CELL_ALKALINE, "Alkaline Cell (1.5V 2000mAh)");
        add(VoltcraftItems.BATTERY_CELL_ZINC_CARBON, "Zinc-Carbon Cell (1.5V 800mAh)");
        add(VoltcraftItems.BATTERY_COIN_CR2032, "CR2032 Lithium Coin Cell (3.0V 220mAh)");
        add(VoltcraftItems.BATTERY_CELL_LISOCL2, "Industrial Li-SOCl2 Backup Cell (3.6V 1500mAh)");
        add(VoltcraftItems.BATTERY_CELL_NICD, "NiCd Rechargeable Cell (1.2V 1200mAh)");
        add(VoltcraftItems.BATTERY_CELL_NIMH, "NiMH Rechargeable Cell (1.2V 2500mAh)");
    }

    private void registerBlock(String name, String translation) {
        add("block.voltcraft." + name, translation);
    }
}
