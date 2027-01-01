package com.ostapyrih.voltcraft.simulation.electrical;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What goes into a place of a modular panel. Each takes 18 mm of the rail, as real single-pole devices do. */
public enum PanelModule implements StringRepresentable {
    B6(Curve.B, 6), B10(Curve.B, 10), B16(Curve.B, 16), B25(Curve.B, 25), B32(Curve.B, 32), B40(Curve.B, 40),
    C6(Curve.C, 6), C10(Curve.C, 10), C16(Curve.C, 16), C25(Curve.C, 25), C32(Curve.C, 32), C40(Curve.C, 40),
    RESIDUAL_30(0.03), RESIDUAL_100(0.1),
    VOLTAGE_RELAY(0.0);

    /** Instant trip of a miniature circuit breaker, as a multiple of its rating: the upper limits of IEC 60898. */
    public enum Curve {
        /** 3 to 5 times: long cables and lights. */
        B(5.0),
        /** 5 to 10 times: sits out the start of a motor. */
        C(10.0);

        private final double instantMultiple;

        Curve(double instantMultiple) {
            this.instantMultiple = instantMultiple;
        }

        public double instantMultiple() {
            return instantMultiple;
        }
    }

    @org.jetbrains.annotations.Nullable
    private final Curve curve;
    private final double ratedAmps;
    private final double leakageAmps;

    PanelModule(Curve curve, double ratedAmps) {
        this.curve = curve;
        this.ratedAmps = ratedAmps;
        this.leakageAmps = 0.0;
    }

    PanelModule(double leakageAmps) {
        this.curve = null;
        this.ratedAmps = 0.0;
        this.leakageAmps = leakageAmps;
    }

    /** Whether it opens on too much current. */
    public boolean isBreaker() {
        return curve != null;
    }

    public double ratedAmps() {
        return ratedAmps;
    }

    /** Current that opens it at once; infinite for a module that does not look at the current. */
    public double instantAmps() {
        return curve != null ? curve.instantMultiple() * ratedAmps : Double.POSITIVE_INFINITY;
    }

    /** Current missing in the return wire that opens it; 0 for a module that does not compare the two. */
    public double leakageAmps() {
        return leakageAmps;
    }

    public double nextLoad(double load, double amps, double seconds) {
        return curve != null ? BreakerElement.nextThermalLoad(load, amps, ratedAmps, seconds) : 0.0;
    }

    public boolean trips(double load, double amps) {
        return curve != null && (amps >= instantAmps() || load >= BreakerElement.THERMAL_TRIP_LOAD);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
