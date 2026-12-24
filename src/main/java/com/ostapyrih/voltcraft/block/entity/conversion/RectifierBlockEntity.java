package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.block.conversion.RectifierBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.conversion.RectifierType;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity for AC-DC rectifiers (Bridge Rectifier, Active Synchronous Rectifier).
 */
public class RectifierBlockEntity extends AbstractPowerConverterBlockEntity {

    /** The capacitor inside. */
    private static final double RESERVOIR_FARADS = 0.01;

    private final RectifierType rectifierType;

    public RectifierBlockEntity(BlockPos pos, BlockState state, RectifierType rectifierType) {
        super(VoltcraftBlockEntityTypes.RECTIFIER_BLOCK_ENTITY, pos, state);
        this.rectifierType = rectifierType;
        this.targetOutputVoltage = 48.0;
    }

    public RectifierBlockEntity(BlockPos pos, BlockState state) {
        this(
            pos,
            state,
            state.getBlock() instanceof RectifierBlock rb ? rb.getRectifierType() : RectifierType.BRIDGE
        );
    }

    public RectifierType getRectifierType() {
        return rectifierType;
    }

    @Override
    protected boolean isPassive() {
        return rectifierType == RectifierType.BRIDGE;
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return true; // Rectifiers accept both AC and DC input
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        if (inputFrequencyHz <= 0.0) {
            return inputWaveform.ripple();
        }
        double ripple = RippleFilter.pulses(outputCurrentAmps, 2.0 * inputFrequencyHz, actualOutputVoltage,
            RESERVOIR_FARADS + farads, ohms, 1.0);
        // A square wave has no gaps between its pulses.
        return ripple * Math.clamp((inputWaveform.crestFactor() - 1.0) / (Math.sqrt(2.0) - 1.0), 0.0, 1.0);
    }

    @Override
    public double getOutputFrequency() {
        return 0.0; // Rectified output is DC
    }

    @Override
    public int getTypeKind() {
        return 3; // Rectifier
    }

    @Override
    public boolean isACSource() {
        return ConverterElement.isACOutput(getTypeKind());
    }

    @Override
    public double getEfficiency() {
        return rectifierType.calculateEfficiency(outputVoltageEmf);
    }

    @Override
    public double getMinInputVoltage() {
        return 4.0;
    }

    @Override
    public double getMaxInputVoltage() {
        return 400.0;
    }

    @Override
    public double getMaxOutputCurrent() {
        return rectifierType.getMaxCurrentAmps();
    }

    @Override
    public double getNominalOutputVoltage() {
        return targetOutputVoltage;
    }

    @Override
    public boolean isGridTie() {
        return false;
    }

    @Override
    public double getTotalHarmonicDistortion() {
        return 0.0; // DC output has 0% THD
    }

    @Override
    protected double computeOutputVoltage(double inputVoltage) {
        return rectifierType.calculateDcVoltage(inputVoltage, inputWaveform.crestFactor());
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.LIVE, TerminalRole.NEUTRAL, TerminalRole.POSITIVE, TerminalRole.NEGATIVE};
    }
}
