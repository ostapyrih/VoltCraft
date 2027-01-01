package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.ConverterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** DC converter: holds the voltage it is set to, whether the input is above or below it. */
public class ConverterBlock extends AbstractPowerConverterBlock {
    public ConverterBlock(Properties settings) {
        super(settings);
    }

    @Override
    public String getConverterDisplayName() {
        return "DC Converter";
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConverterBlockEntity(pos, state);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.BRICK;
    }
}
