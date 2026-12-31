package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
import com.ostapyrih.voltcraft.simulation.conversion.TransformerType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Block for laminated-core AC transformers (Step-Down, Step-Up).
 */
public class TransformerBlock extends AbstractPowerConverterBlock {

    private final TransformerType transformerType;

    public TransformerBlock(Properties settings, TransformerType transformerType) {
        super(settings);
        this.transformerType = transformerType;
    }

    public TransformerType getTransformerType() {
        return transformerType;
    }

    @Override
    public String getConverterDisplayName() {
        return transformerType.getDisplayName();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransformerBlockEntity(pos, state, transformerType);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.TRANSFORMER;
    }
}
