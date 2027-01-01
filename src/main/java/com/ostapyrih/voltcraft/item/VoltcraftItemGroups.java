package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * Creative mode tabs for VoltCraft, separating raw metallurgy, components & batteries, and power grid hardware.
 */
public class VoltcraftItemGroups {

    public static final CreativeModeTab MATERIALS_GROUP = Registry.register(
        BuiltInRegistries.CREATIVE_MODE_TAB,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "materials"),
        CreativeModeTab.builder()
            .icon(() -> new ItemStack(VoltcraftItems.ALUMINUM_INGOT))
            .title(Component.translatable("itemGroup.voltcraft.materials"))
            .displayItems((displayContext, entries) -> {
                // Stone & Deepslate Ores
                entries.accept(VoltcraftBlocks.ORE_BAUXITE);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_BAUXITE);
                entries.accept(VoltcraftBlocks.ORE_GALENA);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_GALENA);
                entries.accept(VoltcraftBlocks.ORE_SPHALERITE);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_SPHALERITE);
                entries.accept(VoltcraftBlocks.ORE_SPODUMENE);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_SPODUMENE);
                entries.accept(VoltcraftBlocks.ORE_PENTLANDITE);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_PENTLANDITE);
                entries.accept(VoltcraftBlocks.ORE_HIGH_PURITY_QUARTZ);
                entries.accept(VoltcraftBlocks.DEEPSLATE_ORE_QUARTZ);

                // Raw Ores
                entries.accept(VoltcraftItems.RAW_BAUXITE);
                entries.accept(VoltcraftItems.RAW_GALENA);
                entries.accept(VoltcraftItems.RAW_SPHALERITE);
                entries.accept(VoltcraftItems.RAW_SPODUMENE);
                entries.accept(VoltcraftItems.RAW_PENTLANDITE);

                // Refined Ingots & Mineral Dusts
                entries.accept(VoltcraftItems.ALUMINUM_INGOT);
                entries.accept(VoltcraftItems.LEAD_INGOT);
                entries.accept(VoltcraftItems.ZINC_INGOT);
                entries.accept(VoltcraftItems.LITHIUM_INGOT);
                entries.accept(VoltcraftItems.NICKEL_INGOT);
                entries.accept(VoltcraftItems.SILVER_INGOT);
                entries.accept(VoltcraftItems.SILVER_NUGGET);
                entries.accept(VoltcraftItems.PURE_SILICA_DUST);

                // Engineering Alloys & Insulation
                entries.accept(VoltcraftItems.NICHROME_INGOT);
                entries.accept(VoltcraftItems.FUSE_ALLOY_INGOT);
                entries.accept(VoltcraftItems.RUBBER_SHEET);
            })
            .build()
    );

    public static final CreativeModeTab COMPONENTS_GROUP = Registry.register(
        BuiltInRegistries.CREATIVE_MODE_TAB,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "components"),
        CreativeModeTab.builder()
            .icon(() -> new ItemStack(VoltcraftItems.BMS_LOGIC_BOARD))
            .title(Component.translatable("itemGroup.voltcraft.components"))
            .displayItems((displayContext, entries) -> {
                // Semiconductors & Photovoltaics
                entries.accept(VoltcraftItems.SILICON_BOULE);
                entries.accept(VoltcraftItems.SILICON_WAFER);
                entries.accept(VoltcraftItems.DOPED_WAFER_P);
                entries.accept(VoltcraftItems.DOPED_WAFER_N);
                entries.accept(VoltcraftItems.PHOTOVOLTAIC_CELL);

                // Power Electronics & Discrete Components
                entries.accept(VoltcraftItems.MOSFET_POWER_TRANSISTOR);
                entries.accept(VoltcraftItems.SCHOTTKY_DIODE);
                entries.accept(VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC);
                entries.accept(VoltcraftItems.COPPER_MAGNET_WIRE);
                entries.accept(VoltcraftItems.TRANSFORMER_CORE_LAMINATED);
                entries.accept(VoltcraftItems.BMS_LOGIC_BOARD);

                // Instruments
                entries.accept(VoltcraftItems.MULTIMETER);
                entries.accept(VoltcraftItems.CLAMP_METER);
                entries.accept(VoltcraftItems.OSCILLOSCOPE_TABLET);
                entries.accept(VoltcraftItems.THERMAL_IMAGING_CAMERA);
                entries.accept(VoltcraftItems.WIRE_STRIPPER_PLIERS);
                entries.accept(VoltcraftItems.ELECTRICIAN_GLOVES);

                // Portable Battery Cells (Item Form)
                entries.accept(VoltcraftItems.BATTERY_CELL_ALKALINE);
                entries.accept(VoltcraftItems.BATTERY_CELL_ALKALINE_AAA);
                entries.accept(VoltcraftItems.BATTERY_CELL_ZINC_CARBON);
                entries.accept(VoltcraftItems.BATTERY_CELL_NIMH);
                entries.accept(VoltcraftItems.BATTERY_CELL_NIMH_AAA);
                entries.accept(VoltcraftItems.BATTERY_CELL_NICD);
                entries.accept(VoltcraftItems.BATTERY_18650_LI_ION);
                entries.accept(VoltcraftItems.BATTERY_21700_HIGH_DRAIN);
                entries.accept(VoltcraftItems.BATTERY_COIN_CR2032);
                entries.accept(VoltcraftItems.BATTERY_CELL_LISOCL2);
            })
            .build()
    );

    public static final CreativeModeTab GRID_GROUP = Registry.register(
        BuiltInRegistries.CREATIVE_MODE_TAB,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "grid"),
        CreativeModeTab.builder()
            .icon(() -> new ItemStack(VoltcraftBlocks.KNIFE_SWITCH))
            .title(Component.translatable("itemGroup.voltcraft.grid"))
            .displayItems((displayContext, entries) -> {
                // Conductors & Transmission Lines
                entries.accept(VoltcraftBlocks.CABLE_COPPER_BARE);
                for (WireColor color : WireColor.values()) {
                    entries.accept(((WireItem) VoltcraftItems.CABLE_COPPER_INSULATED).of(color));
                }
                entries.accept(VoltcraftItems.CABLE_MAINS);
                entries.accept(VoltcraftItems.CABLE_LOW_VOLTAGE);
                entries.accept(VoltcraftItems.CABLE_COPPER_HEAVY);
                entries.accept(VoltcraftBlocks.CABLE_ALUMINUM_TRANSMISSION);
                entries.accept(VoltcraftItems.CABLE_SILVER_PRECISION);
                entries.accept(VoltcraftItems.CABLE_GOLD_BUS);
                entries.accept(VoltcraftBlocks.CABLE_STEEL_FENCE);
                entries.accept(VoltcraftBlocks.CABLE_NICHROME_HEATING);
                entries.accept(VoltcraftBlocks.CONDUIT_SUPERCONDUCTOR);

                // Switchgear & Safety Hardware
                entries.accept(VoltcraftBlocks.COPPER_BUSBAR);
                entries.accept(VoltcraftBlocks.JUNCTION_BOX);
                entries.accept(VoltcraftBlocks.WALL_GLAND);
                entries.accept(VoltcraftBlocks.JUNCTION_BOX_OUTDOOR);
                entries.accept(VoltcraftBlocks.LIGHT_SWITCH);
                entries.accept(VoltcraftBlocks.SWITCH_TWO_WAY);
                entries.accept(VoltcraftBlocks.SWITCH_CROSSOVER);
                entries.accept(VoltcraftBlocks.DIMMER);
                entries.accept(VoltcraftBlocks.TIMER_SWITCH);
                entries.accept(VoltcraftBlocks.SOCKET_SINGLE);
                entries.accept(VoltcraftBlocks.SOCKET_DOUBLE);
                entries.accept(VoltcraftBlocks.SOCKET_OUTDOOR);
                entries.accept(VoltcraftBlocks.SOCKET_METER);
                entries.accept(VoltcraftBlocks.SOCKET_CEE_16);
                entries.accept(VoltcraftBlocks.SOCKET_CEE_32);
                entries.accept(VoltcraftBlocks.SOCKET_USB);
                entries.accept(VoltcraftBlocks.SOCKET_USB_DC);
                entries.accept(VoltcraftBlocks.DC_TERMINAL);
                entries.accept(VoltcraftItems.ADAPTER_USB);
                entries.accept(VoltcraftItems.ADAPTER_USB_C);
                entries.accept(VoltcraftItems.ADAPTER_DC_12);
                entries.accept(VoltcraftItems.ADAPTER_DC_24);
                entries.accept(VoltcraftItems.CORD_USB);
                entries.accept(VoltcraftItems.CORD_USB_C);
                entries.accept(VoltcraftItems.CORD_DC_12);
                entries.accept(VoltcraftItems.CORD_DC_24);
                entries.accept(VoltcraftItems.CORD_SOLAR);
                entries.accept(VoltcraftItems.CORD_EURO);
                entries.accept(VoltcraftItems.CORD_SCHUKO);
                entries.accept(VoltcraftItems.CORD_CEE_16);
                entries.accept(VoltcraftItems.CORD_CEE_32);
                entries.accept(VoltcraftBlocks.EXTENSION_LEAD_5);
                entries.accept(VoltcraftBlocks.EXTENSION_LEAD_10);
                entries.accept(VoltcraftBlocks.ENERGY_METER);
                entries.accept(VoltcraftBlocks.DISTRIBUTION_PANEL);
                entries.accept(VoltcraftBlocks.MODULAR_PANEL_6);
                entries.accept(VoltcraftBlocks.MODULAR_PANEL_12);
                VoltcraftItems.PANEL_MODULES.forEach(entries::accept);
                entries.accept(VoltcraftBlocks.GROUND_ROD);
                entries.accept(VoltcraftBlocks.KNIFE_SWITCH);
                entries.accept(VoltcraftBlocks.CIRCUIT_BREAKER);
                entries.accept(VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
                entries.accept(VoltcraftBlocks.FUSE_BOX);
                VoltcraftItems.FUSE_CARTRIDGES.forEach(entries::accept);
                entries.accept(VoltcraftBlocks.CONTACTOR_RELAY);

                // Stationary Energy Storage Systems (BESS)
                entries.accept(VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
                entries.accept(VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID);
                entries.accept(VoltcraftBlocks.BATTERY_BLOCK_LTO);
                entries.accept(VoltcraftBlocks.BATTERY_RACK_MODULAR);
                entries.accept(VoltcraftBlocks.BATTERY_CHARGER_MAINS);
                entries.accept(VoltcraftBlocks.BATTERY_CHARGER);
                entries.accept(VoltcraftBlocks.BATTERY_BENCH);
                entries.accept(VoltcraftBlocks.CAPACITOR_BANK);
                entries.accept(VoltcraftBlocks.BATTERY_BLOCK_NIMH);
                entries.accept(VoltcraftBlocks.BATTERY_BLOCK_NICD);

                // Power Conversion: DC-DC Converters & Linear LDO
                entries.accept(VoltcraftBlocks.CONVERTER_DC_BUCK);
                entries.accept(VoltcraftBlocks.CONVERTER_DC_BOOST);
                entries.accept(VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST);
                entries.accept(VoltcraftBlocks.REGULATOR_LINEAR_LDO);

                // Power Conversion: AC Transformers
                entries.accept(VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN);
                entries.accept(VoltcraftBlocks.TRANSFORMER_AC_STEP_UP);

                // Power Conversion: AC-DC Rectifiers
                entries.accept(VoltcraftBlocks.RECTIFIER_BRIDGE);
                entries.accept(VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS);
                entries.accept(VoltcraftBlocks.RECTIFIER_THREE_PHASE);

                // Power Conversion: DC-AC Inverters
                entries.accept(VoltcraftBlocks.INVERTER_SQUARE_WAVE);
                entries.accept(VoltcraftBlocks.INVERTER_MODIFIED_SINE);
                entries.accept(VoltcraftBlocks.INVERTER_PURE_SINE);
                entries.accept(VoltcraftBlocks.INVERTER_GRID_TIE);
                entries.accept(VoltcraftBlocks.INVERTER_HYBRID_ESS);

                // Power Conversion: 230V AC to E Energy Bridge
                entries.accept(VoltcraftBlocks.CONVERTER_EU);
                entries.accept(VoltcraftBlocks.CONVERTER_FE);

                // Power Generation & Renewable Systems
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_POLYCRYSTALLINE);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_THIN_FILM);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_FOLDING_25);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_FOLDING_50);
                entries.accept(VoltcraftBlocks.SOLAR_PANEL_FOLDING_100);
                entries.accept(VoltcraftBlocks.POWER_BANK_37);
                entries.accept(VoltcraftBlocks.POWER_BANK_74);
                entries.accept(VoltcraftBlocks.POWER_STATION_256);
                entries.accept(VoltcraftBlocks.POWER_STATION_1024);
                entries.accept(VoltcraftBlocks.POWER_STATION_3600);
                entries.accept(VoltcraftBlocks.CHARGE_CONTROLLER_MPPT);
                entries.accept(VoltcraftBlocks.GENERATOR_HAND_CRANK);
                entries.accept(VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER);
                entries.accept(VoltcraftBlocks.GENERATOR_THREE_PHASE);

                // Testing & Creative Hardware
                entries.accept(VoltcraftBlocks.CREATIVE_GENERATOR);
                entries.accept(VoltcraftBlocks.CREATIVE_LOAD);
            })
            .build()
    );

    public static void initialize() {
        // Triggers classloading and static registration of tabs
    }
}
