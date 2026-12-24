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
 */
public record InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                        double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus) {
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
        OutputSpec.checkSides(plus, minus);
        if (!(nominalVolts > 0.0) || !(minVolts >= 0.0) || !(minVolts <= nominalVolts) || !(maxVolts >= nominalVolts)) {
            throw new IllegalArgumentException("Need 0 <= min <= nominal <= max volts, got " + minVolts + ", "
                + nominalVolts + ", " + maxVolts);
        }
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
        return new InputSpec(load, demand, type, nominalVolts, minVolts, maxVolts, plus, minus);
    }

    /** Permitted voltage, such as 100 to 240 V for a universal power supply. */
    public InputSpec range(double min, double max) {
        return new InputSpec(load, demand, current, nominalVolts, min, max, plus, minus);
    }

    public InputSpec terminals(RelativeSide plusOrLive, RelativeSide minusOrNeutral) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plusOrLive, minusOrNeutral);
    }
}
