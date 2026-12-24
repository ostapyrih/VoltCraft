package com.ostapyrih.voltcraft.api.device;

import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * How a device takes power. The suppliers are asked every tick, so a device may change its demand
 * at any time; 0 means switched off.
 *
 * @param load what stays constant when the voltage changes
 * @param demand watts for {@link Load#RESISTANCE} (at nominal voltage) and {@link Load#POWER}, amps for {@link Load#CURRENT}
 * @param plus side of the plus or live terminal
 * @param minus side of the minus or neutral terminal
 * @param starting extra current after switching on; {@link Starting#NONE} for most devices. Since 1.1.
 * @param moreLines sides of L2 and L3 of a three-phase input; empty otherwise. Since 1.1.
 * @param plugged whether it has a cord with a mains plug instead of the terminals; see {@link #plug}. Since 1.1.
 * @param cord where that cord leaves the device; null for the middle of the side nearest to the socket. Since 1.2.
 * @param plugType null without a plug. Since 1.3.
 */
public record InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                        double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus, Starting starting,
                        List<RelativeSide> moreLines, boolean plugged, @Nullable Cord cord,
                        @Nullable PlugType plugType) {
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

    /**
     * The power inlet of a device, in pixels of its block model facing north: x from west to east, y upwards,
     * z from the front (0) to the back (16).
     *
     * @param side where the plug sticks out
     */
    public record Cord(double x, double y, double z, RelativeSide side) {
        public Cord {
            Objects.requireNonNull(side, "side");
            for (double at : new double[]{x, y, z}) {
                if (!(at >= -16.0 && at <= 32.0)) {
                    throw new IllegalArgumentException("Need -16 to 32 pixels, got " + x + ", " + y + ", " + z);
                }
            }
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
        moreLines = List.copyOf(moreLines);
        OutputSpec.checkSides(plus, minus, moreLines);
        if (plugged != (plugType != null)) {
            throw new IllegalArgumentException("A plug needs a type, and only a plug has one");
        }
        if (plugged && (current != CurrentType.AC || moreLines.size() + 1 != plugType.lines())) {
            throw new IllegalArgumentException(plugType + " is for AC with " + plugType.lines() + " line(s)");
        }
        if (cord != null && !plugged) {
            throw new IllegalArgumentException("Only a device with a mains plug has a cord: call plug() before cordAt()");
        }
        if (!(nominalVolts > 0.0) || !(minVolts >= 0.0) || !(minVolts <= nominalVolts) || !(maxVolts >= nominalVolts)) {
            throw new IllegalArgumentException("Need 0 <= min <= nominal <= max volts, got " + minVolts + ", "
                + nominalVolts + ", " + maxVolts);
        }
    }

    /** With the common plug, if any. */
    public InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                     double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus, Starting starting,
                     List<RelativeSide> moreLines, boolean plugged, @Nullable Cord cord) {
        this(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, starting, moreLines, plugged, cord,
            plugged ? PlugType.SCHUKO : null);
    }

    /** With the cord at the side nearest to the socket. */
    public InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                     double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus, Starting starting,
                     List<RelativeSide> moreLines, boolean plugged) {
        this(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, starting, moreLines, plugged, null);
    }

    /** Without starting current. */
    public InputSpec(Load load, DoubleSupplier demand, CurrentType current, double nominalVolts,
                     double minVolts, double maxVolts, RelativeSide plus, RelativeSide minus) {
        this(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, Starting.NONE, List.of(), false, null);
    }

    /** Draws {@code multiple} times the current at first and settles within {@code seconds} of game time. Since 1.1. */
    public InputSpec starting(double multiple, double seconds) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, new Starting(multiple, seconds), moreLines, plugged, cord, plugType);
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
        return new InputSpec(load, demand, type, nominalVolts, minVolts, maxVolts, plus, minus, starting, moreLines, plugged, cord, plugType);
    }

    /** Permitted voltage, such as 100 to 240 V for a universal power supply. */
    public InputSpec range(double min, double max) {
        return new InputSpec(load, demand, current, nominalVolts, min, max, plus, minus, starting, moreLines, plugged, cord, plugType);
    }

    public InputSpec terminals(RelativeSide plusOrLive, RelativeSide minusOrNeutral) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plusOrLive, minusOrNeutral, starting, moreLines, plugged, cord, plugType);
    }

    /**
     * AC from a wall socket or an extension lead instead of terminals on the sides. The player takes the plug by
     * sneaking and clicking the device with an empty hand, then clicks an outlet at most three blocks away. The
     * socket remembers what is plugged in; the device has nothing to store. Up to 16 A, 3700 W at 230 V. Since 1.1.
     */
    public InputSpec plug() {
        return plug(PlugType.SCHUKO);
    }

    /**
     * {@link #plug()} with a plug of another type. With {@link PlugType#CEE_16} or {@link PlugType#CEE_32} the
     * device takes three lines, as after {@link #threePhase}. Since 1.3.
     */
    public InputSpec plug(PlugType type) {
        List<RelativeSide> lines = type.lines() == 1 ? List.of()
            : moreLines.size() == 2 ? moreLines : List.of(RelativeSide.LEFT, RelativeSide.RIGHT);
        return new InputSpec(load, demand, CurrentType.AC, nominalVolts, minVolts, maxVolts, plus, minus, starting, lines, true, cord, type);
    }

    /**
     * Where the cord of {@link #plug} enters the device, with the plug sticking out of its back. Pixels of the
     * block model facing north, as Blockbench shows them; VoltCraft turns the point with the block. Only the
     * picture changes. The client needs it too, so describe the device on both sides. Since 1.2.
     */
    public InputSpec cordAt(double x, double y, double z) {
        return cordAt(x, y, z, RelativeSide.BACK);
    }

    /** The same with the plug sticking out of {@code side}. Since 1.2. */
    public InputSpec cordAt(double x, double y, double z, RelativeSide side) {
        return new InputSpec(load, demand, current, nominalVolts, minVolts, maxVolts, plus, minus, starting, moreLines,
            plugged, new Cord(x, y, z, side), plugType);
    }

    /**
     * Three AC lines and a neutral. The demand is the total of all lines and the voltage that of one line to
     * neutral, 230 V in a 400 V supply. A balanced load works with its neutral left unconnected. Since 1.1.
     */
    public InputSpec threePhase(RelativeSide line1, RelativeSide line2, RelativeSide line3, RelativeSide neutral) {
        return new InputSpec(load, demand, CurrentType.AC, nominalVolts, minVolts, maxVolts, line1, neutral, starting,
            List.of(line2, line3), false, null);
    }
}
