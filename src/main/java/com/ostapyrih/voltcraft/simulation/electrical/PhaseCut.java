package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.api.electrical.Waveform;

/** A dimmer that keeps the lamp off for the first part of every half wave. */
public final class PhaseCut {
    private static final int BISECTIONS = 40;

    private PhaseCut() {
    }

    /** Power of a plain resistor behind a cut at {@code angle} (0 to pi), as a share of the full one. */
    static double share(double angle) {
        return 1.0 - angle / Math.PI + Math.sin(2.0 * angle) / (2.0 * Math.PI);
    }

    /** Angle that leaves this share of the power. */
    static double angle(double share) {
        double low = 0.0;
        double high = Math.PI;
        for (int i = 0; i < BISECTIONS; i++) {
            double middle = (low + high) / 2.0;
            if (share(middle) > share) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return (low + high) / 2.0;
    }

    /** RMS voltage behind the cut, as a share of that before it. */
    public static double volts(double share) {
        return Math.sqrt(share);
    }

    /** Shape of a sine wave after the cut, on top of what was wrong with it before. */
    public static Waveform shape(double share, Waveform before) {
        double angle = angle(share);
        double cosine = (Math.cos(2.0 * angle) - 1.0) / (2.0 * Math.PI);
        double fundamental = cosine * cosine + share * share;
        double distortion = Math.sqrt(Math.max(0.0, share / fundamental - 1.0));
        double peak = angle <= Math.PI / 2.0 ? 1.0 : Math.sin(angle);
        return new Waveform(Math.hypot(distortion, before.distortion()), before.crestFactor() * peak / Math.sqrt(share));
    }
}
