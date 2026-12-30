package com.ostapyrih.voltcraft.api.spi;

import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.grid.DeviceReading;
import com.ostapyrih.voltcraft.api.grid.EnergyBridgeReading;
import com.ostapyrih.voltcraft.api.grid.EnergyMeterReading;
import com.ostapyrih.voltcraft.api.grid.SwitchState;
import com.ostapyrih.voltcraft.api.grid.WireReading;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BuiltInBattery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Implemented by VoltCraft itself and free to grow; other mods must neither implement nor call it. */
public interface VoltcraftProvider {
    ElectricalDevice.Builder device(BlockEntity owner);

    Optional<WireReading> wire(ServerLevel level, BlockPos pos);

    OptionalDouble voltsBetween(ServerLevel level, BlockPos a, BlockPos b);

    List<DeviceReading> device(ServerLevel level, BlockPos pos);

    OptionalDouble stateOfCharge(ServerLevel level, BlockPos pos);

    OptionalDouble temperature(ServerLevel level, BlockPos pos);

    Optional<SwitchState> switchState(ServerLevel level, BlockPos pos);

    Optional<EnergyMeterReading> energyMeter(ServerLevel level, BlockPos pos);

    Optional<EnergyBridgeReading> energyBridge(ServerLevel level, BlockPos pos);

    BatteryBaySpec.Status bayStatus(ItemStack tool, BatteryBaySpec spec, double watts, double seconds);

    double bayVolts(ItemStack tool, BatteryBaySpec spec, double watts);

    double bayCharge(ItemStack tool, BatteryBaySpec spec);

    void drainBay(ItemStack tool, BatteryBaySpec spec, double watts, double seconds);

    void openBay(Player player, InteractionHand hand);

    double packCharge(ItemStack stack);

    double packHealth(ItemStack stack);

    double packVolts(ItemStack stack, BuiltInBattery pack, double watts);

    boolean drainPack(ItemStack stack, BuiltInBattery pack, double watts, double seconds);

    double packChargingWatts(ItemStack stack, BuiltInBattery pack);

    double chargePack(ItemStack stack, BuiltInBattery pack, double watts, double seconds);
}
