package com.ostapyrih.voltcraft.api.electrical;

/**
 * Shape of a supply voltage. The solver works with RMS phasors; this carries what they leave out.
 *
 * @param distortion total harmonic distortion as a fraction (0.48 for a square wave)
 * @param crestFactor peak voltage divided by RMS voltage
 */
public record Waveform(double distortion, double crestFactor) {
    public static final Waveform DC = new Waveform(0.0, 1.0);
    public static final Waveform SINE = new Waveform(0.0, Math.sqrt(2.0));
}
