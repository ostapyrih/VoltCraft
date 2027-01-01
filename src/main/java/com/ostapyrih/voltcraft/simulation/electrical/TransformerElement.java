package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;

/**
 * Two windings on one iron core, solved together with the networks on both sides: power goes whichever way the
 * networks push it and a short on one side is a heavy load on the other within the same tick. Terminals 0 and 1
 * are the high winding, 2 and 3 the low one. Direct current induces nothing and is left alone.
 */
public final class TransformerElement implements ElectricalElement {
    public static final double HIGH_VOLTS = 230.0;
    public static final double LOW_VOLTS = 24.0;
    public static final double RATED_VA = 5000.0;
    /** Loss in the iron at nominal voltage, with or without a load. */
    public static final double CORE_WATTS = 50.0;
    /** Resistance and leakage reactance as shares of the rated load: 4% impedance together. */
    private static final double RESISTANCE = 0.03;
    private static final double REACTANCE = 0.0265;
    /** From here on the iron is saturated and the voltage no longer passes. */
    private static final double SATURATION = 1.5;
    /**
     * Extra loss per squared distortion. Harmonics heat windings and core through eddy currents;
     * an estimate that gives a square wave about 1.5 times the losses of a sine.
     */
    private static final double DISTORTION_LOSS = 2.0;

    private static final double RATIO = LOW_VOLTS / HIGH_VOLTS;
    private static final double LOW_OHMS = LOW_VOLTS * LOW_VOLTS / RATED_VA;

    private boolean open;
    private boolean saturated;
    private double lossFactor = 1.0;
    private final double[] volts = new double[2];
    private final double[] amps = new double[2];
    private final double[] watts = new double[2];
    private final double[] phase = new double[2];

    /** Losses on a wave with this distortion (fraction) against those on a sine. */
    public static double lossFactor(double distortion) {
        return 1.0 + DISTORTION_LOSS * distortion * distortion;
    }

    /** Loss at full load on a sine. */
    public static double ratedLossWatts() {
        return CORE_WATTS + RESISTANCE * RATED_VA;
    }

    /** @param newOpen whether the thermal cut-out has opened */
    public void stage(boolean newOpen, double distortion) {
        open = newOpen;
        lossFactor = lossFactor(distortion);
    }

    /** Whether the voltage on one side is too high for the iron. */
    public boolean isSaturated() {
        return saturated;
    }

    /** RMS voltage across a winding, 0 for the high one and 1 for the low one. */
    public double volts(int winding) {
        return volts[winding];
    }

    public double phaseRadians(int winding) {
        return phase[winding];
    }

    public double amps(int winding) {
        return amps[winding];
    }

    /** Power that goes into the winding; negative where it comes out. */
    public double watts(int winding) {
        return watts[winding];
    }

    private static double flux(double high, double low) {
        return Math.max(high / HIGH_VOLTS, low / LOW_VOLTS);
    }

    /**
     * Looks at a fresh solution for a voltage the iron cannot carry, such as 230 V on the low winding.
     *
     * @return whether the network has to be solved again
     */
    public boolean saturate(Complex high, Complex low) {
        boolean now = flux(high.magnitude(), low.magnitude()) > SATURATION;
        boolean again = now && !saturated;
        saturated = now;
        return again;
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    /** Either side may be the source, so none is cut off for want of a load. */
    @Override
    public int inputPairs() {
        return 0;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    private Complex series() {
        double r = RESISTANCE * LOW_OHMS * lossFactor;
        double x = REACTANCE * LOW_OHMS;
        double square = r * r + x * x;
        return new Complex(r / square, -x / square);
    }

    private boolean isPassing(double omega) {
        return omega != 0.0 && !open && !saturated;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] t, Complex[] v, double[] state, double omega) {
        if (omega == 0.0 || open) {
            return;
        }
        Complex core = new Complex(CORE_WATTS * lossFactor / (HIGH_VOLTS * HIGH_VOLTS), 0.0);
        if (saturated) {
            Stamps.admittance(y, t[0], t[1], core);
            Stamps.admittance(y, t[2], t[3], core);
            return;
        }
        Complex series = series();
        Stamps.admittance(y, t[0], t[1], series.mul(new Complex(RATIO * RATIO, 0.0)).add(core));
        Stamps.admittance(y, t[2], t[3], series);
    }

    @Override
    public void stampCoupling(Complex[][] y, int[] t, double omega) {
        if (!isPassing(omega)) {
            return;
        }
        Complex mutual = series().mul(new Complex(RATIO, 0.0));
        for (int h = 0; h < 2; h++) {
            for (int l = 0; l < 2; l++) {
                int high = t[h];
                int low = t[2 + l];
                y[high][low] = h == l ? y[high][low].sub(mutual) : y[high][low].add(mutual);
                y[low][high] = h == l ? y[low][high].sub(mutual) : y[low][high].add(mutual);
            }
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        for (int k = 0; k < 2; k++) {
            Complex across = vt[2 * k].sub(vt[2 * k + 1]);
            Complex into = it[2 * k];
            volts[k] = across.magnitude();
            phase[k] = volts[k] > 0.0 ? across.phase() : 0.0;
            amps[k] = into.magnitude();
            watts[k] = across.re * into.re + across.im * into.im;
        }
    }
}
