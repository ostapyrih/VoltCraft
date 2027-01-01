package com.ostapyrih.voltcraft.block.cable;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.simulation.solver.ThermalEquilibrium;

/**
 * Conductor material physical specifications.
 * Defines resistivity, thermal capacity, cooling rates, melting limits, and safety insulation.
 */
public enum ConductorType {
    BARE_COPPER(
        "cable_copper_bare",
        0.0068, 0.00393, 8.5, 0.18, 1085.0, 1085.0, 32.0, false, true
    ),
    INSULATED_COPPER(
        "cable_copper_insulated",
        0.0068, 0.00393, 9.5, 0.14, 120.0, 1085.0, 32.0, true, false
    ),
    HEAVY_COPPER(
        "cable_copper_heavy",
        0.0011, 0.00393, 55.0, 0.55, 250.0, 1085.0, 120.0, true, false
    ),
    ALUMINUM_TRANSMISSION(
        "cable_aluminum_transmission",
        0.0026, 0.00429, 25.0, 0.35, 660.0, 660.0, 64.0, false, true
    ),
    SILVER_PRECISION(
        "cable_silver_precision",
        0.0063, 0.00380, 7.0, 0.16, 150.0, 961.0, 34.0, true, false
    ),
    GOLD_BUS(
        "cable_gold_bus",
        0.0097, 0.00340, 6.0, 0.15, 180.0, 1064.0, 27.0, true, false
    ),
    STEEL_FENCE(
        "cable_steel_fence",
        0.0388, 0.00500, 11.0, 0.20, 1538.0, 1538.0, 16.0, false, true
    ),
    NICHROME_HEATING(
        "cable_nichrome_heating",
        0.7333, 0.00040, 5.7, 0.10, 1400.0, 1400.0, 8.0, false, true
    ),
    /** Three cores of 2.5 mm2 in one sheath, which keeps some of the heat in; the figures are those of one core. */
    MAINS_CABLE(
        "cable_mains",
        0.0068, 0.00393, 9.5, 0.125, 90.0, 1085.0, 25.0, true, false
    ),
    /** Flat cable of two cores of 0.5 mm2 for 5 to 24 V. Rated for 3 A, gives in above about 4.4 A. */
    LOW_VOLTAGE_CABLE(
        "cable_low_voltage",
        0.0340, 0.00393, 1.7, 0.0120, 90.0, 1085.0, 4.4, true, false
    ),
    /** Flexible cord of a device or an extension lead, 3 x 1.5 mm2; gives in above about 20 A. */
    CORD(
        "cord",
        0.0115, 0.00393, 5.2, 0.084, 90.0, 1085.0, 16.0, true, false
    ),
    /** Thin cord of a flat plug or a low-voltage adapter, 2 x 0.75 mm2. The flat plug is rated for 2.5 A, the cord gives in above about 6.5 A. */
    CORD_FLAT(
        "cord_flat",
        0.0230, 0.00393, 2.6, 0.0177, 90.0, 1085.0, 6.0, true, false
    ),
    /** Five cores of 2.5 mm2; gives in above about 21 A. */
    CORD_CEE_16(
        "cord_cee_16",
        0.0069, 0.00393, 8.7, 0.0554, 90.0, 1085.0, 16.0, true, false
    ),
    /** Five cores of 6 mm2; gives in above about 40 A. */
    CORD_CEE_32(
        "cord_cee_32",
        0.0029, 0.00393, 21.0, 0.0845, 90.0, 1085.0, 32.0, true, false
    ),
    /** USB cable and the round DC cord, 2 x 0.5 mm2 for the power; gives in above about 4.4 A. */
    CORD_USB(
        "cord_usb",
        0.0340, 0.00393, 1.7, 0.0120, 90.0, 1085.0, 4.4, true, false
    ),
    SUPERCONDUCTOR_CONDUIT(
        "conduit_superconductor",
        1e-8, 0.0, 100.0, 1.0, 200.0, 1000.0, 100000.0, true, false
    );

    /** The cord a plug comes with. */
    public static ConductorType cordOf(PlugType plug) {
        return switch (plug) {
            case EURO, USB_C -> CORD_FLAT;
            case SCHUKO, SOLAR -> CORD;
            case CEE_16 -> CORD_CEE_16;
            case CEE_32 -> CORD_CEE_32;
            case USB, DC -> CORD_USB;
        };
    }

    private final String id;
    private final double baseResistance;
    private final double tempCoefficient;
    private final double heatCapacity;
    private final double coolingRate;
    private final double maxInsulationTemp;
    private final double meltingTemp;
    private final double maxAmpacity;
    private final boolean insulated;
    private final boolean shockHazard;

    ConductorType(
        String id,
        double baseResistance,
        double tempCoefficient,
        double heatCapacity,
        double coolingRate,
        double maxInsulationTemp,
        double meltingTemp,
        double maxAmpacity,
        boolean insulated,
        boolean shockHazard
    ) {
        this.id = id;
        this.baseResistance = baseResistance;
        this.tempCoefficient = tempCoefficient;
        this.heatCapacity = heatCapacity;
        this.coolingRate = coolingRate;
        this.maxInsulationTemp = maxInsulationTemp;
        this.meltingTemp = meltingTemp;
        this.maxAmpacity = maxAmpacity;
        this.insulated = insulated;
        this.shockHazard = shockHazard;
    }

    public String getId() {
        return id;
    }

    public double getBaseResistance() {
        return baseResistance;
    }

    public double getTempCoefficient() {
        return tempCoefficient;
    }

    public double getHeatCapacity() {
        return heatCapacity;
    }

    public double getCoolingRate() {
        return coolingRate;
    }

    public double getMaxInsulationTemp() {
        return maxInsulationTemp;
    }

    public double getMeltingTemp() {
        return meltingTemp;
    }

    public double getMaxAmpacity() {
        return maxAmpacity;
    }

    public boolean isInsulated() {
        return insulated;
    }

    public boolean hasShockHazard() {
        return shockHazard;
    }

    public ThermalEquilibrium.ThermalSpec toThermalSpec() {
        return new ThermalEquilibrium.ThermalSpec(
            baseResistance,
            tempCoefficient,
            heatCapacity,
            coolingRate,
            maxInsulationTemp,
            meltingTemp
        );
    }
}
