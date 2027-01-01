package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.simulation.electrical.TransformerElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Transformer with a 230 V winding at the back and a 24 V one in front. Whichever side has voltage feeds the other.
 * It has no protection but a thermal cut-out, and a short burns it.
 */
public class TransformerBlockEntity extends AbstractPowerConverterBlockEntity implements LoopingDevice {
    private static final int HIGH = 0;
    private static final int LOW = 1;
    private static final double MIN_HUM_VOLTS = 5.0;
    /** The direction only turns over for more than this, so that it does not flicker without a load. */
    private static final double TURN_WATTS = 5.0;
    /** Full load warms it by this much, as the insulation of a small one allows. */
    private static final double RATED_RISE_C = 60.0;
    private static final double HEAT_CAPACITY = 0.25 * TransformerElement.RATED_VA;

    private final TransformerElement element = new TransformerElement();
    /** Whether the 24 V side takes the power. */
    private boolean fedFromLow;
    private int shortTicks;

    public TransformerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.TRANSFORMER_BLOCK_ENTITY, pos, state);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public boolean isTransformer() {
        return true;
    }

    /** The feeding side is the input. */
    @Override
    protected Direction screwSide(int first, Direction otherwise) {
        return super.screwSide(fedFromLow ? 2 - first : first, otherwise);
    }

    public boolean isFedFromLow() {
        return fedFromLow;
    }

    /** RMS voltage on the 230 V winding. */
    public double highVolts() {
        return element.volts(HIGH);
    }

    /** RMS voltage on the 24 V winding. */
    public double lowVolts() {
        return element.volts(LOW);
    }

    public double lossWatts() {
        return Math.max(0.0, element.watts(HIGH) + element.watts(LOW));
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        inputWaveform = island != null ? island.inputWaveform(worldPosition) : Waveform.DC;
        inputFrequencyHz = island != null ? island.inputFrequencyHz(worldPosition) : 0.0;
        boolean live = inputFrequencyHz > 0.0 && !tripped;
        boolean turned = element.watts(fedFromLow ? HIGH : LOW) > element.watts(fedFromLow ? LOW : HIGH) + TURN_WATTS;
        if (live && turned) {
            fedFromLow = !fedFromLow;
            setChanged();
        }
        int in = fedFromLow ? LOW : HIGH;
        int out = 1 - in;
        inputVoltage = element.volts(in);
        inputCurrentAmps = live ? element.amps(in) : 0.0;
        inputPowerWatts = live ? Math.max(0.0, element.watts(in)) : 0.0;
        actualOutputVoltage = element.volts(out);
        outputVoltageEmf = actualOutputVoltage;
        outputCurrentAmps = live ? element.amps(out) : 0.0;
        outputPowerWatts = live ? Math.max(0.0, -element.watts(out)) : 0.0;
        warm(live ? lossWatts() : 0.0, island != null ? island.ambientC(worldPosition) : GridConstants.AMBIENT_C);
        watchForShort(world, live);
        if (!tripped && temperatureCelsius >= ConverterElement.THERMAL_TRIP_C) {
            tripped = true;
            setChanged();
            if (shorted) {
                ShortCircuitEffects.burnOut(world, this);
            }
        }
        element.stage(tripped, inputWaveform.distortion());
        reportedState = element.isSaturated() ? ElectricalState.SURGE
            : live && inputVoltage > MIN_HUM_VOLTS ? ElectricalState.NOMINAL : ElectricalState.OFF;
        updateLoop();
    }

    private void warm(double watts, double ambientC) {
        double cooling = TransformerElement.ratedLossWatts() / RATED_RISE_C * (temperatureCelsius - ambientC);
        temperatureCelsius += (watts - cooling) / HEAT_CAPACITY * GridConstants.DT;
    }

    private void watchForShort(ServerLevel world, boolean live) {
        boolean now = live && ShortCircuit.across(actualOutputVoltage, outputCurrentAmps, getNominalOutputVoltage(), getMaxOutputCurrent());
        if (now && shortTicks++ == 0) {
            ShortCircuitEffects.spark(world, worldPosition);
        } else if (!now) {
            shortTicks = 0;
        }
        shorted = now || shorted && tripped;
    }

    @Override
    public Loop loop() {
        return Loop.TRANSFORMER;
    }

    /** The core hums as soon as it has voltage, with or without a load. */
    @Override
    protected int workingLoopLevel() {
        return getInputVoltage() > MIN_HUM_VOLTS && inputFrequencyHz > 0.0 && !tripped ? LoopingDevice.level(loadShare()) : 0;
    }

    @Override
    public boolean isPairOpen(int first) {
        return tripped;
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (shorted) {
            return DeviceFault.SHORT_CIRCUIT;
        }
        if (tripped) {
            return DeviceFault.TRIPPED;
        }
        if (element.isSaturated()) {
            return DeviceFault.OVERVOLTAGE;
        }
        // Without voltage the meter says so itself.
        return volts > 1.0 && frequencyHz <= 0.001 ? DeviceFault.WRONG_CURRENT : DeviceFault.NONE;
    }

    /** The side that gives is the source of its line, and its neutral is tied to the case. */
    @Override
    public int bondedTerminal() {
        return fedFromLow ? 1 : 3;
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return frequencyHz > 0.001; // Magnetic induction requires alternating current (AC)
    }

    @Override
    public boolean isActiveSource() {
        return false;
    }

    @Override
    public double outputPhaseRadians() {
        return element.phaseRadians(fedFromLow ? HIGH : LOW);
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        return 0.0;
    }

    @Override
    public double getOutputFrequency() {
        return inputFrequencyHz;
    }

    @Override
    public int getTypeKind() {
        return ConverterElement.TYPE_KIND_TRANSFORMER;
    }

    @Override
    public Direction getInputPortDirection() {
        return fedFromLow ? super.getOutputPortDirection() : super.getInputPortDirection();
    }

    @Override
    public Direction getOutputPortDirection() {
        return fedFromLow ? super.getInputPortDirection() : super.getOutputPortDirection();
    }

    /** Share of the power taken that comes out again; 0 without a load. */
    @Override
    public double getEfficiency() {
        return inputPowerWatts > 0.0 ? Math.min(1.0, outputPowerWatts / inputPowerWatts) : 0.0;
    }

    /** A transformer passes the shape on: it cannot clean up a square wave. */
    @Override
    public Waveform outputWaveform() {
        return inputWaveform;
    }

    @Override
    public double getMinInputVoltage() {
        return 0.0;
    }

    @Override
    public double getMaxInputVoltage() {
        return fedFromLow ? TransformerElement.LOW_VOLTS : TransformerElement.HIGH_VOLTS;
    }

    @Override
    public double getMaxOutputCurrent() {
        return TransformerElement.RATED_VA / getNominalOutputVoltage();
    }

    @Override
    public double getNominalOutputVoltage() {
        return fedFromLow ? TransformerElement.HIGH_VOLTS : TransformerElement.LOW_VOLTS;
    }

    @Override
    public boolean isGridTie() {
        return false;
    }

    @Override
    public double getTotalHarmonicDistortion() {
        return inputWaveform.distortion() * 100.0;
    }

    @Override
    protected double computeOutputVoltage(double inputVoltage) {
        return actualOutputVoltage;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.LIVE, TerminalRole.NEUTRAL, TerminalRole.LIVE, TerminalRole.NEUTRAL};
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        fedFromLow = view.getBoolean("fed_from_low");
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        view.putBoolean("fed_from_low", fedFromLow);
    }
}
