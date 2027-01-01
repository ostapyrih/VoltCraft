package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class RackElement implements ElectricalElement {
        public static final String KEY_STATE_ARRAY = "stateArray";
        public static final String KEY_BMS_OPEN = "bmsOpen";
        public static final String KEY_WIRING_MODE = "wiring_mode";
    public static final int[][] TERMINAL_OFFSETS = {{0, 0, -1}, {0, 0, 1}};

    /** FACING-relative: {@code [FRONT (-), BACK (+)]}; null facing degrades to NORTH. */
    public static BlockPos[] resolveTerminals(BlockPos pos, Direction facing) {
        Direction f = facing != null ? facing : Direction.NORTH;
        return new BlockPos[]{pos.relative(f), pos.relative(f.getOpposite())};
    }
    public static final BatteryChemistry DEFAULT_CHEMISTRY = BatteryChemistry.LI_ION_18650;
    public static final String WIRING_SERIES = "SERIES";
    public static final String WIRING_PARALLEL = "PARALLEL";

    private final IntSupplier cellCount;
    private final BooleanSupplier seriesMode;
    private final BooleanSupplier bmsOpen;
    private final Supplier<BatteryChemistry> chemistry;
    private final double[] telemetryCell;
    private double ambientC = GridConstants.AMBIENT_C;
    private boolean alternating;

    public RackElement(IntSupplier cellCount, BooleanSupplier seriesMode,
                       BooleanSupplier bmsOpen, double[] telemetryCell) {
        this(cellCount, seriesMode, bmsOpen, () -> DEFAULT_CHEMISTRY, telemetryCell);
    }

    public RackElement(IntSupplier cellCount, BooleanSupplier seriesMode, BooleanSupplier bmsOpen,
                       Supplier<BatteryChemistry> chemistry, double[] telemetryCell) {
        this.chemistry = Objects.requireNonNull(chemistry, "chemistry");
        this.cellCount = Objects.requireNonNull(cellCount, "cellCount");
        this.seriesMode = Objects.requireNonNull(seriesMode, "seriesMode");
        this.bmsOpen = Objects.requireNonNull(bmsOpen, "bmsOpen");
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
        return 3;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                      double[] state, double omega) {
        alternating = omega != 0.0;
        if (bmsOpen.getAsBoolean() || Math.max(0, cellCount.getAsInt()) == 0) {
            return;
        }
        BatteryElement.stampPack(y, in, terminals, v, chemistry.get(), stagedSeries(), stagedParallel(),
            state[BatteryElement.STATE_SOC], state[BatteryElement.STATE_TEMP],
            BatteryElement.packResistance(chemistry.get(), stagedSeries(), stagedParallel(),
                state[BatteryElement.STATE_SOC], state[BatteryElement.STATE_TEMP],
                state[BatteryElement.STATE_HEALTH]), alternating);
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        BatteryElement.packDerivatives(dxdt, state, vt, it, telemetryCell, chemistry.get(),
            stagedSeries(), stagedParallel(), alternating, ambientC);
    }

    public int stagedSeries() {
        return seriesMode.getAsBoolean() ? Math.max(1, cellCount.getAsInt()) : 1;
    }

    public int stagedParallel() {
        return seriesMode.getAsBoolean() ? 1 : Math.max(1, cellCount.getAsInt());
    }

    public double stagedMinVoltage() {
        return BatteryElement.packMinVoltage(chemistry.get(), stagedSeries());
    }

    /** Open-circuit EMF of the staged pack at the given SoC (BMS depletion anchor). */
    public double stagedEmf(double soc) {
        return BatteryElement.packEmf(chemistry.get(), stagedSeries(),
            Math.max(0.0, Math.min(1.0, soc)));
    }

    public static boolean isActiveSource(boolean bmsOpen, int cellCount) {
        return !bmsOpen && cellCount > 0;
    }

    public static double[] newStateArray() {
        return new double[]{0.0, GridConstants.AMBIENT_C, 1.0};
    }

    public static void writeNbt(CompoundTag view, double soc, double tempC, double health,
                                boolean bmsOpen, boolean seriesMode) {
        List<Double> boxed = new ArrayList<>(3);
        boxed.add(soc);
        boxed.add(tempC);
        boxed.add(health);
        NbtAccess.putDoubles(view, KEY_STATE_ARRAY, boxed);
        view.putBoolean(KEY_BMS_OPEN, bmsOpen);
        view.putString(KEY_WIRING_MODE, seriesMode ? WIRING_SERIES : WIRING_PARALLEL);
    }

    public static double[] readNbtState(CompoundTag view) {
        List<Double> list = NbtAccess.getDoubles(view, KEY_STATE_ARRAY);
        if (list.size() != 3) {
            return newStateArray();
        }
        return new double[]{list.get(0), list.get(1), list.get(2)};
    }

    public static boolean readNbtBmsOpen(CompoundTag view) {
        return NbtAccess.getBoolean(view, KEY_BMS_OPEN, false);
    }

    public static boolean readNbtSeriesMode(CompoundTag view) {
        return !WIRING_PARALLEL.equals(NbtAccess.getString(view, KEY_WIRING_MODE, WIRING_SERIES));
    }
}
