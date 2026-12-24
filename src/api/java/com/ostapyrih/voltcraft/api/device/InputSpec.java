package com.ostapyrih.voltcraft.api.device;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * How a device takes power. The suppliers are asked every tick, so a device may change its demand
 * at any time; 0 means switched off.
 *
 * @param load what stays constant when the voltage changes
 * @param demand watts for {@link Load#RESISTANCE} (at nominal voltage) and {@link Load#POWER}, amps for {@link Load#CURRENT}
 * @param plus side of the plus or live terminal
 * @param minus side of the minus or neutral terminal
 * @param starting extra current after switching on; {@link Starting#NONE} for most devices. Since 1.1.
 */
public record InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                        double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus, Starting starting) {
    /**
     * A motor or a big transformer draws several times its running current until it is up to speed.
     *
     * @param multiple current at standstill against the running current, about 6 for a motor
     * @param seconds time to reach running current
     */
    public record Starting(double multiple, double seconds) {
        public static final Starting NONE = new Starting(1.0, 0.0);

        public Starting {
            if (!(multiple >= 1.0) || !Double.isFinite(multiple) || !(seconds >= 0.0) || !Double.isFinite(seconds)) {
                throw new IllegalArgumentException("Need multiple >= 1 and seconds >= 0, got " + multiple + ", " + seconds);
            }
        }

        /** Current against the running current {@code elapsed} seconds after the start. */
        public double at(double elapsed) {
            double left = seconds > 0.0 ? 1.0 - elapsed / seconds : 0.0;
            // An induction motor holds its starting current until it is almost up to speed.
            return left <= 0.0 ? 1.0 : 1.0 + (multiple - 1.0) * (1.0 - (1.0 - left) * (1.0 - left));
        }
    }

    public enum Load {
        /** Heaters and filament lamps: power falls with the square of the voltage. Never disconnects itself. */
        RESISTANCE,
        /** Switched-mode electronics such as a computer: less voltage, more current. */
        POWER,
        /** LED drivers and chargers. */
        CURRENT
    }

    public InputSpec {
        Objects.requireNonNull(load, "load");
        Objects.requireNonNull(demand, "demand");
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(starting, "starting");
        OutputSpec.checkSides(plus, minus);
        if (!(nominalVolts > 0.0) || !(minVolts >= 0.0) || !(minVolts <= nominalVolts) || !(maxVolts >= nominalVolts)) {
            throw new IllegalArgumentException("Need 0 <= min <= nominal <= max volts, got " + minVolts + ", "
                + nominalVolts + ", " + maxVolts);
        }
    }

    /** Without starting current. */
    public InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                     double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus) {
        this(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, Starting.NONE);
    }

    /** Draws {@code multiple} times the current at first and settles within {@code seconds} of game time. Since 1.1. */
    public InputSpec starting(double multiple, double seconds) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, new Starting(multiple, seconds));
    }

    /** A heater or lamp giving {@code ratedWatts} at its nominal voltage. */
    public static InputSpec resistive(double nominalVolts, DoubleSupplier ratedWatts) {
        return of(Load.RESISTANCE, nominalVolts, ratedWatts);
    }

    /** Electronics that take the same power at any permitted voltage. */
    public static InputSpec constantPower(double nominalVolts, DoubleSupplier watts) {
        return of(Load.POWER, nominalVolts, watts);
    }

    public static InputSpec constantCurrent(double nominalVolts, DoubleSupplier amps) {
        return of(Load.CURRENT, nominalVolts, amps);
    }

    /** Permitted voltage is 85% to 110% of nominal, any current, plus at the back, minus at the front. */
    private static InputSpec of(Load load, double nominalVolts, DoubleSupplier demand) {
        return new InputSpec(load, demand, CurrentType.ANY, nominalVolts, 0.85 * nominalVolts, 1.1 * nominalVolts,
            RelativeSide.BACK, RelativeSide.FRONT);
    }

    public InputSpec dc() {
        return with(CurrentType.DC);
    }

    public InputSpec ac() {
        return with(CurrentType.AC);
    }

    private InputSpec with(CurrentType type) {
        return new InputSpec(load, demand, type, nominalVolts, minVolts, maxVolts, plus, minus, starting);
    }

    /** Permitted voltage, such as 100 to 240 V for a universal power supply. */
    public InputSpec range(double min, double max) {
        return new InputSpec(load, demand, current, nominalVolts, min, max, plus, minus, starting);
    }

    public InputSpec terminals(RelativeSide plusOrLive, RelativeSide minusOrNeutral) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plusOrLive, minusOrNeutral, starting);
    }
}
