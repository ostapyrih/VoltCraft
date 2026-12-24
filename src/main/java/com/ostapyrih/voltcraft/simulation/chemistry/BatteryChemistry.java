package com.ostapyrih.voltcraft.simulation.chemistry;

/**
 * Enumeration of electrochemical cell chemistries and their physical operating parameters.
 */
public enum BatteryChemistry {
    LI_ION_18650("Li-Ion 18650", 3.7, 2.8, 4.2, 3000.0, 5.0, 0.025, true, 150.0, 1000, 0.99, 30.0,
        2.80, 3.40, 3.55, 3.62, 3.67, 3.73, 3.82, 3.92, 4.01, 4.10, 4.20),
    LI_ION_21700("Li-Ion 21700 NMC", 3.7, 2.7, 4.2, 5000.0, 10.0, 0.015, true, 150.0, 1200, 0.99, 30.0,
        2.70, 3.40, 3.55, 3.62, 3.67, 3.73, 3.82, 3.92, 4.01, 4.10, 4.20),
    LIFEPO4("LiFePO4", 3.2, 2.5, 3.65, 100000.0, 3.0, 0.0006, true, 270.0, 4000, 0.99, 30.0,
        2.50, 3.12, 3.24, 3.26, 3.27, 3.28, 3.29, 3.31, 3.32, 3.34, 3.40),
    LEAD_ACID("Lead-Acid (SLA)", 2.0, 1.75, 2.40, 120000.0, 1.5, 0.0015, true, 100.0, 500, 0.85, 8.0,
        1.96, 1.977, 1.994, 2.011, 2.028, 2.045, 2.062, 2.079, 2.096, 2.113, 2.13),
    ALKALINE("Alkaline (Zn-MnO2)", 1.5, 0.8, 1.6, 2000.0, 1.0, 0.150, false, 100.0, 1, 1.00, 30.0,
        0.80, 1.05, 1.13, 1.18, 1.22, 1.26, 1.30, 1.35, 1.41, 1.48, 1.60),
    ALKALINE_AAA("Alkaline AAA (Zn-MnO2)", 1.5, 0.8, 1.6, 1100.0, 1.0, 0.250, false, 100.0, 1, 1.00, 30.0,
        0.80, 1.05, 1.13, 1.18, 1.22, 1.26, 1.30, 1.35, 1.41, 1.48, 1.60),
    ZINC_CARBON("Zinc-Carbon", 1.5, 0.9, 1.55, 800.0, 0.5, 0.350, false, 100.0, 1, 1.00, 30.0,
        0.90, 1.06, 1.13, 1.19, 1.24, 1.29, 1.34, 1.39, 1.44, 1.49, 1.55),
    COIN_CR2032("CR2032 (Li-MnO2)", 3.0, 2.0, 3.3, 220.0, 0.2, 10.0, false, 130.0, 1, 1.00, 30.0,
        2.00, 2.60, 2.78, 2.87, 2.92, 2.96, 2.99, 3.01, 3.04, 3.10, 3.30),
    LITHIUM_THIONYL("Li-SOCl2", 3.6, 3.0, 3.7, 1500.0, 0.5, 5.0, false, 180.0, 1, 1.00, 30.0,
        3.00, 3.45, 3.55, 3.58, 3.60, 3.61, 3.62, 3.63, 3.64, 3.65, 3.70),
    NICD("NiCd", 1.2, 0.9, 1.45, 1200.0, 5.0, 0.020, true, 110.0, 1000, 0.90, 30.0,
        0.90, 1.17, 1.21, 1.23, 1.24, 1.25, 1.26, 1.27, 1.29, 1.31, 1.35),
    NIMH("NiMH", 1.2, 1.0, 1.42, 2500.0, 3.0, 0.030, true, 110.0, 800, 0.90, 30.0,
        1.00, 1.20, 1.23, 1.25, 1.26, 1.27, 1.28, 1.29, 1.31, 1.33, 1.38),
    NIMH_AAA("NiMH AAA", 1.2, 1.0, 1.42, 900.0, 3.0, 0.060, true, 110.0, 800, 0.90, 30.0,
        1.00, 1.20, 1.23, 1.25, 1.26, 1.27, 1.28, 1.29, 1.31, 1.33, 1.38),
    LTO("Lithium-Titanate (LTO)", 2.4, 1.5, 2.8, 60000.0, 10.0, 0.0008, true, 200.0, 15000, 0.99, 30.0,
        1.50, 2.05, 2.15, 2.20, 2.24, 2.28, 2.33, 2.38, 2.44, 2.52, 2.65);

    private final String displayName;
    private final double nominalVoltage;
    private final double cutoffVoltage;
    private final double fullChargeVoltage;
    private final double capacityMilliAmpHours;
    private final double maxDischargeCRate;
    private final double internalResistanceOhms;
    private final boolean rechargeable;
    private final double thermalRunawayTempCelsius;
    private final int cycleLife;
    private final double chargeEfficiency;
    private final double chargeKnee;
    private final double[] restVoltage;

    BatteryChemistry(
        String displayName,
        double nominalVoltage,
        double cutoffVoltage,
        double fullChargeVoltage,
        double capacityMilliAmpHours,
        double maxDischargeCRate,
        double internalResistanceOhms,
        boolean rechargeable,
        double thermalRunawayTempCelsius,
        int cycleLife,
        double chargeEfficiency,
        double chargeKnee,
        double... restVoltage
    ) {
        this.displayName = displayName;
        this.nominalVoltage = nominalVoltage;
        this.cutoffVoltage = cutoffVoltage;
        this.fullChargeVoltage = fullChargeVoltage;
        this.capacityMilliAmpHours = capacityMilliAmpHours;
        this.maxDischargeCRate = maxDischargeCRate;
        this.internalResistanceOhms = internalResistanceOhms;
        this.rechargeable = rechargeable;
        this.thermalRunawayTempCelsius = thermalRunawayTempCelsius;
        this.cycleLife = cycleLife;
        this.chargeEfficiency = chargeEfficiency;
        this.chargeKnee = chargeKnee;
        this.restVoltage = restVoltage;
    }

    /** Lithium packs have electronics that cut a short circuit; the others give all they have. */
    public boolean cutsShortCircuit() {
        return this == LI_ION_18650 || this == LI_ION_21700 || this == LIFEPO4 || this == LTO;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getCutoffVoltage() {
        return cutoffVoltage;
    }

    public double getFullChargeVoltage() {
        return fullChargeVoltage;
    }

    public double getCapacityMilliAmpHours() {
        return capacityMilliAmpHours;
    }

    public double getCapacityAmpHours() {
        return capacityMilliAmpHours / 1000.0;
    }

    public double getMaxDischargeCRate() {
        return maxDischargeCRate;
    }

    public double getMaxDischargeCurrentAmps() {
        return getCapacityAmpHours() * maxDischargeCRate;
    }

    public double getInternalResistanceOhms() {
        return internalResistanceOhms;
    }

    public boolean isRechargeable() {
        return rechargeable;
    }

    public double getThermalRunawayTempCelsius() {
        return thermalRunawayTempCelsius;
    }

    public int getCycleLife() {
        return cycleLife;
    }

    /** Share of the charging current that ends up stored; the rest goes into side reactions. */
    public double getChargeEfficiency() {
        return chargeEfficiency;
    }

    /**
     * Charge a factory-new cell comes with: lithium and nickel cells are shipped and stored at
     * about 30%, lead-acid must be kept full, and a primary cell is sold full.
     */
    public double getFactoryCharge() {
        return rechargeable && this != LEAD_ACID ? 0.3 : 1.0;
    }

    /**
     * Share of the charge lost in 30 days on the shelf at room temperature. Datasheet and handbook figures:
     * ordinary NiMH is the worst, primary lithium the best.
     */
    public double getMonthlySelfDischarge() {
        return switch (this) {
            case NIMH, NIMH_AAA -> 0.30;
            case NICD -> 0.17;
            case LEAD_ACID -> 0.04;
            case LI_ION_18650, LI_ION_21700, LIFEPO4, LTO -> 0.02;
            case ZINC_CARBON -> 0.008;
            case ALKALINE, ALKALINE_AAA -> 0.0025;
            case COIN_CR2032, LITHIUM_THIONYL -> 0.0008;
        };
    }

    /** What is left of a charge after {@code days} on the shelf, as a factor. */
    public double keptAfterDays(double days) {
        return Math.pow(1.0 - getMonthlySelfDischarge(), Math.max(0.0, days) / 30.0);
    }

    /** Below this a charger must not touch the cell: lithium plates out as metal, NiMH builds up gas. */
    public double getMinChargeTempCelsius() {
        return switch (this) {
            case LTO -> -30.0;
            case NICD -> -20.0;
            case LEAD_ACID -> -15.0;
            default -> 0.0;
        };
    }

    /** Below this the electrolyte is too stiff or frozen and the cell gives nothing useful. */
    public double getMinDischargeTempCelsius() {
        return switch (this) {
            case LITHIUM_THIONYL -> -55.0;
            case LTO, COIN_CR2032 -> -30.0;
            case ZINC_CARBON -> -10.0;
            case ALKALINE, ALKALINE_AAA -> -18.0;
            default -> -20.0;
        };
    }

    public boolean isFrozenAt(double celsius) {
        return celsius < getMinDischargeTempCelsius();
    }

    /** Resting voltage of a full cell; its charger has to go higher, see {@link #getFullChargeVoltage()}. */
    public double getFullRestVoltage() {
        return restVoltage[restVoltage.length - 1];
    }

    /** Resting voltage at {@code soc}, interpolated between points at every 10% of charge. */
    public double restVoltageAt(double soc) {
        double x = Math.max(0.0, Math.min(1.0, soc)) * (restVoltage.length - 1);
        int i = Math.min((int) x, restVoltage.length - 2);
        return restVoltage[i] + (restVoltage[i + 1] - restVoltage[i]) * (x - i);
    }

    /**
     * Voltage a charger must overcome at {@code soc}. It climbs from the resting voltage to
     * {@link #getFullChargeVoltage()} as the cell fills: early and gently in lead-acid, which
     * gasses, and only at the very end in the others.
     */
    public double chargeVoltageAt(double soc) {
        double s = Math.max(0.0, Math.min(1.0, soc));
        return restVoltageAt(s) + (fullChargeVoltage - getFullRestVoltage()) * Math.pow(s, chargeKnee);
    }
}
