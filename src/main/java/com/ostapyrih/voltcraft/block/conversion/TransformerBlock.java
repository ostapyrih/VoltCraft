package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Transformer between 230 V and 24 V. Power passes in both directions. */
public class TransformerBlock extends AbstractPowerConverterBlock {
    public TransformerBlock(Properties settings) {
        super(settings);
    }

    @Override
    public String getConverterDisplayName() {
        return "Transformer";
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransformerBlockEntity(pos, state);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.TRANSFORMER;
    }
}
