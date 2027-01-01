package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

/**
 * Four-terminal kernel element: input pair draws staged demand, output pair sources
 * staged EMF. Holds no kernel state; telemetry is a write-only cache.
 */
public final class ConverterElement implements ElectricalElement {
    public static final double SOURCE_R_OHM = 0.05;
    public static final double BLOCKED_R_OHM = 1.0e6;
    public static final double IDLE_DRAW_WATTS = 2.0;
    public static final double CP_VMIN_VOLTS = 1.0;
    public static final double DEAD_RAIL_VOLTS = 1.0;
    public static final double MIN_EFFICIENCY = 0.1;
    public static final double OVERVOLTAGE_MARGIN = 1.3;
    /** UVLO trip margin: sustained operation below {@code 0.9 * minVin} latches a trip. */
    public static final double UVLO_TRIP_MARGIN = 0.9;
    public static final int UVLO_TRIP_TICKS = 6;
    public static final double THERMAL_TRIP_C = 125.0;

    public static final int TYPE_KIND_DC_DC = 0;
    public static final int TYPE_KIND_INVERTER = 1;
    public static final int TYPE_KIND_TRANSFORMER = 2;
    public static final int TYPE_KIND_RECTIFIER = 3;
    public static final int TYPE_KIND_EU = 4;

    public static final int TELE_P_OUT = 0;
    public static final int TELE_V_IN = 1;
    public static final int TELE_V_OUT = 2;
    public static final int TELE_I_OUT = 3;
    public static final int TELE_LEN = 4;

    public static final String KEY_STATE_ARRAY = "stateArray";
    public static final String KEY_TRIPPED = "tripped";

    private final BooleanSupplier tripped;
    private final DoubleSupplier inputDemandWatts;
    private final DoubleSupplier outputEmf;
    private final DoubleSupplier nominalInputVoltage;
    private final DoubleSupplier inputFloorVolts;
    private final double sourceROhm;
    private final boolean outputDiode;
    private final double[] telemetryCell;
    /** Angle of the output voltage; telemetry is measured along it. */
    private double phase;
    /** Waveform of the input at the last stamp; the kernel always stamps before it integrates. */
    private boolean alternatingInput;
    private double inputPhase;
    private double outputPhase;
    private double outputMagnitude;
    /** Series resistance while the output pushes a set current into a live line; NaN while it holds the voltage itself. */
    private double followOhms = Double.NaN;
    /** Resistance behind which a battery is charged. */
    public static final double CHARGE_R_OHM = 0.05;
    private double chargeEmf;
    private double chargeWatts;
    private double chargeAmps;
    private double ratedAmps;
    private double shortAmps = Double.POSITIVE_INFINITY;
    /** Lowered output voltage for the rest of this tick; NaN without a short. */
    private double shortEmf = Double.NaN;

    public ConverterElement(BooleanSupplier tripped, DoubleSupplier inputDemandWatts,
                            DoubleSupplier outputEmf, DoubleSupplier nominalInputVoltage,
                            double[] telemetryCell) {
        this(tripped, inputDemandWatts, outputEmf, nominalInputVoltage, SOURCE_R_OHM, telemetryCell);
    }

    public ConverterElement(BooleanSupplier tripped, DoubleSupplier inputDemandWatts,
                            DoubleSupplier outputEmf, DoubleSupplier nominalInputVoltage,
                            double sourceROhm, double[] telemetryCell) {
        this(tripped, inputDemandWatts, outputEmf, nominalInputVoltage, () -> CP_VMIN_VOLTS,
            sourceROhm, telemetryCell);
    }

    /**
     * @param inputFloorVolts DC input voltage below which the input stops drawing
     *        constant power and falls back to the resistor {@code R = vFloor^2 / P}
     *        (see {@link Stamps#constantPower}). A converter in under-voltage lockout
     *        does not draw its rated power, so a floor at its UVLO voltage keeps a weak
     *        source (a solar panel) off the collapsed low-voltage branch of P = V*I.
     *        Values below {@link #CP_VMIN_VOLTS} are raised to it.
     */
    public ConverterElement(BooleanSupplier tripped, DoubleSupplier inputDemandWatts,
                            DoubleSupplier outputEmf, DoubleSupplier nominalInputVoltage,
                            DoubleSupplier inputFloorVolts, double sourceROhm, double[] telemetryCell) {
        this(tripped, inputDemandWatts, outputEmf, nominalInputVoltage, inputFloorVolts,
            sourceROhm, false, telemetryCell);
    }

    /** @param outputDiode DC output only: a bus above the EMF is blocked instead of sunk into the output */
    public ConverterElement(BooleanSupplier tripped, DoubleSupplier inputDemandWatts,
                            DoubleSupplier outputEmf, DoubleSupplier nominalInputVoltage,
                            DoubleSupplier inputFloorVolts, double sourceROhm, boolean outputDiode,
                            double[] telemetryCell) {
        this.outputDiode = outputDiode;
        this.inputFloorVolts = Objects.requireNonNull(inputFloorVolts, "inputFloorVolts");
        this.tripped = Objects.requireNonNull(tripped, "tripped");
        this.inputDemandWatts = Objects.requireNonNull(inputDemandWatts, "inputDemandWatts");
        this.outputEmf = Objects.requireNonNull(outputEmf, "outputEmf");
        this.nominalInputVoltage = Objects.requireNonNull(nominalInputVoltage, "nominalInputVoltage");
        if (!Double.isFinite(sourceROhm) || sourceROhm == 0.0) {
            throw new IllegalArgumentException(
                "sourceROhm must be finite and nonzero (negative allowed for cable-compensated regulators): "
                    + sourceROhm);
        }
        this.sourceROhm = sourceROhm;
        if (telemetryCell.length < TELE_LEN) {
            throw new IllegalArgumentException("telemetryCell needs length >= " + TELE_LEN);
        }
        this.telemetryCell = telemetryCell;
    }

    /** Output Thevenin series resistance in ohms (CV regulation stiffness). */
    public double sourceResistance() {
        return sourceROhm;
    }

    @Override
    public void setOutputPhase(double radians) {
        this.phase = radians;
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v,
                      double[] state, double omega) {
        alternatingInput = omega != 0.0;
        if (chargeEmf > 0.0) {
            // Without a battery that answers, the rectifier blocks.
            boolean blocked = v[terminals[0]].re - v[terminals[1]].re > chargeEmf;
            Stamps.thevenin(y, in, terminals[0], terminals[1],
                new Complex(1.0 / (blocked ? BLOCKED_R_OHM : CHARGE_R_OHM), 0.0), new Complex(chargeEmf, 0.0));
            if (chargeWatts > 0.0 && outputMagnitude > 1.0) {
                Stamps.admittance(y, terminals[2], terminals[3],
                    new Complex(chargeWatts / (outputMagnitude * outputMagnitude), 0.0));
            }
            return;
        }
        if (tripped.getAsBoolean()) {
            return;
        }
        double demand = inputDemandWatts.getAsDouble();
        if (Double.isFinite(demand) && demand > 0.0) {
            if (omega == 0.0) {
                double floor = inputFloorVolts.getAsDouble();
                double vMin = Double.isFinite(floor) ? Math.max(CP_VMIN_VOLTS, floor) : CP_VMIN_VOLTS;
                Stamps.constantPower(y, in, terminals[0], terminals[1], v,
                    demand, vMin, 0.0);
            } else {
                // AC approximation: constant-power has no AC linearization, so the input
                // draws the same power resistively at nominal voltage (R = Vnom^2 / P).
                double vnom = nominalInputVoltage.getAsDouble();
                if (Double.isFinite(vnom) && vnom > 0.0) {
                    double r = (vnom * vnom) / demand;
                    if (Double.isFinite(r) && r > 0.0) {
                        Stamps.admittance(y, terminals[0], terminals[1],
                            new Complex(1.0 / r, 0.0));
                    }
                }
            }
        }
        double emf = Double.isNaN(shortEmf) ? outputEmf.getAsDouble() : shortEmf;
        if (Double.isFinite(emf) && emf > 0.0) {
            boolean blocked = outputDiode && v[terminals[2]].re - v[terminals[3]].re > emf;
            Stamps.thevenin(y, in, terminals[2], terminals[3],
                new Complex(1.0 / (blocked ? BLOCKED_R_OHM : Double.isNaN(followOhms) ? sourceROhm : followOhms), 0.0), Complex.polar(emf, phase));
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        double pOut = 0.0;
        double vIn = 0.0;
        double vOut = 0.0;
        double iOut = 0.0;
        if (vt != null && it != null) {
            if (vt.length > 3 && it.length > 3
                    && vt[2] != null && vt[3] != null && it[2] != null && it[3] != null) {
                // powerInto sign is positive on consumption; delivered power negates it.
                double consumed = vt[2].re * it[2].re + vt[2].im * it[2].im
                    + vt[3].re * it[3].re + vt[3].im * it[3].im;
                pOut = -consumed;
            }
            if (vt.length > 1 && vt[0] != null && vt[1] != null) {
                Complex across = vt[0].sub(vt[1]);
                // Alternating current has no polarity: either way round the full voltage counts.
                vIn = alternatingInput ? across.magnitude() : across.re;
                inputPhase = across.magnitude() > 0.0 ? across.phase() : 0.0;
            }
            if (vt.length > 3 && vt[2] != null && vt[3] != null) {
                Complex across = vt[2].sub(vt[3]);
                vOut = across.mul(Complex.polar(1.0, -phase)).re;
                outputMagnitude = across.magnitude();
                outputPhase = outputMagnitude > 0.0 ? across.phase() : 0.0;
            }
            if (it.length > 0 && it[0] != null) {
                chargeAmps = -it[0].re;
            }
            if (it.length > 2 && it[2] != null) {
                iOut = it[2].magnitude();
            }
        }
        telemetryCell[TELE_P_OUT] = pOut;
        telemetryCell[TELE_V_IN] = vIn;
        telemetryCell[TELE_V_OUT] = vOut;
        telemetryCell[TELE_I_OUT] = iOut;
    }

    /** Phase angle of the input voltage at the last solve; a transformer passes it on. */
    public double inputPhaseRadians() {
        return inputPhase;
    }

    /** Angle and size of the voltage on the output pair at the last solve, whoever makes it. */
    public double outputPhaseRadians() {
        return outputPhase;
    }

    public double outputMagnitude() {
        return outputMagnitude;
    }

    /**
     * Turns the device round: the output pair takes power from a live AC line, the input pair charges a battery.
     *
     * @param volts behind {@link #CHARGE_R_OHM} on the battery side; 0 to stop
     * @param watts taken from the line
     */
    public void setCharging(double volts, double watts) {
        chargeEmf = volts;
        chargeWatts = watts;
    }

    /** Current out of the input pair at the last solve; positive while it charges. */
    public double chargeAmps() {
        return chargeAmps;
    }

    public void setFollowOhms(double ohms) {
        this.followOhms = ohms;
    }

    /** @param multiple of {@code ratedAmps} the output can push into a short */
    public void setShortLimit(double ratedAmps, double multiple) {
        this.ratedAmps = ratedAmps;
        this.shortAmps = ratedAmps * multiple;
    }

    public void clearShortEmf() {
        shortEmf = Double.NaN;
    }

    /**
     * Lowers the output for this tick when it feeds a short beyond its limit. A short is a plain
     * resistance, so current follows voltage and one more solve is enough.
     *
     * @return whether the network has to be solved again
     */
    public boolean limitShort(Complex across, double amps) {
        double emf = Double.isNaN(shortEmf) ? outputEmf.getAsDouble() : shortEmf;
        if (!(amps > 1.001 * shortAmps) || !Double.isNaN(followOhms)
                || !ShortCircuit.across(across.magnitude(), amps, outputEmf.getAsDouble(), ratedAmps)) {
            return false;
        }
        shortEmf = emf * shortAmps / amps;
        return true;
    }

    public static boolean isActiveSource(boolean tripped, double stagedEmf) {
        return !tripped && stagedEmf > 0.0;
    }

    public static boolean isACOutput(int typeKind) {
        return typeKind == TYPE_KIND_INVERTER || typeKind == TYPE_KIND_TRANSFORMER;
    }

    /** Stages input demand as {@code delivered / efficiency + idle}; zero on dead/tripped rail. */
    public static double stageDemandWatts(double lastOutputPowerW, double efficiency,
                                          boolean tripped, double inputVoltageV) {
        if (tripped || !(inputVoltageV > DEAD_RAIL_VOLTS)) {
            return 0.0;
        }
        double delivered = Double.isFinite(lastOutputPowerW) ? Math.max(0.0, lastOutputPowerW) : 0.0;
        double eff = Double.isFinite(efficiency) ? efficiency : MIN_EFFICIENCY;
        eff = Math.max(MIN_EFFICIENCY, eff);
        return delivered / eff + IDLE_DRAW_WATTS;
    }

    /** Stages output EMF; held open when tripped, dead-railed, or above {@code 1.3 * maxVin}. */
    public static double stageEmf(double rawTargetV, boolean tripped,
                                  double inputVoltageV, double maxInputV) {
        if (tripped || !(inputVoltageV > DEAD_RAIL_VOLTS)) {
            return 0.0;
        }
        if (Double.isFinite(maxInputV) && Double.isFinite(inputVoltageV)
                && inputVoltageV > maxInputV * OVERVOLTAGE_MARGIN) {
            return 0.0;
        }
        if (!Double.isFinite(rawTargetV) || rawTargetV <= 0.0) {
            return 0.0;
        }
        return rawTargetV;
    }

    /** Latched trip OR: sticky once tripped, immediate on overtemperature. */
    public static boolean tripNext(boolean tripped, double temperatureC,
                                   boolean overloadNow, boolean islandNow, boolean uvloNow) {
        if (tripped) {
            return true;
        }
        if (temperatureC >= THERMAL_TRIP_C) {
            return true;
        }
        return overloadNow || islandNow || uvloNow;
    }

    /** Sustained-condition counter: increments while held, else resets. */
    public static int advanceCounter(int count, boolean condition) {
        return condition ? count + 1 : 0;
    }

    public static void resetTelemetry(double[] cell) {
        Objects.requireNonNull(cell, "cell");
        if (cell.length < TELE_LEN) {
            throw new IllegalArgumentException("telemetryCell needs length >= " + TELE_LEN);
        }
        for (int k = 0; k < TELE_LEN; k++) {
            cell[k] = 0.0;
        }
    }

    public static double[] newStateArray() {
        return new double[0];
    }

    public static double[] snapshotState(double[] live) {
        Objects.requireNonNull(live, "live");
        if (live.length != 0) {
            throw new IllegalArgumentException(
                "Converter holds 0 states, got " + live.length);
        }
        return live.clone();
    }

    public static void assignState(double[] dst, double[] src) {
        if (dst == null || dst.length != 0 || src == null || src.length != 0) {
            throw new IllegalArgumentException(
                "Converter holds 0 states, got dst="
                    + (dst == null ? "null" : dst.length) + " src=" + (src == null ? "null" : src.length));
        }
    }

    public static void writeNbt(CompoundTag view, boolean tripped) {
        NbtAccess.putDoubles(view, KEY_STATE_ARRAY, List.<Double>of());
        view.putBoolean(KEY_TRIPPED, tripped);
    }

    public static double[] readNbtState(CompoundTag view) {
        return newStateArray();
    }

    public static boolean readNbtBlown(CompoundTag view) {
        return NbtAccess.getBoolean(view, KEY_TRIPPED, false);
    }
}
