package com.example.appliances;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.api.item.CellSize;
import net.minecraft.world.item.Item;

/** Three AAA cells the player swaps by hand. */
public class FlashlightItem extends Item implements BatteryPowered {
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.AAA, 3, 1.0, 2.7);

    public FlashlightItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public BatteryBaySpec batteryBay() {
        return BAY;
    }
}
