package com.ostapyrih.voltcraft.simulation.generation;

/**
 * Solar input of a power station. It changes how hard it pulls a little every tick and keeps going the way that
 * brought more power, within the volts, amps and watts the station allows. On a battery it ends at the amps.
 */
public final class SunInput {
    private static final double SMALL_STEP = 0.03;
    private static final double BIG_STEP = 0.15;
    /** Gain that shows the best point is still far away. */
    private static final double CLEAR_GAIN = 1.02;
    private static final double START_SHARE = 0.02;

    private final double minVolts;
    private final double maxVolts;
    private final double maxAmps;
    private final double maxWatts;
    private double siemens;
    private double lastWatts;
    private int way = 1;

    public SunInput(double minVolts, double maxVolts, double maxAmps, double maxWatts) {
        this.minVolts = minVolts;
        this.maxVolts = maxVolts;
        this.maxAmps = maxAmps;
        this.maxWatts = maxWatts;
    }

    public double maxWatts() {
        return maxWatts;
    }

    public double maxVolts() {
        return maxVolts;
    }

    /**
     * @param volts measured, negative with the poles swapped
     * @param room watts the battery and the outputs can use
     * @return conductance to load the source with
     */
    public double next(double volts, double amps, double room) {
        double limit = Math.min(maxWatts, room);
        if (volts > maxVolts || limit <= 0.0 || volts < minVolts && siemens == 0.0) {
            siemens = 0.0;
            lastWatts = 0.0;
            way = 1;
            return 0.0;
        }
        double watts = volts * amps;
        double over = Math.max(watts / limit, amps / maxAmps);
        if (volts < minVolts) {
            siemens = siemens * minVolts * minVolts < 1.0e-3 * maxWatts ? 0.0 : siemens / 2.0;
            way = 1;
        } else if (siemens == 0.0) {
            siemens = START_SHARE * limit / (volts * volts);
            way = 1;
        } else if (over > 1.0) {
            siemens /= over;
        } else {
            if (watts < lastWatts) {
                way = -way;
            }
            siemens *= 1.0 + way * (watts > CLEAR_GAIN * lastWatts && way > 0 ? BIG_STEP : SMALL_STEP);
        }
        lastWatts = watts;
        return siemens;
    }
}
