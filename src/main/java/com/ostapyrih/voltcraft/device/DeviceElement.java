package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import java.util.ArrayList;
import java.util.List;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import org.jetbrains.annotations.Nullable;

/**
 * Solver side of a device from the public API. An input is a plain resistance during one solve and is
 * adjusted between ticks to hold its power or current. So it works on AC and DC alike, cannot push the
 * solver onto the collapsed branch of {@code P = V * I}, and settles in a few ticks.
 */
final class DeviceElement implements ElectricalElement {
    /** Below this a wire counts as dead. */
    static final double DEAD_VOLTS = 0.5;
    static final double SURGE_MARGIN = 1.3;
    /** Electronics wait this long after a brownout before they load the line again. */
    static final int RESTART_TICKS = 20;
    private static final double STARTING_DIP = 0.7;
    private static final double MIN_LOAD_OHMS = 1e-3;
    private static final double METERING_SIEMENS = 1.0e-6;
    private static final double BLOCKED_OHMS = 1.0e6;
    /** Keeps an unloaded bus solvable while the source works as a current source. */
    private static final double LIMITED_SHUNT_OHMS = 1.0e3;

    @Nullable
    private final InputSpec input;
    @Nullable
    private final OutputSpec output;

    /** A USB device takes less when its supply sags, waits, and then tries for more again. */
    private static final double SAG_MARGIN = 1.03;
    private static final double BACK_OFF = 0.95;
    private static final double TRY_MORE = 1.002;
    private static final int SETTLE_TICKS = 200;
    private static final double LEAST_WATTS = 0.05;

    private double conductance;
    /** What the supply turned out to give; infinite while it gives everything. */
    private double suppliedWatts = Double.POSITIVE_INFINITY;
    private double healthyVolts;
    private int settleTicks;
    private boolean sagged;
    private int restartTicks;
    private boolean surged;
    /** How long the load has been running; a motor starts from standstill. */
    private double runningSeconds;
    private double emf;
    private double limitAmps;
    private double phase;

    PortState in = PortState.dead(1);
    PortState out = PortState.dead(1);
    double inputHz;

    DeviceElement(@Nullable InputSpec input, @Nullable OutputSpec output) {
        this.input = input;
        this.output = output;
    }

    @Override
    public int terminalCount() {
        return 2 * (inputPairs() + outputPairs());
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public boolean requiresReturnPath() {
        return input != null;
    }

    @Override
    public void setOutputPhase(double radians) {
        this.phase = radians;
    }

    @Override
    public int inputPairs() {
        return input != null ? 1 + input.moreLines().size() : 0;
    }

    private int outputPairs() {
        return output != null ? 1 + output.moreLines().size() : 0;
    }

    /** Status of the input by the last solve; also moves the brownout timer and the surge latch. */
    PortStatus nextInputStatus() {
        boolean electronic = input.load() != InputSpec.Load.RESISTANCE;
        double volts = in.highest();
        if (volts > SURGE_MARGIN * input.maxVolts() && electronic) {
            surged = true;
        }
        if (surged) {
            return PortStatus.SURGE;
        }
        if (volts < DEAD_VOLTS) {
            restartTicks = 0;
            suppliedWatts = Double.POSITIVE_INFINITY;
            return PortStatus.NO_POWER;
        }
        if (!input.current().accepts(inputHz)) {
            return PortStatus.WRONG_CURRENT;
        }
        if (in.volts() < 0.0 && electronic) {
            return PortStatus.REVERSED;
        }
        if (volts > SURGE_MARGIN * input.maxVolts()) {
            return PortStatus.SURGE;
        }
        if (adaptsToSupply() && ridesOutSag(volts)) {
            return PortStatus.NOMINAL;
        }
        // Motors ride through the dip they cause themselves.
        boolean isStarting = runningSeconds > 0.0 && runningSeconds < input.starting().seconds();
        if (in.lowest() < Math.max(DEAD_VOLTS, (isStarting ? STARTING_DIP : 1.0) * input.minVolts())) {
            restartTicks = RESTART_TICKS;
            return PortStatus.BROWNOUT;
        }
        if (electronic && restartTicks > 0) {
            restartTicks--;
            return PortStatus.BROWNOUT;
        }
        return volts > input.maxVolts() ? PortStatus.OVERVOLTAGE : PortStatus.NOMINAL;
    }

    private boolean adaptsToSupply() {
        return input.load() == InputSpec.Load.POWER && (input.plugType() == PlugType.USB || input.plugType() == PlugType.USB_C);
    }

    /** Notes a sag of the supply. True for the one tick its own capacitors bridge. */
    private boolean ridesOutSag(double volts) {
        boolean before = sagged;
        sagged = volts < SAG_MARGIN * input.minVolts() && conductance > 0.0 && suppliedWatts > LEAST_WATTS;
        if (sagged) {
            suppliedWatts = BACK_OFF * Math.min(suppliedWatts, in.amps() * SAG_MARGIN * input.minVolts());
            settleTicks = SETTLE_TICKS;
        } else {
            healthyVolts = volts;
        }
        return sagged && !before && healthyVolts > input.minVolts();
    }

    /** Status of one line of a connected three-phase input. */
    PortStatus lineStatus(double volts) {
        double size = Math.abs(volts);
        return size < DEAD_VOLTS ? PortStatus.NO_POWER : size < input.minVolts() ? PortStatus.BROWNOUT
            : size > SURGE_MARGIN * input.maxVolts() ? PortStatus.SURGE
            : size > input.maxVolts() ? PortStatus.OVERVOLTAGE : PortStatus.NOMINAL;
    }

    /** Sets the load for the coming solve. */
    void stageInput(PortStatus status) {
        double demand = input.demand().getAsDouble();
        double volts = Math.abs(in.volts());
        boolean connected = input.load() == InputSpec.Load.RESISTANCE || status.isPowered();
        if (!connected || !Double.isFinite(demand) || demand <= 0.0) {
            conductance = 0.0;
            runningSeconds = 0.0;
            return;
        }
        if (volts < DEAD_VOLTS) {
            runningSeconds = 0.0;
        }
        if (adaptsToSupply()) {
            if (settleTicks > 0) {
                settleTicks--;
            } else if (suppliedWatts < demand) {
                suppliedWatts *= TRY_MORE;
            }
            demand = Math.min(demand, suppliedWatts);
            volts = sagged ? Math.max(volts, healthyVolts) : volts;
        }
        double starting = input.starting().at(runningSeconds);
        runningSeconds += GridConstants.DT;
        conductance = Math.min(1.0 / MIN_LOAD_OHMS, starting / inputPairs() * switch (input.load()) {
            case RESISTANCE -> demand / (input.nominalVolts() * input.nominalVolts());
            case POWER -> demand / (volts * volts);
            case CURRENT -> demand / volts;
        });
    }

    void stageOutput(boolean connected) {
        double volts = output.volts().getAsDouble();
        double limit = output.maxAmps().getAsDouble();
        emf = connected && Double.isFinite(volts) && limit > 0.0 ? Math.max(0.0, volts) : 0.0;
        limitAmps = limit;
    }

    double emf() {
        return emf;
    }

    boolean overloaded() {
        return emf > 0.0 && out.amps() >= 0.999 * limitAmps;
    }

    boolean isSurged() {
        return surged;
    }

    void setSurged(boolean surged) {
        this.surged = surged;
    }

    /** Forgets what was measured; a device outside the grid has no voltage. */
    void clear() {
        in = PortState.dead(1);
        out = PortState.dead(1);
        inputHz = 0.0;
        conductance = emf = 0.0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        if (input != null) {
            inputHz = omega / (2.0 * Math.PI);
            // Three lines meet in a star point that floats when the neutral is open; metering holds it in place.
            double conductance = Math.max(this.conductance, inputPairs() > 1 ? METERING_SIEMENS : 0.0);
            if (conductance > 0.0) {
                for (int pair = 0; pair < inputPairs(); pair++) {
                    Stamps.admittance(y, terminals[2 * pair], terminals[2 * pair + 1], new Complex(conductance, 0.0));
                }
            }
        }
        if (output != null && emf > 0.0) {
            for (int line = 0; line < outputPairs(); line++) {
                int plus = terminals[2 * (inputPairs() + line)];
                int minus = terminals[2 * (inputPairs() + line) + 1];
                stampOutput(y, in, plus, minus, v[plus].sub(v[minus]), phaseOf(line));
            }
        }
    }

    private void stampOutput(Complex[][] y, Complex[] in, int plus, int minus, Complex across, double angle) {
        Complex source = Complex.polar(emf, angle);
        Complex drive = source.sub(across);
        double forward = inPhase(drive, angle);
        if (output.frequencyHz() == 0.0 && forward < 0.0) {
            Stamps.thevenin(y, in, plus, minus, new Complex(1.0 / BLOCKED_OHMS, 0.0), source);
        } else if (across.magnitude() > 0.0 && forward > 0.0 && drive.magnitude() / output.ohms() > limitAmps) {
            // At its limit it is a current source: the bus sags to limit * load. Exactly 0 V is the cold start.
            Complex current = drive.mul(new Complex(limitAmps / drive.magnitude(), 0.0));
            Stamps.thevenin(y, in, plus, minus, new Complex(1.0 / LIMITED_SHUNT_OHMS, 0.0),
                across.add(current.mul(new Complex(LIMITED_SHUNT_OHMS, 0.0))));
        } else {
            Stamps.thevenin(y, in, plus, minus, new Complex(1.0 / output.ohms(), 0.0), source);
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        if (input != null) {
            in = measure(0, inputPairs(), vt, it, (line, across) -> inputHz > 0.0 ? across.magnitude() : across.re, 1.0);
        }
        if (output != null) {
            out = measure(inputPairs(), outputPairs(), vt, it, (line, across) -> inPhase(across, phaseOf(line)), -1.0);
        }
    }

    private interface Voltmeter {
        double read(int line, Complex across);
    }

    private static PortState measure(int first, int count, Complex[] vt, Complex[] it, Voltmeter volts, double sign) {
        List<PortState.Line> lines = new ArrayList<>(count);
        Complex[] all = new Complex[count];
        for (int line = 0; line < count; line++) {
            int t = 2 * (first + line);
            Complex across = vt[t].sub(vt[t + 1]);
            all[line] = across;
            lines.add(new PortState.Line(volts.read(line, across), it[t].magnitude(),
                Math.max(0.0, sign * (across.re * it[t].re + across.im * it[t].im))));
        }
        return PortState.of(lines, all);
    }

    private double phaseOf(int line) {
        return phase + (outputPairs() > 1 ? KernelAttachedBlock.THREE_PHASE[line] : 0.0);
    }

    private static double inPhase(Complex value, double angle) {
        return value.mul(Complex.polar(1.0, -angle)).re;
    }
}
