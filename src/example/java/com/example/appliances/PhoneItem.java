package com.example.appliances;

import com.ostapyrih.voltcraft.api.item.BuiltInBattery;
import com.ostapyrih.voltcraft.api.item.RechargeableItem;
import net.minecraft.world.item.Item;

/** Sealed battery, charged in the dock. */
public class PhoneItem extends Item implements RechargeableItem {
    private static final BuiltInBattery BATTERY = new BuiltInBattery(BuiltInBattery.Chemistry.LI_ION, 4.5, 1);

    public PhoneItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public BuiltInBattery builtInBattery() {
        return BATTERY;
    }
}
