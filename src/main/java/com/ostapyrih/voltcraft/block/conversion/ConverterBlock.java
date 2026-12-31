package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.ConverterBlockEntity;
import com.ostapyrih.voltcraft.simulation.conversion.ConverterType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Block for DC-DC switched-mode converters (Buck, Boost, Buck-Boost) and linear LDO regulators.
 */
public class ConverterBlock extends AbstractPowerConverterBlock {

    private final ConverterType converterType;

    public ConverterBlock(Properties settings, ConverterType converterType) {
        super(settings);
        this.converterType = converterType;
    }

    public ConverterType getConverterType() {
        return converterType;
    }

    @Override
    public String getConverterDisplayName() {
        return converterType.getDisplayName();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConverterBlockEntity(pos, state, converterType);
    }

    @Override
    protected TurnedShape outline() {
        return converterType == ConverterType.LINEAR_LDO ? DeviceOutlines.HEAT_SINK : DeviceOutlines.BRICK;
    }
}
