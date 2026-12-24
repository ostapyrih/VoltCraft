package com.ostapyrih.voltcraft.api.electrical;

/**
 * Shape of a supply voltage. The solver works with RMS phasors; this carries what they leave out.
 *
 * @param distortion total harmonic distortion as a fraction (0.48 for a square wave)
 * @param crestFactor peak voltage divided by RMS voltage
 * @param ripple what a DC voltage swings by, peak to peak, as a fraction of it: 0.01 is the limit computer
 *               power supplies are built to; always 0 on AC. Since 1.1.
 */
public record Waveform(double distortion, double crestFactor, double ripple) {
    /** Without ripple. */
    public Waveform(double distortion, double crestFactor) {
        this(distortion, crestFactor, 0.0);
    }

    /** DC with a rest of AC on it. Since 1.1. */
    public static Waveform rippled(double ripple) {
        return new Waveform(0.0, 1.0, ripple);
    }

    public static final Waveform DC = new Waveform(0.0, 1.0);
    public static final Waveform SINE = new Waveform(0.0, Math.sqrt(2.0));
}
