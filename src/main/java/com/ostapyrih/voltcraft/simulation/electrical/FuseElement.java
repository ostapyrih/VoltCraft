package com.ostapyrih.voltcraft.simulation.electrical;

import java.util.function.DoubleSupplier;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class FuseElement implements ElectricalElement {
        /** The figures here belong to the 32 A cartridge; {@link #resistance} and {@link #decay} scale them. */
        public static final double R_FUSE_OHM = 0.005;
        public static final double RATED_CURRENT_A = 32.0;
        public static final double THERMAL_CAPACITY_J_PER_K = 10.0;
        public static final double COOLING_COEFF_W_PER_K = 0.5;
        /**
         * Integrity loss per second per A^2 of overload: a fast fuse, about 1 s at twice its rating, 10 s at
         * 1.3 times, one tick at a short circuit of several hundred amps.
         */
        public static final double INTEGRITY_DECAY_K = 1e-3;

        public static final int STATE_TEMP = 0;
        public static final int STATE_INTEGRITY = 1;

        public static final String KEY_STATE_ARRAY = "stateArray";
        public static final String KEY_BLOWN = "blown";
    public static final int[][] TERMINAL_OFFSETS = {{0, 0, -1}, {0, 0, 1}};

    /** FACING-relative: {@code [FRONT, BACK]}; null facing degrades to NORTH. */
    public static BlockPos[] resolveTerminals(BlockPos pos, Direction facing) {
        Direction f = facing != null ? facing : Direction.NORTH;
        return new BlockPos[]{pos.relative(f), pos.relative(f.getOpposite())};
    }

    private final BooleanSupplier blown;
    private final double[] telemetryCell;
    private final DoubleSupplier ratedAmps;
    private double ambientC = GridConstants.AMBIENT_C;

    public FuseElement(BooleanSupplier blown, double[] telemetryCell) {
        this(blown, () -> RATED_CURRENT_A, telemetryCell);
    }

    /** @param blown true also when no cartridge is fitted */
    public FuseElement(BooleanSupplier blown, DoubleSupplier ratedAmps, double[] telemetryCell) {
        this.ratedAmps = ratedAmps;
        this.blown = Objects.requireNonNull(blown, "blown");
        if (telemetryCell.length < 1) {
            throw new IllegalArgumentException("telemetryCell needs length >= 1");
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
        return 2;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                      double[] state, double omega) {
        if (!blown.getAsBoolean()) {
            Stamps.admittance(y, terminals[0], terminals[1],
                new Complex(1.0 / resistance(ratedAmps.getAsDouble()), 0.0));
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        double current = 0.0;
        if (it.length > 0 && it[0] != null) {
            current = it[0].magnitude();
        }
        telemetryCell[0] = current;
        double rated = ratedAmps.getAsDouble();
        double heatingW = current * current * resistance(rated);
        double coolingW = COOLING_COEFF_W_PER_K * (state[STATE_TEMP] - ambientC);
        dxdt[STATE_TEMP] = (heatingW - coolingW) / THERMAL_CAPACITY_J_PER_K;
        double overload = Math.max(0.0, current - rated);
        dxdt[STATE_INTEGRITY] = -overload * overload * decay(rated);
    }

    /** A thinner wire for a smaller rating: the same voltage across every fuse at its rated current. */
    public static double resistance(double ratedAmps) {
        return R_FUSE_OHM * RATED_CURRENT_A / ratedAmps;
    }

    /** Every fuse lasts equally long at the same multiple of its rating. */
    public static double decay(double ratedAmps) {
        return INTEGRITY_DECAY_K * RATED_CURRENT_A * RATED_CURRENT_A / (ratedAmps * ratedAmps);
    }

    public static double[] newStateArray() {
        return new double[]{GridConstants.AMBIENT_C, 1.0};
    }

    public static double[] snapshotState(double[] live) {
        Objects.requireNonNull(live, "live");
        return live.clone();
    }

    public static void assignState(double[] dst, double[] src) {
        if (dst == null || dst.length != 2 || src == null || src.length != 2) {
            throw new IllegalArgumentException(
                "FuseBoxBlockEntity holds 2 states, got dst="
                    + (dst == null ? "null" : dst.length) + " src=" + (src == null ? "null" : src.length));
        }
        dst[STATE_TEMP] = src[STATE_TEMP];
        dst[STATE_INTEGRITY] = src[STATE_INTEGRITY];
    }

    public static boolean blowCheck(double integrity, boolean alreadyBlown) {
        return alreadyBlown || integrity <= 0.0;
    }

    public static void writeNbt(CompoundTag view, double temperatureC, double integrity, boolean blown) {
        List<Double> boxed = new ArrayList<>(2);
        boxed.add(temperatureC);
        boxed.add(integrity);
        NbtAccess.putDoubles(view, KEY_STATE_ARRAY, boxed);
        view.putBoolean(KEY_BLOWN, blown);
    }

    public static double[] readNbtState(CompoundTag view) {
        List<Double> list = NbtAccess.getDoubles(view, KEY_STATE_ARRAY);
        if (list.size() != 2) {
            return newStateArray();
        }
        return new double[]{list.get(0), list.get(1)};
    }

    public static boolean readNbtBlown(CompoundTag view) {
        return NbtAccess.getBoolean(view, KEY_BLOWN, false);
    }
}
