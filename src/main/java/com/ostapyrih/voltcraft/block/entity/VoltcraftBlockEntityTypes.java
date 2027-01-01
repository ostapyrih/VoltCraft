package com.ostapyrih.voltcraft.block.entity;

import com.ostapyrih.voltcraft.block.wiring.TimerSwitchBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.MeterSocketBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.DimmerBlockEntity;
import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlockEntity;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.FeInverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBenchBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.MainsChargerBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.EnergyMeterBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.PanelBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.CapacitorBankBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.ThreePhaseRectifierBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryChargerBlockEntity;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.conversion.ConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.EuConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.RectifierBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ChargeControllerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.HandCrankGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.FuseBoxBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Registry for VoltCraft BlockEntity types.
 */
public class VoltcraftBlockEntityTypes {

    public static final BlockEntityType<BatteryBlockEntity> BATTERY_BLOCK_ENTITY = register(
        "battery_block_entity",
        BatteryBlockEntity::new,
        VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4,
        VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
        VoltcraftBlocks.BATTERY_BLOCK_LTO,
        VoltcraftBlocks.BATTERY_BLOCK_NIMH,
        VoltcraftBlocks.BATTERY_BLOCK_NICD
    );

    public static final BlockEntityType<WiringBlockEntity> WIRING = register("wiring", WiringBlockEntity::new, VoltcraftBlocks.WIRING);
    public static final BlockEntityType<FixtureBlockEntity> FIXTURE = register("fixture", FixtureBlockEntity::new,
        VoltcraftBlocks.JUNCTION_BOX, VoltcraftBlocks.JUNCTION_BOX_OUTDOOR, VoltcraftBlocks.SWITCH_TWO_WAY, VoltcraftBlocks.SWITCH_CROSSOVER, VoltcraftBlocks.LIGHT_SWITCH, VoltcraftBlocks.WALL_GLAND, VoltcraftBlocks.DC_TERMINAL);
    public static final BlockEntityType<OutletBlockEntity> OUTLET = register("outlet", OutletBlockEntity::new,
        VoltcraftBlocks.SOCKET_SINGLE, VoltcraftBlocks.SOCKET_OUTDOOR, VoltcraftBlocks.SOCKET_DOUBLE, VoltcraftBlocks.SOCKET_USB, VoltcraftBlocks.SOCKET_USB_DC, VoltcraftBlocks.SOCKET_CEE_16, VoltcraftBlocks.SOCKET_CEE_32, VoltcraftBlocks.EXTENSION_LEAD_5, VoltcraftBlocks.EXTENSION_LEAD_10);
    public static final BlockEntityType<EnergyMeterBlockEntity> ENERGY_METER = register("energy_meter", EnergyMeterBlockEntity::new, VoltcraftBlocks.ENERGY_METER);
    public static final BlockEntityType<MeterSocketBlockEntity> METER_SOCKET = register("meter_socket", MeterSocketBlockEntity::new, VoltcraftBlocks.SOCKET_METER);
    public static final BlockEntityType<DimmerBlockEntity> DIMMER = register("dimmer", DimmerBlockEntity::new, VoltcraftBlocks.DIMMER);
    public static final BlockEntityType<TimerSwitchBlockEntity> TIMER_SWITCH = register("timer_switch", TimerSwitchBlockEntity::new, VoltcraftBlocks.TIMER_SWITCH);
    public static final BlockEntityType<ModularPanelBlockEntity> MODULAR_PANEL = register("modular_panel", ModularPanelBlockEntity::new,
        VoltcraftBlocks.MODULAR_PANEL_6, VoltcraftBlocks.MODULAR_PANEL_12);
    public static final BlockEntityType<PanelBlockEntity> PANEL = register("panel", PanelBlockEntity::new, VoltcraftBlocks.DISTRIBUTION_PANEL);

    public static final BlockEntityType<BatteryRackBlockEntity> BATTERY_RACK_BLOCK_ENTITY = register(
        "battery_rack_block_entity",
        BatteryRackBlockEntity::new,
        VoltcraftBlocks.BATTERY_RACK_MODULAR
    );

    public static final BlockEntityType<MainsChargerBlockEntity> MAINS_CHARGER_BLOCK_ENTITY = register(
        "mains_charger_block_entity",
        MainsChargerBlockEntity::new,
        VoltcraftBlocks.BATTERY_CHARGER_MAINS
    );

    public static final BlockEntityType<BatteryBenchBlockEntity> BATTERY_BENCH_BLOCK_ENTITY = register(
        "battery_bench_block_entity",
        BatteryBenchBlockEntity::new,
        VoltcraftBlocks.BATTERY_BENCH
    );

    public static final BlockEntityType<BatteryChargerBlockEntity> BATTERY_CHARGER_BLOCK_ENTITY = register(
        "battery_charger_block_entity",
        BatteryChargerBlockEntity::new,
        VoltcraftBlocks.BATTERY_CHARGER
    );

    public static final BlockEntityType<ConverterBlockEntity> CONVERTER_BLOCK_ENTITY = register(
        "converter_block_entity",
        ConverterBlockEntity::new,
        VoltcraftBlocks.CONVERTER_DC_BUCK,
        VoltcraftBlocks.CONVERTER_DC_BOOST,
        VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST,
        VoltcraftBlocks.REGULATOR_LINEAR_LDO
    );

    public static final BlockEntityType<TransformerBlockEntity> TRANSFORMER_BLOCK_ENTITY = register(
        "transformer_block_entity",
        TransformerBlockEntity::new,
        VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN,
        VoltcraftBlocks.TRANSFORMER_AC_STEP_UP
    );

    public static final BlockEntityType<RectifierBlockEntity> RECTIFIER_BLOCK_ENTITY = register(
        "rectifier_block_entity",
        RectifierBlockEntity::new,
        VoltcraftBlocks.RECTIFIER_BRIDGE,
        VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS
    );

    public static final BlockEntityType<InverterBlockEntity> INVERTER_BLOCK_ENTITY = register(
        "inverter_block_entity",
        InverterBlockEntity::new,
        VoltcraftBlocks.INVERTER_SQUARE_WAVE,
        VoltcraftBlocks.INVERTER_MODIFIED_SINE,
        VoltcraftBlocks.INVERTER_PURE_SINE,
        VoltcraftBlocks.INVERTER_GRID_TIE,
        VoltcraftBlocks.INVERTER_HYBRID_ESS
    );

    public static final BlockEntityType<FeInverterBlockEntity> FE_INVERTER = register("converter_fe", FeInverterBlockEntity::new, VoltcraftBlocks.CONVERTER_FE);
    public static final BlockEntityType<EuConverterBlockEntity> EU_CONVERTER_BLOCK_ENTITY = register(
        "eu_converter_block_entity",
        EuConverterBlockEntity::new,
        VoltcraftBlocks.CONVERTER_EU
    );

    public static final BlockEntityType<SolarPanelBlockEntity> SOLAR_PANEL_BLOCK_ENTITY = register(
        "solar_panel_block_entity",
        SolarPanelBlockEntity::new,
        VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE,
        VoltcraftBlocks.SOLAR_PANEL_POLYCRYSTALLINE,
        VoltcraftBlocks.SOLAR_PANEL_THIN_FILM,
        VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR
    );

    public static final BlockEntityType<FoldingPanelBlockEntity> FOLDING_PANEL = register("folding_panel", FoldingPanelBlockEntity::new,
        VoltcraftBlocks.SOLAR_PANEL_FOLDING_25, VoltcraftBlocks.SOLAR_PANEL_FOLDING_50, VoltcraftBlocks.SOLAR_PANEL_FOLDING_100);
    public static final BlockEntityType<PortablePowerBlockEntity> PORTABLE_POWER = register("portable_power", PortablePowerBlockEntity::new,
        VoltcraftBlocks.POWER_BANK_37, VoltcraftBlocks.POWER_BANK_74,
        VoltcraftBlocks.POWER_STATION_256, VoltcraftBlocks.POWER_STATION_1024, VoltcraftBlocks.POWER_STATION_3600);

    public static final BlockEntityType<ChargeControllerBlockEntity> CHARGE_CONTROLLER_BLOCK_ENTITY = register(
        "charge_controller_block_entity",
        ChargeControllerBlockEntity::new,
        VoltcraftBlocks.CHARGE_CONTROLLER_MPPT
    );

    public static final BlockEntityType<HandCrankGeneratorBlockEntity> HAND_CRANK_GENERATOR_BLOCK_ENTITY = register(
        "hand_crank_generator_block_entity",
        HandCrankGeneratorBlockEntity::new,
        VoltcraftBlocks.GENERATOR_HAND_CRANK
    );

    public static final BlockEntityType<PortableGeneratorBlockEntity> PORTABLE_GENERATOR_BLOCK_ENTITY = register(
        "portable_generator_block_entity",
        PortableGeneratorBlockEntity::new,
        VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER
    );

    public static final BlockEntityType<ThreePhaseGeneratorBlockEntity> THREE_PHASE_GENERATOR_BLOCK_ENTITY = register(
        "three_phase_generator_block_entity",
        ThreePhaseGeneratorBlockEntity::new,
        VoltcraftBlocks.GENERATOR_THREE_PHASE
    );

    public static final BlockEntityType<ThreePhaseRectifierBlockEntity> THREE_PHASE_RECTIFIER_BLOCK_ENTITY = register(
        "three_phase_rectifier_block_entity",
        ThreePhaseRectifierBlockEntity::new,
        VoltcraftBlocks.RECTIFIER_THREE_PHASE
    );

    public static final BlockEntityType<CapacitorBankBlockEntity> CAPACITOR_BANK_BLOCK_ENTITY = register(
        "capacitor_bank_block_entity",
        CapacitorBankBlockEntity::new,
        VoltcraftBlocks.CAPACITOR_BANK
    );

    public static final BlockEntityType<CreativeGeneratorBlockEntity> CREATIVE_GENERATOR_BLOCK_ENTITY = register(
        "creative_generator_block_entity",
        CreativeGeneratorBlockEntity::new,
        VoltcraftBlocks.CREATIVE_GENERATOR
    );

    public static final BlockEntityType<CreativeLoadBlockEntity> CREATIVE_LOAD_BLOCK_ENTITY = register(
        "creative_load_block_entity",
        CreativeLoadBlockEntity::new,
        VoltcraftBlocks.CREATIVE_LOAD
    );

    // --- Protective switchgear (kernel-attached; measures current and trips) ---

    public static final BlockEntityType<CircuitBreakerBlockEntity> CIRCUIT_BREAKER_BLOCK_ENTITY = register(
        "circuit_breaker_block_entity",
        CircuitBreakerBlockEntity::new,
        VoltcraftBlocks.CIRCUIT_BREAKER,
        VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER
    );

    public static final BlockEntityType<FuseBoxBlockEntity> FUSE_BOX_BLOCK_ENTITY = register(
        "fuse_box_block_entity",
        FuseBoxBlockEntity::new,
        VoltcraftBlocks.FUSE_BOX
    );

    private static <T extends BlockEntity> BlockEntityType<T> register(
        String name,
        BlockEntityType.BlockEntitySupplier<? extends T> factory,
        Block... blocks
    ) {
        return Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name),
            BlockEntityType.Builder.<T>of(factory, blocks).build(null)
        );
    }

    public static void initialize() {
        // Loads static fields
    }
}
