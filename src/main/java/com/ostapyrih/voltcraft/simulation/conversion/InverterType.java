package com.ostapyrih.voltcraft.simulation.conversion;

import com.ostapyrih.voltcraft.api.electrical.Waveform;

/**
 * Specifications and physical operating parameters for DC-AC inverters.
 */
public enum InverterType {
    SQUARE_WAVE(
        "Square Wave Inverter",
        48.0, // High harmonic distortion THD %
        1.0, // Flat top: the peak is the RMS
        0.90,
        1500.0,
        230.0,
        false,
        false
    ),
    MODIFIED_SINE(
        "Modified Sine Wave Inverter",
        29.0, // Least a three-level wave can have, THD %
        1.16,
        0.92,
        3000.0,
        230.0,
        false,
        false
    ),
    PURE_SINE(
        "Pure Sine Wave SPWM Inverter",
        2.5, // High fidelity LC filtered THD %
        Math.sqrt(2.0),
        0.96,
        5000.0,
        230.0,
        false,
        false
    ),
    GRID_TIE(
        "Synchronous Grid-Tie Inverter",
        2.0,
        Math.sqrt(2.0),
        0.97,
        6000.0,
        230.0,
        true, // Synchronizes and injects to AC grid with anti-islanding
        false
    ),
    HYBRID_ESS(
        "Hybrid ESS Multi-Mode Inverter",
        2.0,
        Math.sqrt(2.0),
        0.96,
        8000.0,
        230.0,
        true,
        true // Automatic Transfer Switch (ATS) between grid and islanded battery backup
    );

    private final String displayName;
    private final double totalHarmonicDistortionPercent;
    private final double crestFactor;
    private final double efficiency;
    private final double maxPowerWatts;
    private final double nominalOutputVoltage;
    private final boolean isGridTie;
    private final boolean hasAutomaticTransferSwitch;

    InverterType(
        String displayName,
        double totalHarmonicDistortionPercent,
        double crestFactor,
        double efficiency,
        double maxPowerWatts,
        double nominalOutputVoltage,
        boolean isGridTie,
        boolean hasAutomaticTransferSwitch
    ) {
        this.displayName = displayName;
        this.totalHarmonicDistortionPercent = totalHarmonicDistortionPercent;
        this.crestFactor = crestFactor;
        this.efficiency = efficiency;
        this.maxPowerWatts = maxPowerWatts;
        this.nominalOutputVoltage = nominalOutputVoltage;
        this.isGridTie = isGridTie;
        this.hasAutomaticTransferSwitch = hasAutomaticTransferSwitch;
    }

    /** Sockets in the front, as many as the power is worth; none where only a live line makes it work. */
    public int getOutlets() {
        return switch (this) {
            case SQUARE_WAVE -> 1;
            case MODIFIED_SINE, PURE_SINE -> 2;
            case HYBRID_ESS -> 3;
            case GRID_TIE -> 0;
        };
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getTotalHarmonicDistortionPercent() {
        return totalHarmonicDistortionPercent;
    }

    public Waveform getWaveform() {
        return new Waveform(totalHarmonicDistortionPercent / 100.0, crestFactor);
    }

    public double getEfficiency() {
        return efficiency;
    }

    public double getMaxPowerWatts() {
        return maxPowerWatts;
    }

    public double getNominalOutputVoltage() {
        return nominalOutputVoltage;
    }

    public boolean isGridTie() {
        return isGridTie;
    }

    public boolean hasAutomaticTransferSwitch() {
        return hasAutomaticTransferSwitch;
    }
}
