package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class CreativeGeneratorElement implements ElectricalElement {
    public static final int[][] TERMINAL_OFFSETS = {{0, 0, -1}, {0, 0, 1}};

    /** FACING-relative: {@code [FRONT (-), BACK (+)]}; null facing degrades to NORTH. */
    public static BlockPos[] resolveTerminals(BlockPos pos, Direction facing) {
        Direction f = facing != null ? facing : Direction.NORTH;
        return new BlockPos[]{pos.relative(f), pos.relative(f.getOpposite())};
    }

    public static final double MIN_RESISTANCE_OHM = 1e-4;
    private static final double LIMITED_SHUNT_OHM = 1.0e3;
    public static final int TELE_V = 0;
    public static final int TELE_I = 1;

    private final BooleanSupplier enabled;
    private final DoubleSupplier electromotiveForce;
    private final DoubleSupplier internalResistance;
    private final DoubleSupplier maxCurrent;
    private final double[] telemetryCell;
    /** Angle of the output voltage; telemetry is measured along it. */
    private double phase;

    /** Source without a current limit. */
    public CreativeGeneratorElement(BooleanSupplier enabled, DoubleSupplier electromotiveForce,
                                    DoubleSupplier internalResistance, double[] telemetryCell) {
        this(enabled, electromotiveForce, internalResistance, () -> Double.POSITIVE_INFINITY, telemetryCell);
    }

    public CreativeGeneratorElement(BooleanSupplier enabled, DoubleSupplier electromotiveForce,
                                    DoubleSupplier internalResistance, DoubleSupplier maxCurrent,
                                    double[] telemetryCell) {
        this.maxCurrent = Objects.requireNonNull(maxCurrent, "maxCurrent");
        this.enabled = Objects.requireNonNull(enabled, "enabled");
        this.electromotiveForce = Objects.requireNonNull(electromotiveForce, "electromotiveForce");
        this.internalResistance = Objects.requireNonNull(internalResistance, "internalResistance");
        if (telemetryCell.length < 2) {
            throw new IllegalArgumentException("telemetryCell needs length >= 2");
        }
        this.telemetryCell = telemetryCell;
    }

    @Override
    public void setOutputPhase(double radians) {
        this.phase = radians;
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                      double[] state, double omega) {
        if (!enabled.getAsBoolean()) {
            return;
        }
        double emf = electromotiveForce.getAsDouble();
        if (!(emf > 0.0)) {
            return;
        }
        double r = Math.max(MIN_RESISTANCE_OHM, internalResistance.getAsDouble());
        Complex across = v[terminals[1]].sub(v[terminals[0]]);
        Complex drive = Complex.polar(emf, phase).sub(across);
        double limit = maxCurrent.getAsDouble();
        // Exactly 0 V is the cold-start probe and takes the open-circuit line below.
        if (across.magnitude() > 0.0 && inPhase(drive) > 0.0 && drive.magnitude() / r > limit) {
            // At its limit the supply is a current source: the bus sags to limit * load.
            // The shunt keeps an unloaded bus solvable and carries nothing at the solution.
            Complex current = drive.mul(new Complex(limit / drive.magnitude(), 0.0));
            Stamps.thevenin(y, in, terminals[1], terminals[0], new Complex(1.0 / LIMITED_SHUNT_OHM, 0.0),
                across.add(current.mul(new Complex(LIMITED_SHUNT_OHM, 0.0))));
            return;
        }
        // South-positive source polarity: terminals[1] (south) is positive.
        Stamps.thevenin(y, in, terminals[1], terminals[0],
            new Complex(1.0 / r, 0.0), Complex.polar(emf, phase));
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        double intoNeg = 0.0;
        if (it.length > 0 && it[0] != null) {
            intoNeg = inPhase(it[0]);
        }
        double terminalV = 0.0;
        if (vt.length > 1 && vt[0] != null && vt[1] != null) {
            terminalV = inPhase(vt[1].sub(vt[0]));
        }
        telemetryCell[TELE_V] = terminalV;
        telemetryCell[TELE_I] = intoNeg;
    }

    private double inPhase(Complex value) {
        return value.mul(Complex.polar(1.0, -phase)).re;
    }

    public static boolean isActiveSource(boolean enabled, double electromotiveForce) {
        return enabled && electromotiveForce > 0.0;
    }

    public static boolean isACSource(double frequencyHz) {
        return frequencyHz > 0.001;
    }

    public static double[] newStateArray() {
        return new double[0];
    }

    public static double[] snapshotState(double[] live) {
        Objects.requireNonNull(live, "live");
        if (live.length != 0) {
            throw new IllegalArgumentException(
                "CreativeGeneratorBlockEntity holds 0 states, got " + live.length);
        }
        return live.clone();
    }

    public static void assignState(double[] dst, double[] src) {
        if (dst == null || dst.length != 0 || src == null || src.length != 0) {
            throw new IllegalArgumentException(
                "CreativeGeneratorBlockEntity holds 0 states, got dst="
                    + (dst == null ? "null" : dst.length) + " src=" + (src == null ? "null" : src.length));
        }
    }
}
