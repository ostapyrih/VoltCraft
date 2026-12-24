package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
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
    private static final double BLOCKED_OHMS = 1.0e6;
    /** Keeps an unloaded bus solvable while the source works as a current source. */
    private static final double LIMITED_SHUNT_OHMS = 1.0e3;

    @Nullable
    private final InputSpec input;
    @Nullable
    private final OutputSpec output;

    private double conductance;
    private int restartTicks;
    private boolean surged;
    /** How long the load has been running; a motor starts from standstill. */
    private double runningSeconds;
    private double emf;
    private double limitAmps;
    private double phase;

    double inputVolts;
    double inputAmps;
    double inputWatts;
    double inputHz;
    double outputVolts;
    double outputAmps;
    double outputWatts;

    DeviceElement(@Nullable InputSpec input, @Nullable OutputSpec output) {
        this.input = input;
        this.output = output;
    }

    @Override
    public int terminalCount() {
        return input != null && output != null ? 4 : 2;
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

    private int outputTerminal() {
        return input != null ? 2 : 0;
    }

    /** Status of the input by the last solve; also moves the brownout timer and the surge latch. */
    PortStatus nextInputStatus() {
        boolean electronic = input.load() != InputSpec.Load.RESISTANCE;
        double volts = Math.abs(inputVolts);
        if (volts > SURGE_MARGIN * input.maxVolts() && electronic) {
            surged = true;
        }
        if (surged) {
            return PortStatus.SURGE;
        }
        if (volts < DEAD_VOLTS) {
            restartTicks = 0;
            return PortStatus.NO_POWER;
        }
        if (!input.current().accepts(inputHz)) {
            return PortStatus.WRONG_CURRENT;
        }
        if (inputVolts < 0.0 && electronic) {
            return PortStatus.REVERSED;
        }
        if (volts > SURGE_MARGIN * input.maxVolts()) {
            return PortStatus.SURGE;
        }
        // Motors ride through the dip they cause themselves.
        boolean isStarting = runningSeconds > 0.0 && runningSeconds < input.starting().seconds();
        if (volts < (isStarting ? STARTING_DIP : 1.0) * input.minVolts()) {
            restartTicks = RESTART_TICKS;
            return PortStatus.BROWNOUT;
        }
        if (electronic && restartTicks > 0) {
            restartTicks--;
            return PortStatus.BROWNOUT;
        }
        return volts > input.maxVolts() ? PortStatus.OVERVOLTAGE : PortStatus.NOMINAL;
    }

    /** Sets the load for the coming solve. */
    void stageInput(PortStatus status) {
        double demand = input.demand().getAsDouble();
        double volts = Math.abs(inputVolts);
        boolean connected = input.load() == InputSpec.Load.RESISTANCE || status.isPowered();
        if (!connected || !Double.isFinite(demand) || demand <= 0.0) {
            conductance = 0.0;
            runningSeconds = 0.0;
            return;
        }
        if (volts < DEAD_VOLTS) {
            runningSeconds = 0.0;
        }
        double starting = input.starting().at(runningSeconds);
        runningSeconds += GridConstants.DT;
        conductance = Math.min(1.0 / MIN_LOAD_OHMS, starting * switch (input.load()) {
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
        return emf > 0.0 && outputAmps >= 0.999 * limitAmps;
    }

    boolean isSurged() {
        return surged;
    }

    void setSurged(boolean surged) {
        this.surged = surged;
    }

    /** Forgets what was measured; a device outside the grid has no voltage. */
    void clear() {
        inputVolts = inputAmps = inputWatts = inputHz = 0.0;
        outputVolts = outputAmps = outputWatts = 0.0;
        conductance = emf = 0.0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        if (input != null) {
            inputHz = omega / (2.0 * Math.PI);
            if (conductance > 0.0) {
                Stamps.admittance(y, terminals[0], terminals[1], new Complex(conductance, 0.0));
            }
        }
        if (output != null && emf > 0.0) {
            int plus = terminals[outputTerminal()];
            int minus = terminals[outputTerminal() + 1];
            stampOutput(y, in, plus, minus, v[plus].sub(v[minus]));
        }
    }

    private void stampOutput(Complex[][] y, Complex[] in, int plus, int minus, Complex across) {
        Complex source = Complex.polar(emf, phase);
        Complex drive = source.sub(across);
        double forward = inPhase(drive);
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
            Complex across = vt[0].sub(vt[1]);
            inputVolts = inputHz > 0.0 ? across.magnitude() : across.re;
            inputAmps = it[0].magnitude();
            inputWatts = Math.max(0.0, across.re * it[0].re + across.im * it[0].im);
        }
        if (output != null) {
            int first = outputTerminal();
            Complex across = vt[first].sub(vt[first + 1]);
            outputVolts = inPhase(across);
            outputAmps = it[first].magnitude();
            outputWatts = Math.max(0.0, -(across.re * it[first].re + across.im * it[first].im));
        }
    }

    private double inPhase(Complex value) {
        return value.mul(Complex.polar(1.0, -phase)).re;
    }
}
