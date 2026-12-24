package com.ostapyrih.voltcraft.simulation.grid;

/** What a device adds to or takes from the ripple of a DC network. */
public interface RippleFilter {
    /** Output capacitor of a switching converter. */
    double SWITCHING_FARADS = 1.0e-3;
    double SWITCHING_RIPPLE = 0.02;

    /**
     * Ripple on the DC this device puts out, peak to peak as a fraction of the voltage.
     *
     * @param farads capacitors on the network
     * @param ohms resistance of the batteries on the network, infinite without any
     */
    default double outputRipple(double farads, double ohms) {
        return 0.0;
    }

    default double capacitanceFarads() {
        return 0.0;
    }

    /** A battery holds its voltage whatever flows, up to its internal resistance. */
    default double smoothingOhms() {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * Rectified mains: between two pulses the load lives on the capacitors.
     *
     * @param unfiltered swing of the bare half waves, the most it can be
     */
    static double pulses(double amps, double pulsesPerSecond, double volts, double farads, double ohms, double unfiltered) {
        if (!(volts > 1.0) || !(pulsesPerSecond > 0.0)) {
            return 0.0;
        }
        double load = Math.max(amps, 0.01);
        return Math.min(unfiltered, Math.min(load / (pulsesPerSecond * farads), load * ohms) / volts);
    }

    static double switching(double ownRipple, double farads) {
        return ownRipple * SWITCHING_FARADS / (SWITCHING_FARADS + farads);
    }
}
