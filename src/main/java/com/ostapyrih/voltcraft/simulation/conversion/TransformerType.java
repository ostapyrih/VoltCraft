package com.ostapyrih.voltcraft.simulation.conversion;

/**
 * Specifications and physical operating parameters for laminated-core AC transformers.
 */
public enum TransformerType {
    STEP_DOWN(
        "AC Step-Down Transformer",
        24.0 / 230.0, // Turns ratio a = Ns / Np
        0.96,
        5000.0,
        230.0,
        24.0
    ),
    STEP_UP(
        "AC Step-Up Transformer",
        230.0 / 24.0, // Turns ratio a = Ns / Np
        0.96,
        5000.0,
        24.0,
        230.0
    );

    /**
     * Extra loss per squared distortion. Harmonics heat windings and core through eddy currents;
     * an estimate that gives a square wave about 1.5 times the losses of a sine.
     */
    private static final double DISTORTION_LOSS = 2.0;

    private final String displayName;
    private final double turnsRatio;
    private final double efficiency;
    private final double maxPowerVA;
    private final double nominalPrimaryVoltage;
    private final double nominalSecondaryVoltage;

    TransformerType(
        String displayName,
        double turnsRatio,
        double efficiency,
        double maxPowerVA,
        double nominalPrimaryVoltage,
        double nominalSecondaryVoltage
    ) {
        this.displayName = displayName;
        this.turnsRatio = turnsRatio;
        this.efficiency = efficiency;
        this.maxPowerVA = maxPowerVA;
        this.nominalPrimaryVoltage = nominalPrimaryVoltage;
        this.nominalSecondaryVoltage = nominalSecondaryVoltage;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getTurnsRatio() {
        return turnsRatio;
    }

    public double getEfficiency() {
        return efficiency;
    }

    /** Efficiency on a supply with the given distortion (fraction). */
    public double calculateEfficiency(double distortion) {
        double cleanLoss = 1.0 / efficiency - 1.0;
        return 1.0 / (1.0 + cleanLoss * (1.0 + DISTORTION_LOSS * distortion * distortion));
    }

    public double getMaxPowerVA() {
        return maxPowerVA;
    }

    public double getNominalPrimaryVoltage() {
        return nominalPrimaryVoltage;
    }

    public double getNominalSecondaryVoltage() {
        return nominalSecondaryVoltage;
    }

    public double calculateSecondaryVoltage(double primaryVoltage) {
        return primaryVoltage * turnsRatio;
    }
}
