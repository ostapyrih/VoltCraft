package com.ostapyrih.voltcraft.simulation.electrical;

/** Tells a short circuit from a heavy load. */
public final class ShortCircuit {
    /** Share of the rated load resistance; a starting motor stays well above it. */
    private static final double SHARE = 0.1;
    private static final double MIN_AMPS = 0.01;
    /** Solves a short has to last, so a breaker or fuse in the wire opens first. */
    public static final int CONFIRM_TICKS = 2;

    private ShortCircuit() {
    }

    /** Whether what hangs on a source of {@code nominalVolts} and {@code ratedAmps} is next to no resistance. */
    public static boolean across(double volts, double amps, double nominalVolts, double ratedAmps) {
        return Math.abs(amps) > MIN_AMPS && ratedAmps > 0.0 && nominalVolts > 0.0
            && Math.abs(volts / amps) < SHARE * nominalVolts / ratedAmps;
    }
}
