package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.grid.DeviceReading;
import com.ostapyrih.voltcraft.api.grid.WireReading;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BuiltInBattery;
import com.ostapyrih.voltcraft.api.spi.VoltcraftProvider;
import com.ostapyrih.voltcraft.block.entity.storage.StorageBank;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.screen.handler.BatteryBayScreenHandler;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Found by the API through {@link java.util.ServiceLoader}. */
public final class VoltcraftProviderImpl implements VoltcraftProvider {
    @Override
    public ElectricalDevice.Builder device(BlockEntity owner) {
        return new DeviceAdapter.Builder(owner);
    }

    @Override
    public Optional<WireReading> wire(ServerLevel level, BlockPos pos) {
        CircuitProbe.WireReading wire = wireAt(level, pos);
        if (wire == null) {
            return Optional.empty();
        }
        PointReading point = wire.point();
        return Optional.of(new WireReading(wire.volts(), point.currentAmps(), point.temperatureC(),
            point.frequencyHz(), point.waveform(), wire.fault()));
    }

    @org.jetbrains.annotations.Nullable
    private static CircuitProbe.WireReading wireAt(ServerLevel level, BlockPos pos) {
        GridManager grid = GridManager.get(level);
        return level.isLoaded(pos) ? CircuitProbe.wire(grid, CircuitProbe.probe(grid, level, pos, null)) : null;
    }

    @org.jetbrains.annotations.Nullable
    private static PointReading pointAt(GridManager grid, ServerLevel level, BlockPos pos) {
        CircuitProbe.Probe probe = level.isLoaded(pos) ? CircuitProbe.probe(grid, level, pos, null) : null;
        return probe != null ? grid.readingAt(probe.node()) : null;
    }

    @Override
    public OptionalDouble voltsBetween(ServerLevel level, BlockPos a, BlockPos b) {
        GridManager grid = GridManager.get(level);
        PointReading first = pointAt(grid, level, a);
        PointReading second = pointAt(grid, level, b);
        return first == null || second == null ? OptionalDouble.empty() : OptionalDouble.of(first.voltsTo(second));
    }

    @Override
    public List<DeviceReading> device(ServerLevel level, BlockPos pos) {
        KernelAttachedBlock device = level.isLoaded(pos) ? GridDevices.of(level.getBlockEntity(pos)) : null;
        return device == null ? List.of() : CircuitProbe.device(GridManager.get(level), device).stream()
            .map(port -> new DeviceReading(port.volts(), port.amps(), port.watts(), port.frequencyHz(), port.fault()))
            .toList();
    }

    @Override
    public OptionalDouble stateOfCharge(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StorageBank bank
            ? OptionalDouble.of(bank.getStateOfCharge()) : OptionalDouble.empty();
    }

    @Override
    public OptionalDouble temperature(ServerLevel level, BlockPos pos) {
        KernelAttachedBlock device = level.isLoaded(pos) ? GridDevices.of(level.getBlockEntity(pos)) : null;
        PointReading point = device == null ? pointAt(GridManager.get(level), level, pos) : null;
        double celsius = device != null ? device.getTemperatureCelsius() : point != null ? point.temperatureC() : Double.NaN;
        return Double.isNaN(celsius) ? OptionalDouble.empty() : OptionalDouble.of(celsius);
    }

    @Override
    public BatteryBaySpec.Status bayStatus(ItemStack tool, BatteryBaySpec spec, double watts, double seconds) {
        return BatteryBay.status(BatteryBay.cells(tool), spec, watts, seconds);
    }

    @Override
    public double bayVolts(ItemStack tool, BatteryBaySpec spec, double watts) {
        return BatteryBay.volts(BatteryBay.cells(tool), watts);
    }

    @Override
    public double bayCharge(ItemStack tool, BatteryBaySpec spec) {
        return BatteryBay.weakestCharge(BatteryBay.cells(tool));
    }

    @Override
    public void drainBay(ItemStack tool, BatteryBaySpec spec, double watts, double seconds) {
        BatteryBay.drain(tool, watts, seconds);
    }

    @Override
    public void openBay(Player player, InteractionHand hand) {
        if (!player.level().isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BatteryBayScreenHandler(id, inventory, hand),
                player.getItemInHand(hand).getHoverName()), buf -> buf.writeEnum(hand));
        }
    }

    @Override
    public double packCharge(ItemStack stack) {
        return PackPhysics.charge(stack);
    }

    @Override
    public double packHealth(ItemStack stack) {
        return PackPhysics.health(stack);
    }

    @Override
    public double packVolts(ItemStack stack, BuiltInBattery pack, double watts) {
        return PackPhysics.volts(stack, pack, watts);
    }

    @Override
    public boolean drainPack(ItemStack stack, BuiltInBattery pack, double watts, double seconds) {
        return PackPhysics.drain(stack, pack, watts, seconds);
    }

    @Override
    public double packChargingWatts(ItemStack stack, BuiltInBattery pack) {
        return PackPhysics.chargingWatts(stack, pack);
    }

    @Override
    public double chargePack(ItemStack stack, BuiltInBattery pack, double watts, double seconds) {
        return PackPhysics.charge(stack, pack, watts, seconds);
    }
}
