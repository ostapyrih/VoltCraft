package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Takes no power on average, so the grid only sees the resistor that empties it after switching off. */
public class CapacitorBankBlockEntity extends ElectricalBlockEntity implements RippleFilter {
    public static final double FARADS = 0.1;
    private static final double MAX_VOLTS = 600.0;
    private static final double BLEEDER_WATTS = 0.5;

    public CapacitorBankBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.CAPACITOR_BANK_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.constantPower(48.0, () -> BLEEDER_WATTS).range(1.0, MAX_VOLTS).dc());
    }

    @Override
    public double capacitanceFarads() {
        return getElectricalDevice().input().status() == PortStatus.NOMINAL ? FARADS : 0.0;
    }
}
