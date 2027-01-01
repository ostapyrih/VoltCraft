package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class SolarElement implements ElectricalElement {
        public static final int STATE_TEMP = 0;

        public static final String KEY_STATE_ARRAY = "stateArray";
        public static final String KEY_TOTAL_ENERGY = "total_energy_generated";
    public static final int[][] TERMINAL_OFFSETS = {{0, 0, 1}, {0, 0, -1}};

    /** FACING-relative: {@code [BACK (-), FRONT (+)]}, as the signs on the model; null facing degrades to NORTH. */
    public static BlockPos[] resolveTerminals(BlockPos pos, Direction facing) {
        Direction f = facing != null ? facing : Direction.NORTH;
        return new BlockPos[]{pos.relative(f.getOpposite()), pos.relative(f)};
    }
    public static final double MIN_RESISTANCE_OHM = 0.05;
    public static final double BLOCKED_RESISTANCE_OHM = 1.0e6;
    /** Share of the short-circuit current that leaks inside the panel at its open voltage, in any light. */
    public static final double SHUNT_SHARE = 0.01;
    public static final double IRRAD_HEAT_W_PER_W_M2 = 0.06;
    public static final double THERMAL_MASS_J_PER_K = 500.0;
    public static final double COOLING_COEFF_W_PER_K = 2.0;
    public static final int TELE_V = 0;
    public static final int TELE_I = 1;

    private final DoubleSupplier electromotiveForce;
    private final DoubleSupplier internalResistance;
    private final DoubleSupplier irradiance;
    private final DoubleSupplier shortCircuitCurrent;
    private final double[] telemetryCell;
    private double ambientC = GridConstants.AMBIENT_C;

    /** Panel without a short-circuit limit: a plain Thevenin source behind a blocking diode. */
    public SolarElement(DoubleSupplier electromotiveForce, DoubleSupplier internalResistance,
                        DoubleSupplier irradiance, double[] telemetryCell) {
        this(electromotiveForce, internalResistance, () -> Double.POSITIVE_INFINITY, irradiance, telemetryCell);
    }

    public SolarElement(DoubleSupplier electromotiveForce, DoubleSupplier internalResistance,
                        DoubleSupplier shortCircuitCurrent, DoubleSupplier irradiance, double[] telemetryCell) {
        this.shortCircuitCurrent = Objects.requireNonNull(shortCircuitCurrent, "shortCircuitCurrent");
        this.electromotiveForce = Objects.requireNonNull(electromotiveForce, "electromotiveForce");
        this.internalResistance = Objects.requireNonNull(internalResistance, "internalResistance");
        this.irradiance = Objects.requireNonNull(irradiance, "irradiance");
        if (telemetryCell.length < 2) {
            throw new IllegalArgumentException("telemetryCell needs length >= 2");
        }
        this.telemetryCell = telemetryCell;
    }

    @Override
    public void setAmbientC(double celsius) {
        this.ambientC = celsius;
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public int stateCount() {
        return 1;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                      double[] state, double omega) {
        double emf = electromotiveForce.getAsDouble();
        if (!(emf > 0.0)) {
            return;
        }
        // Blocking diode: a rail above the panel's open-circuit voltage (a battery at dusk)
        // must not discharge through the panel. Continuous at v = emf, so Newton converges.
        double across = v[terminals[1]].re - v[terminals[0]].re;
        double r = Math.max(MIN_RESISTANCE_OHM, internalResistance.getAsDouble());
        double isc = shortCircuitCurrent.getAsDouble();
        // Exactly 0 V is the kernel's cold-start probe: answer with the open-circuit line, because
        // the current-source line extrapolates to kilovolts and Newton cannot walk back from there.
        if (across > emf) {
            r = BLOCKED_RESISTANCE_OHM;
        } else if (across != 0.0 && (emf - across) / r > isc * (1.0 - SHUNT_SHARE * across / emf)) {
            // Below the knee the panel is a current source: a low rail gets Isc, not more power.
            r = emf / (SHUNT_SHARE * isc);
            emf = isc * r;
        }
        // South-positive source polarity: terminals[1] (south) is positive.
        Stamps.thevenin(y, in, terminals[1], terminals[0],
            new Complex(1.0 / r, 0.0), new Complex(emf, 0.0));
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        double intoPos = 0.0;
        if (it.length > 0 && it[0] != null) {
            intoPos = it[0].re;
        }
        double terminalV = 0.0;
        if (vt.length > 1 && vt[0] != null && vt[1] != null) {
            terminalV = vt[1].re - vt[0].re;
        }
        telemetryCell[TELE_V] = terminalV;
        telemetryCell[TELE_I] = intoPos;
        // Full sun warms the cells about 30 K above the air.
        double heatingW = IRRAD_HEAT_W_PER_W_M2 * Math.max(0.0, irradiance.getAsDouble())
;
        double coolingW = COOLING_COEFF_W_PER_K * (state[STATE_TEMP] - ambientC);
        dxdt[STATE_TEMP] = (heatingW - coolingW) / THERMAL_MASS_J_PER_K;
    }

    public static boolean isActiveSource(double electromotiveForce) {
        return electromotiveForce > 0.0;
    }

    public static double[] newStateArray() {
        return new double[]{GridConstants.AMBIENT_C};
    }

    public static double[] snapshotState(double[] live) {
        Objects.requireNonNull(live, "live");
        return live.clone();
    }

    public static void assignState(double[] dst, double[] src) {
        if (dst == null || dst.length != 1 || src == null || src.length != 1) {
            throw new IllegalArgumentException(
                "SolarPanelBlockEntity holds 1 state, got dst="
                    + (dst == null ? "null" : dst.length) + " src=" + (src == null ? "null" : src.length));
        }
        dst[STATE_TEMP] = src[STATE_TEMP];
    }

    public static void writeNbt(CompoundTag view, double temperatureC, double totalEnergyJoules) {
        List<Double> boxed = new ArrayList<>(1);
        boxed.add(temperatureC);
        NbtAccess.putDoubles(view, KEY_STATE_ARRAY, boxed);
        view.putDouble(KEY_TOTAL_ENERGY, totalEnergyJoules);
    }

    public static double[] readNbtState(CompoundTag view) {
        List<Double> list = NbtAccess.getDoubles(view, KEY_STATE_ARRAY);
        if (list.size() != 1) {
            return newStateArray();
        }
        return new double[]{list.get(0)};
    }

    public static double readNbtTotalEnergy(CompoundTag view) {
        return NbtAccess.getDouble(view, KEY_TOTAL_ENERGY, 0.0);
    }
}
