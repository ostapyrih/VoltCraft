package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.simulation.conversion.InverterType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Block for DC-AC inverters (Square Wave, Modified Sine, Pure Sine SPWM, Grid-Tie, Hybrid ESS).
 */
public class InverterBlock extends AbstractPowerConverterBlock {

    private final InverterType inverterType;

    public InverterBlock(Properties settings, InverterType inverterType) {
        super(settings);
        this.inverterType = inverterType;
    }

    public InverterType getInverterType() {
        return inverterType;
    }

    @Override
    public String getConverterDisplayName() {
        return inverterType.getDisplayName();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InverterBlockEntity(pos, state, inverterType);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.INVERTER;
    }
}
