package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class BatteryElement implements ElectricalElement {
        public static final int STATE_SOC = 0;
        public static final int STATE_TEMP = 1;
        public static final int STATE_HEALTH = 2;

        public static final String KEY_STATE_ARRAY = "stateArray";
        public static final String KEY_BMS_OPEN = "bmsOpen";
    public static final int[][] TERMINAL_OFFSETS = {{0, 0, -1}, {0, 0, 1}};

    /** FACING-relative: {@code [FRONT (-), BACK (+)]}; null facing degrades to NORTH. */
    public static BlockPos[] resolveTerminals(BlockPos pos, Direction facing) {
        Direction f = facing != null ? facing : Direction.NORTH;
        return new BlockPos[]{pos.relative(f), pos.relative(f.getOpposite())};
    }
    public static final double MIN_PACK_RESISTANCE_OHM = 1e-4;
    public static final double BMS_OVERTEMP_OPEN_C = 60.0;
    /** Reclose threshold below the trip point (hysteresis against chatter). */
    public static final double BMS_OVERTEMP_CLOSE_C = 55.0;
    public static final double BMS_RECOVERY_HYST_V_PER_CELL = 0.05;
    public static final double BMS_OPEN_RESISTANCE_OHM = 1.0e6;
    public static final double HEALTH_DECAY_K = 1e-9;
    /** Current that may pass a full pack, as a share of its capacity per hour. */
    public static final double BALANCE_C_RATE = 0.1;
    /** Rise over the full voltage at which that current flows. */
    private static final double BALANCE_KNEE = 0.01;
    /** Above it the current hardly rises any more. */
    private static final double BALANCE_LIMIT_OHM = 1.0e3;
    public static final int TELE_V = 0;
    public static final int TELE_I = 1;

    private final BatteryChemistry chemistry;
    private final int seriesCount;
    private final int parallelCount;
    private final BooleanSupplier bmsOpen;
    private final double[] telemetryCell;
    private double ambientC = GridConstants.AMBIENT_C;
    /** Waveform of the last stamp; the kernel always stamps before it integrates. */
    private boolean alternating;

    public BatteryElement(BatteryChemistry chemistry, int seriesCount, int parallelCount,
                          BooleanSupplier bmsOpen, double[] telemetryCell) {
        this.chemistry = Objects.requireNonNull(chemistry, "chemistry");
        this.seriesCount = Math.max(1, seriesCount);
        this.parallelCount = Math.max(1, parallelCount);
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
        double soc = clamp01(state[STATE_SOC]);
        double r = bmsOpen.getAsBoolean() ? BMS_OPEN_RESISTANCE_OHM
            : packResistance(chemistry, seriesCount, parallelCount, soc, state[STATE_TEMP], state[STATE_HEALTH]);
        stampPack(y, in, terminals, v, chemistry, seriesCount, parallelCount, state[STATE_SOC], state[STATE_TEMP], r, alternating);
    }

    /**
     * Pack behind resistance {@code r}. South-positive source polarity: terminals[1] is positive,
     * so It[0] > 0 on discharge.
     *
     * <p>Current flows out below the resting voltage and in above the charging voltage; between
     * the two the pack idles. The BMS leads at most a tenth of the capacity per hour past a full pack, which
     * evens out packs in series. It stops charge into a freezing pack and into primary cells, and discharge of an empty or frozen one. On AC the EMF averages out and only the resistance is left.</p>
     */
    static void stampPack(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                          BatteryChemistry chemistry, int series, int parallel, double soc, double tempC, double r,
                          boolean alternating) {
        double ohms = Math.max(MIN_PACK_RESISTANCE_OHM, r);
        if (alternating) {
            Stamps.admittance(y, terminals[1], terminals[0], new Complex(1.0 / ohms, 0.0));
            return;
        }
        double emf = packEmf(chemistry, series, soc);
        double across = v[terminals[1]].re - v[terminals[0]].re;
        double chargeEmf = series * chemistry.chargeVoltageAt(soc);
        if (across > chargeEmf && acceptsCharge(chemistry, soc, tempC)) {
            emf = chargeEmf;
        } else if (across > chargeEmf && acceptsCharge(chemistry, 0.0, tempC)) {
            // Full: a little current goes past the cells as heat, so the others of a string still fill.
            double amps = BALANCE_C_RATE * chemistry.getCapacityAmpHours() * Math.max(1, parallel);
            double knee = BALANCE_KNEE * chargeEmf;
            boolean limited = across > chargeEmf + knee;
            emf = limited ? chargeEmf + knee - amps * BALANCE_LIMIT_OHM : chargeEmf;
            ohms = limited ? BALANCE_LIMIT_OHM : knee / amps;
        } else if (across > emf || soc <= 0.0 || chemistry.isFrozenAt(tempC)) {
            ohms = BMS_OPEN_RESISTANCE_OHM;
        }
        Stamps.thevenin(y, in, terminals[1], terminals[0],
            new Complex(1.0 / ohms, 0.0), new Complex(emf, 0.0));
    }

    /** Why a pack gives or takes nothing at this terminal voltage. */
    public static DeviceFault fault(BatteryChemistry chemistry, int series, double soc, double tempC, double volts) {
        if (soc <= 0.0) {
            return DeviceFault.EMPTY;
        }
        boolean refusesCharge = chemistry.isRechargeable() && soc < 1.0 && tempC < chemistry.getMinChargeTempCelsius()
            && volts > series * chemistry.chargeVoltageAt(soc);
        return refusesCharge || chemistry.isFrozenAt(tempC) ? DeviceFault.TOO_COLD : DeviceFault.NONE;
    }

    /** Whether the BMS keeps the charge switch closed. */
    public static boolean acceptsCharge(BatteryChemistry chemistry, double soc, double tempC) {
        return chemistry.isRechargeable() && soc < 1.0 && tempC >= chemistry.getMinChargeTempCelsius();
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        packDerivatives(dxdt, state, vt, it, telemetryCell, chemistry, seriesCount, parallelCount, alternating, ambientC);
    }

    /** Charge, heat and wear rates of a pack; also caches its terminal voltage and current. */
    static void packDerivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it, double[] telemetryCell,
                                BatteryChemistry chemistry, int series, int parallel, boolean alternating,
                                double ambientC) {
        double intoNeg = 0.0;
        double imag = 0.0;
        if (it.length > 0 && it[0] != null) {
            intoNeg = it[0].re;
            imag = it[0].magnitude();
        }
        double terminalV = 0.0;
        if (vt.length > 1 && vt[0] != null && vt[1] != null) {
            terminalV = vt[1].re - vt[0].re;
        }
        telemetryCell[TELE_V] = terminalV;
        telemetryCell[TELE_I] = intoNeg;

        double health = clamp01(state[STATE_HEALTH]);
        // A worn pack holds less charge; alternating current moves none on balance.
        double q = Math.max(1.0, packCapacityCoulombs(chemistry, parallel) * Math.max(0.1, health));
        double socRate = alternating ? 0.0 : -intoNeg / q;
        if (socRate > 0.0) {
            socRate *= chemistry.getChargeEfficiency();
        }
        boolean past = socRate > 0.0 && state[STATE_SOC] >= 1.0;
        if (past) {
            socRate = 0.0;
        }
        socRate *= GridConstants.STORAGE_TIME_SCALE;
        dxdt[STATE_SOC] = socRate;

        double r = Math.max(MIN_PACK_RESISTANCE_OHM,
            packResistance(chemistry, series, parallel, state[STATE_SOC], state[STATE_TEMP], health));
        // What goes past a full pack all turns into heat.
        double heatingW = imag * (past ? Math.abs(terminalV) : imag * r);
        if (socRate > 0.0) {
            // What the charger pushes above the resting voltage is not stored.
            heatingW += imag * series
                * (chemistry.chargeVoltageAt(state[STATE_SOC]) - chemistry.restVoltageAt(state[STATE_SOC]));
        }
        int cells = Math.max(1, series) * Math.max(1, parallel);
        double hCell = Math.max(0.05, chemistry.getCapacityAmpHours() * 0.02);
        double coolingW = hCell * cells * (state[STATE_TEMP] - ambientC);
        double cellMass = chemistry.getCapacityAmpHours() <= 5.0 ? 40.0
            : chemistry.getCapacityAmpHours() * 20.0;
        dxdt[STATE_TEMP] = (heatingW - coolingW) / Math.max(10.0, cellMass * cells);

        boolean overcurrent = imag > maxDischargeAmps(chemistry, parallel);
        boolean overtemp = state[STATE_TEMP] > BMS_OVERTEMP_OPEN_C;
        dxdt[STATE_HEALTH] = -Math.abs(socRate) * BatterySimulation.getWearPerCharge(chemistry)
            - ((overcurrent || overtemp) ? HEALTH_DECAY_K * imag : 0.0);
    }

    /** Pack open-circuit EMF: {@code series * OCV(chemistry, soc)}. */
    public static double packEmf(BatteryChemistry chemistry, int series, double soc) {
        return Math.max(1, series) * BatterySimulation.getOpenCircuitVoltage(chemistry, clamp01(soc));
    }

    /** Pack series resistance: {@code cellR * series / parallel}. */
    public static double packResistance(BatteryChemistry chemistry, int series, int parallel,
                                        double soc, double tempC, double health) {
        double cellR = BatterySimulation.getInternalResistance(
            chemistry, clamp01(soc), tempC, Math.max(0.1, Math.min(1.0, health)));
        return (cellR * Math.max(1, series)) / (double) Math.max(1, parallel);
    }

    /** Pack charge capacity in coulombs. */
    public static double packCapacityCoulombs(BatteryChemistry chemistry, int parallel) {
        return chemistry.getCapacityAmpHours() * Math.max(1, parallel) * 3600.0;
    }

    /** Constant-voltage setpoint of a charger: at it the current tapers to zero as the pack fills. */
    public static double packFullVoltage(BatteryChemistry chemistry, int series) {
        return Math.max(1, series) * chemistry.getFullChargeVoltage();
    }

    /** Holding voltage of a full pack: above rest, so the bus feeds the loads, below charging. */
    public static double packFloatVoltage(BatteryChemistry chemistry, int series) {
        return Math.max(1, series) * (chemistry.getFullChargeVoltage() + chemistry.getFullRestVoltage()) / 2.0;
    }

    /** Pack undervoltage trip threshold. */
    public static double packMinVoltage(BatteryChemistry chemistry, int series) {
        return Math.max(1, series) * chemistry.getCutoffVoltage();
    }

    /** Pack surge ceiling. */
    public static double packMaxVoltage(BatteryChemistry chemistry, int series) {
        return Math.max(1, series) * chemistry.getFullChargeVoltage() * 1.05;
    }

    /** Pack overcurrent threshold. */
    public static double maxDischargeAmps(BatteryChemistry chemistry, int parallel) {
        return Math.max(1, parallel) * chemistry.getMaxDischargeCurrentAmps();
    }

    /** Discrete BMS transition: opens below cutoff or overtemp, recloses with hysteresis. */
    public static boolean bmsNext(boolean open, double terminalV, double tempC,
                                  double minPackV, int series) {
        if (open) {
            double recoverV = minPackV + Math.max(1, series) * BMS_RECOVERY_HYST_V_PER_CELL;
            return !(terminalV > recoverV && tempC < BMS_OVERTEMP_CLOSE_C);
        }
        return terminalV < minPackV || tempC > BMS_OVERTEMP_OPEN_C;
    }

    public static boolean isActiveSource(boolean bmsOpen) {
        return !bmsOpen;
    }

    public static double[] newStateArray() {
        return new double[]{1.0, GridConstants.AMBIENT_C, 1.0};
    }

    public static double[] snapshotState(double[] live) {
        Objects.requireNonNull(live, "live");
        return live.clone();
    }

    public static void assignState(double[] dst, double[] src) {
        if (dst == null || dst.length != 3 || src == null || src.length != 3) {
            throw new IllegalArgumentException(
                "BatteryBlockEntity holds 3 states, got dst="
                    + (dst == null ? "null" : dst.length) + " src=" + (src == null ? "null" : src.length));
        }
        dst[STATE_SOC] = clamp01(src[STATE_SOC]);
        dst[STATE_TEMP] = src[STATE_TEMP];
        dst[STATE_HEALTH] = clamp01(src[STATE_HEALTH]);
    }

    public static void writeNbt(CompoundTag view, double soc, double tempC, double health,
                                boolean bmsOpen) {
        List<Double> boxed = new ArrayList<>(3);
        boxed.add(soc);
        boxed.add(tempC);
        boxed.add(health);
        NbtAccess.putDoubles(view, KEY_STATE_ARRAY, boxed);
        view.putBoolean(KEY_BMS_OPEN, bmsOpen);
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

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
