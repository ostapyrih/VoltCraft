package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.RectifierBlockEntity;
import com.ostapyrih.voltcraft.simulation.conversion.RectifierType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Block for AC-DC rectifiers (Full-Wave Bridge, Active Synchronous).
 */
public class RectifierBlock extends AbstractPowerConverterBlock {

    private final RectifierType rectifierType;

    public RectifierBlock(Properties settings, RectifierType rectifierType) {
        super(settings);
        this.rectifierType = rectifierType;
    }

    public RectifierType getRectifierType() {
        return rectifierType;
    }

    @Override
    public String getConverterDisplayName() {
        return rectifierType.getDisplayName();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RectifierBlockEntity(pos, state, rectifierType);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.HEAT_SINK;
    }
}
