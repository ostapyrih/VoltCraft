package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.block.conversion.TransformerBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.conversion.TransformerType;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity for laminated-core AC transformers (Step-Down, Step-Up).
 */
public class TransformerBlockEntity extends AbstractPowerConverterBlockEntity implements LoopingDevice {

    private static final double MIN_HUM_VOLTS = 5.0;

    private final TransformerType transformerType;

    public TransformerBlockEntity(BlockPos pos, BlockState state, TransformerType transformerType) {
        super(VoltcraftBlockEntityTypes.TRANSFORMER_BLOCK_ENTITY, pos, state);
        this.transformerType = transformerType;
        this.targetOutputVoltage = transformerType.getNominalSecondaryVoltage();
    }

    public TransformerBlockEntity(BlockPos pos, BlockState state) {
        this(
            pos,
            state,
            state.getBlock() instanceof TransformerBlock tb ? tb.getTransformerType() : TransformerType.STEP_DOWN
        );
    }

    public TransformerType getTransformerType() {
        return transformerType;
    }

    @Override
    public Loop loop() {
        return Loop.TRANSFORMER;
    }

    /** The core hums as soon as the primary has voltage, with or without a load. */
    @Override
    protected int workingLoopLevel() {
        return getInputVoltage() > MIN_HUM_VOLTS && inputFrequencyHz > 0.0 ? LoopingDevice.level(loadShare()) : 0;
    }

    @Override
    protected boolean isPassive() {
        return true;
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return frequencyHz > 0.001; // Magnetic induction requires alternating current (AC)
    }

    @Override
    public double getOutputFrequency() {
        return inputFrequencyHz;
    }

    @Override
    public int getTypeKind() {
        return 2; // Transformer
    }

    @Override
    public boolean isACSource() {
        return ConverterElement.isACOutput(getTypeKind());
    }

    @Override
    public double getEfficiency() {
        return transformerType.calculateEfficiency(inputWaveform.distortion());
    }

    @Override
    protected double getRatedEfficiency() {
        return transformerType.getEfficiency();
    }

    @Override
    public double outputPhaseRadians() {
        return ((ConverterElement) getElement()).inputPhaseRadians();
    }

    @Override
    public boolean ownsPhase() {
        return false;
    }

    /** A transformer passes the shape on: it cannot clean up a square wave. */
    @Override
    public Waveform outputWaveform() {
        return inputWaveform;
    }

    @Override
    public double getMinInputVoltage() {
        return 5.0; // Minimal excitation threshold
    }

    @Override
    public double getMaxInputVoltage() {
        return transformerType.getNominalPrimaryVoltage() * 1.5;
    }

    @Override
    public double getMaxOutputCurrent() {
        return transformerType.getMaxPowerVA() / Math.max(1.0, transformerType.getNominalSecondaryVoltage());
    }

    @Override
    public double getNominalOutputVoltage() {
        return transformerType.getNominalSecondaryVoltage();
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
        return transformerType.calculateSecondaryVoltage(inputVoltage);
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.LIVE, TerminalRole.NEUTRAL, TerminalRole.LIVE, TerminalRole.NEUTRAL};
    }
}
