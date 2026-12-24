package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.simulation.core.Complex;

import java.util.List;

/**
 * What a port carried in the last solve, over one line or three.
 *
 * @param volts line to neutral, the mean of all lines
 * @param amps current of the line that carries most
 * @param watts sum of all lines
 */
record PortState(double volts, double amps, double watts, PhaseOrder phaseOrder, List<Line> lines) {
    record Line(double volts, double amps, double watts) {
    }

    static PortState dead(int lines) {
        return new PortState(0.0, 0.0, 0.0, PhaseOrder.NONE, java.util.Collections.nCopies(lines, new Line(0.0, 0.0, 0.0)));
    }

    static PortState of(List<Line> lines, Complex[] across) {
        return new PortState(lines.stream().mapToDouble(Line::volts).average().orElse(0.0),
            lines.stream().mapToDouble(Line::amps).max().orElse(0.0),
            lines.stream().mapToDouble(Line::watts).sum(), order(across), lines);
    }

    double lowest() {
        return lines.stream().mapToDouble(line -> Math.abs(line.volts)).min().orElse(0.0);
    }

    double highest() {
        return lines.stream().mapToDouble(line -> Math.abs(line.volts)).max().orElse(0.0);
    }

    private static PhaseOrder order(Complex[] across) {
        if (across.length < 3) {
            return PhaseOrder.NONE;
        }
        double second = lag(across[0], across[1]);
        double third = lag(across[1], across[2]);
        if (Double.isNaN(second) || Double.isNaN(third)) {
            return PhaseOrder.NONE;
        }
        double step = 2.0 * Math.PI / 3.0;
        double tolerance = Math.toRadians(30.0);
        if (Math.abs(second - step) < tolerance && Math.abs(third - step) < tolerance) {
            return PhaseOrder.FORWARD;
        }
        return Math.abs(second + step) < tolerance && Math.abs(third + step) < tolerance
            ? PhaseOrder.REVERSE : PhaseOrder.NONE;
    }

    /** By how much {@code b} trails {@code a}; NaN when either is dead. */
    private static double lag(Complex a, Complex b) {
        if (a.magnitude() < DeviceElement.DEAD_VOLTS || b.magnitude() < DeviceElement.DEAD_VOLTS) {
            return Double.NaN;
        }
        return Math.IEEEremainder(Math.atan2(a.im, a.re) - Math.atan2(b.im, b.re), 2.0 * Math.PI);
    }
}
