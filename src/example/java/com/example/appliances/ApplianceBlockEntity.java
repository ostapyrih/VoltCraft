package com.example.appliances;

import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class ApplianceBlockEntity extends ElectricalBlockEntity {
    private static final double CHARGER_EFFICIENCY = 0.9;

    /** Counts how often {@link #electricalTick} ran. */
    public int ticks;
    public double outputVolts = 48.0;
    public ItemStack phone = ItemStack.EMPTY;

    public ApplianceBlockEntity(BlockPos pos, BlockState state) {
        super(ExampleMod.APPLIANCE_ENTITY.get(), pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        ((ApplianceBlock) getBlockState().getBlock()).kind.description.accept(this, device);
    }

    @Override
    protected void electricalTick() {
        ticks++;
        if (phone.getItem() instanceof PhoneItem item) {
            item.chargeBattery(phone, getElectricalDevice().input().reading().watts() * CHARGER_EFFICIENCY, 1);
            setChanged();
        }
    }

    double dockDemand() {
        return phone.getItem() instanceof PhoneItem item
            ? Math.min(15.0, item.chargingWatts(phone) / CHARGER_EFFICIENCY) : 0.0;
    }

    double supplyDemand() {
        return 2.0 + getElectricalDevice().output().reading().watts() / 0.88;
    }
}
