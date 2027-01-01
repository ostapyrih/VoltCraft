package com.ostapyrih.voltcraft.simulation.generation;

/**
 * How much of the sunlight a solar controller may ask of its panels. Asking for the very peak, or for what the
 * cables lose on the way, makes the voltage of the panels collapse, and the output goes off and on.
 */
public final class SunBudget {
    /** Distance kept from the peak. */
    private static final double MARGIN = 0.015;
    private static final double LOSS_RESERVE = 1.05;
    /** A collapse in less light than this is the normal end of the day. */
    private static final double DIM_WATTS = 6.0;
    private static final double BACK_OFF = 0.9;
    private static final double MIN_SHARE = 0.1;
    private static final double REGAIN_PER_TICK = 1.0 / 2400.0;
    private static final int FIRST_WAIT_TICKS = 600;
    private static final int LONGEST_WAIT_TICKS = 12_000;

    /** Below 1 for panels that cannot all work at their peak together, such as unlike ones in series. */
    private double share = 1.0;
    private int wait;
    private int nextWait = FIRST_WAIT_TICKS;
    private boolean wasUp;

    /** @param lossWatts what the panels give but does not arrive */
    public double usable(double peakWatts, double lossWatts) {
        return Math.max(0.0, share * (1.0 - MARGIN) * peakWatts - LOSS_RESERVE * Math.max(0.0, lossWatts));
    }

    /**
     * Once per tick. After a collapse it asks for less, and tries for more only after a while, each time later.
     *
     * @param up whether the input voltage is high enough to work
     */
    public void watch(boolean up, double peakWatts) {
        if (wasUp && !up && peakWatts > DIM_WATTS) {
            share = Math.max(MIN_SHARE, BACK_OFF * share);
            wait = nextWait;
            nextWait = Math.min(LONGEST_WAIT_TICKS, 2 * nextWait);
        } else if (wait > 0) {
            wait--;
        } else if (share < 1.0) {
            share = Math.min(1.0, share + REGAIN_PER_TICK);
        } else {
            nextWait = FIRST_WAIT_TICKS;
        }
        wasUp = up;
    }

    public double share() {
        return share;
    }
}
