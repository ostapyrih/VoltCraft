package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.api.electrical.Waveform;

/** Draws the curve a {@link Waveform} stands for. */
public final class WaveShape {
    /** Above this an inverter switches in steps, below it is a sine with a little distortion. */
    private static final double STEPPED_DISTORTION = 0.15;

    private WaveShape() {
    }

    /** AC voltage at {@code turn} periods after the rising zero crossing, for 1 V RMS. */
    public static double ac(Waveform waveform, double turn) {
        double t = turn - Math.floor(turn);
        if (waveform.distortion() < STEPPED_DISTORTION) {
            double fundamental = 1.0 / Math.sqrt(1.0 + waveform.distortion() * waveform.distortion());
            return Math.sqrt(2.0) * fundamental * (Math.sin(2.0 * Math.PI * t)
                + waveform.distortion() * Math.sin(10.0 * Math.PI * t));
        }
        // Two pulses with a pause between them, as wide as the RMS value asks for; none in a square wave.
        double width = Math.min(1.0, 1.0 / (waveform.crestFactor() * waveform.crestFactor()));
        double half = 2.0 * t - Math.floor(2.0 * t);
        return Math.abs(half - 0.5) > width / 2.0 ? 0.0 : t < 0.5 ? waveform.crestFactor() : -waveform.crestFactor();
    }

    /** Ripple on DC around its mean, 1 V peak to peak: a capacitor charged fast and drained slowly. */
    public static double ripple(double turn) {
        double t = turn - Math.floor(turn);
        return t < 0.2 ? t / 0.2 - 0.5 : 0.5 - (t - 0.2) / 0.8;
    }
}
