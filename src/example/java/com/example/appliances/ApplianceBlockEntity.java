package com.example.appliances;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class ApplianceBlockEntity extends ElectricalBlockEntity {
    private static final double CHARGER_EFFICIENCY = 0.9;
    private static final double WATTS_PER_KELVIN = 10.0;
    private static final double JOULES_PER_KELVIN = 500.0;

    /** Counts how often {@link #electricalTick} ran. */
    public int ticks;
    public double outputVolts = 48.0;
    public ItemStack phone = ItemStack.EMPTY;
    /** Shown by the instruments of VoltCraft. */
    public double celsius = 20.0;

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
        if (((ApplianceBlock) getBlockState().getBlock()).kind == Appliance.HEATER) {
            heatUp();
        }
        if (phone.getItem() instanceof PhoneItem item) {
            item.chargeBattery(phone, getElectricalDevice().input().reading().watts() * CHARGER_EFFICIENCY, 1);
            setChanged();
        }
    }

    /** Warms up with the power it takes and cools towards the air, as every device does. */
    private void heatUp() {
        double watts = getElectricalDevice().input().reading().watts();
        celsius += (watts - WATTS_PER_KELVIN * (celsius - 20.0)) * VoltcraftApi.TICK_SECONDS / JOULES_PER_KELVIN;
    }

    double dockDemand() {
        return phone.getItem() instanceof PhoneItem item
            ? Math.min(15.0, item.chargingWatts(phone) / CHARGER_EFFICIENCY) : 0.0;
    }

    double laptopDemand() {
        return getElectricalDevice().input().reading().volts() > 15.0 ? 60.0 : 8.0;
    }

    double supplyDemand() {
        return 2.0 + getElectricalDevice().output().reading().watts() / 0.88;
    }
}
