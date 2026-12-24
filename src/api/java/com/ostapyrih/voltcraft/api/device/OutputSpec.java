package com.ostapyrih.voltcraft.api.device;

import java.util.List;
import com.ostapyrih.voltcraft.api.electrical.Waveform;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * How a device gives power. The suppliers are asked every tick.
 *
 * <p>The grid takes whatever the wiring asks for, up to {@code maxAmps}. It is up to the device to pay
 * for it: burn fuel or draw from its own input by {@link ElectricalPort#reading()}.</p>
 *
 * @param volts voltage without load; 0 means switched off
 * @param maxAmps beyond this the voltage sags instead
 * @param ohms internal resistance
 * @param frequencyHz 0 for DC
 * @param moreLines sides of L2 and L3 of a three-phase output; empty otherwise. Since 1.1.
 */
public record OutputSpec(DoubleSupplier volts, DoubleSupplier maxAmps, double ohms, double frequencyHz,
                         Waveform waveform, RelativeSide plus, RelativeSide minus,
                         List<RelativeSide> moreLines) {
    public OutputSpec {
        Objects.requireNonNull(volts, "volts");
        Objects.requireNonNull(maxAmps, "maxAmps");
        Objects.requireNonNull(waveform, "waveform");
        moreLines = List.copyOf(moreLines);
        checkSides(plus, minus, moreLines);
        if (!(ohms > 0.0) || !Double.isFinite(ohms) || !(frequencyHz >= 0.0) || !Double.isFinite(frequencyHz)) {
            throw new IllegalArgumentException("Need ohms > 0 and frequency >= 0, got " + ohms + ", " + frequencyHz);
        }
        if (!moreLines.isEmpty() && frequencyHz == 0.0) {
            throw new IllegalArgumentException("Only an AC source has three phases");
        }
    }

    /** With one terminal pair. */
    public OutputSpec(DoubleSupplier volts, DoubleSupplier maxAmps, double ohms, double frequencyHz,
                      Waveform waveform, RelativeSide plus, RelativeSide minus) {
        this(volts, maxAmps, ohms, frequencyHz, waveform, plus, minus, List.of());
    }

    /** A DC source; current never flows back into it. Plus at the back, minus at the front. */
    public static OutputSpec dc(DoubleSupplier volts, DoubleSupplier maxAmps) {
        return new OutputSpec(volts, maxAmps, 0.05, 0.0, Waveform.DC, RelativeSide.BACK, RelativeSide.FRONT);
    }

    /** A 50 Hz sine source. Live at the back, neutral at the front. */
    public static OutputSpec ac(DoubleSupplier volts, DoubleSupplier maxAmps) {
        return new OutputSpec(volts, maxAmps, 0.05, 50.0, Waveform.SINE, RelativeSide.BACK, RelativeSide.FRONT);
    }

    public OutputSpec internalResistance(double newOhms) {
        return new OutputSpec(volts, maxAmps, newOhms, frequencyHz, waveform, plus, minus, moreLines);
    }

    /** Swing of a DC voltage as a fraction of it, 0.02 for a plain switching supply. Since 1.1. */
    public OutputSpec ripple(double fraction) {
        if (frequencyHz > 0.0 || !(fraction >= 0.0) || !(fraction <= 1.0)) {
            throw new IllegalArgumentException("Only a DC source has ripple, from 0 to 1");
        }
        return new OutputSpec(volts, maxAmps, ohms, frequencyHz, Waveform.rippled(fraction), plus, minus, moreLines);
    }

    /** Frequency and shape of an AC source. */
    public OutputSpec wave(double hz, Waveform shape) {
        if (!(hz > 0.0) || frequencyHz == 0.0) {
            throw new IllegalArgumentException("Only an AC source has a wave, and its frequency is above 0");
        }
        return new OutputSpec(volts, maxAmps, ohms, hz, shape, plus, minus, moreLines);
    }

    public OutputSpec terminals(RelativeSide plusOrLive, RelativeSide minusOrNeutral) {
        return new OutputSpec(volts, maxAmps, ohms, frequencyHz, waveform, plusOrLive, minusOrNeutral, moreLines);
    }

    /**
     * Three lines, each 120 degrees behind the one before, and a neutral. Voltage and current limit are those
     * of one line against neutral. Since 1.1.
     */
    public OutputSpec threePhase(RelativeSide line1, RelativeSide line2, RelativeSide line3, RelativeSide neutral) {
        return new OutputSpec(volts, maxAmps, ohms, frequencyHz, waveform, line1, neutral, List.of(line2, line3));
    }

    static void checkSides(RelativeSide plus, RelativeSide minus, List<RelativeSide> moreLines) {
        if (Objects.requireNonNull(plus, "plus") == Objects.requireNonNull(minus, "minus")) {
            throw new IllegalArgumentException("Both terminals are on the " + plus + " side");
        }
        if (moreLines.size() != 0 && moreLines.size() != 2) {
            throw new IllegalArgumentException("Need one line or three, got " + (1 + moreLines.size()));
        }
    }
}
