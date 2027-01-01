package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** DC converter with four switches around one coil, like those sold for cars and boats. */
public class ConverterBlockEntity extends AbstractPowerConverterBlockEntity {
    public static final double EFFICIENCY = 0.95;
    public static final double MIN_INPUT_VOLTS = 8.0;
    public static final double MAX_INPUT_VOLTS = 60.0;
    public static final double MAX_AMPS = 50.0;
    public static final double MAX_WATTS = 1200.0;

    public ConverterBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.CONVERTER_BLOCK_ENTITY, pos, state);
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return frequencyHz <= 0.001; // DC only
    }

    @Override
    public boolean isOutputConfigurable() {
        return true;
    }

    @Override
    public double getEfficiency() {
        return EFFICIENCY;
    }

    @Override
    public double getMinInputVoltage() {
        return MIN_INPUT_VOLTS;
    }

    @Override
    public double getMaxInputVoltage() {
        return MAX_INPUT_VOLTS;
    }

    @Override
    public double getMaxOutputCurrent() {
        return Math.min(MAX_AMPS, MAX_WATTS / Math.max(1.0, targetOutputVoltage));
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
        return 0.0;
    }

    @Override
    protected double computeOutputVoltage(double inputVoltage) {
        return inputVoltage < MIN_INPUT_VOLTS ? 0.0 : targetOutputVoltage;
    }
}
