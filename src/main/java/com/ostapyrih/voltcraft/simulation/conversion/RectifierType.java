package com.ostapyrih.voltcraft.simulation.conversion;

/**
 * Specifications and physical operating parameters for AC-DC rectifiers.
 */
public enum RectifierType {
    BRIDGE(
        "Full-Wave Bridge Rectifier",
        1.40, // Forward diode drop (2 x 0.7V silicon diodes in series)
        0.99,
        32.0
    ),
    ACTIVE_SYNCHRONOUS(
        "Active Synchronous Rectifier",
        0.05, // Ultra-low MOSFET Rds(on) drop
        0.99,
        64.0
    );

    private final String displayName;
    private final double forwardVoltageDrop;
    private final double efficiency;
    private final double maxCurrentAmps;

    RectifierType(
        String displayName,
        double forwardVoltageDrop,
        double efficiency,
        double maxCurrentAmps
    ) {
        this.displayName = displayName;
        this.forwardVoltageDrop = forwardVoltageDrop;
        this.efficiency = efficiency;
        this.maxCurrentAmps = maxCurrentAmps;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getForwardVoltageDrop() {
        return forwardVoltageDrop;
    }

    /** Losses besides the diode drop. */
    public double getEfficiency() {
        return efficiency;
    }

    /** Efficiency at a given output: the diode drop costs more of a low voltage than of a high one. */
    public double calculateEfficiency(double dcVoltage) {
        return dcVoltage > 0.0 ? efficiency * dcVoltage / (dcVoltage + forwardVoltageDrop) : 0.0;
    }

    public double getMaxCurrentAmps() {
        return maxCurrentAmps;
    }

    /**
     * Voltage of the smoothed DC bus: the capacitor charges to the peak of the input, less the
     * diode drops. The crest factor is peak over RMS: sqrt(2) for a sine, 1 for a square wave or DC.
     */
    public double calculateDcVoltage(double rmsVoltage, double crestFactor) {
        if (rmsVoltage <= 0.0) return 0.0;
        double peak = rmsVoltage * crestFactor;
        return Math.max(0.0, peak - forwardVoltageDrop);
    }
}
