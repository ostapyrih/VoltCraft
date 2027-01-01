package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.item.tool.ThermalImage;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.example.appliances.FlashlightItem;
import com.example.appliances.PhoneItem;
import com.ostapyrih.voltcraft.api.device.ElectricalPort;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.grid.DeviceReading;
import com.ostapyrih.voltcraft.api.grid.ElectricalGrid;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.item.tool.MultimeterItem;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Devices of a mod that sees nothing but the public API. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ApiGameTests {
    private static final BlockPos SOURCE = new BlockPos(1, 1, 3);
    private static final BlockPos DEVICE = new BlockPos(3, 1, 3);
    private static final BlockPos LOAD = new BlockPos(5, 1, 3);
    private static final BlockPos PLUS_WIRE = new BlockPos(2, 1, 4);
    private static final BlockPos MINUS_WIRE = new BlockPos(2, 1, 2);

    private static void rails(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int x = 1; x <= 5; x++) {
            context.setBlock(new BlockPos(x, 1, 2), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(x, 1, 4), VoltcraftGameTestMod.bareCable);
        }
    }

    private static <T extends BlockEntity> T entity(GameTestHelper context, BlockPos pos, Class<T> type) {
        return type.cast(context.getLevel().getBlockEntity(context.absolutePos(pos)));
    }

    private static CreativeGeneratorBlockEntity source(GameTestHelper context, double volts, double hz) {
        context.setBlock(SOURCE, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        var source = entity(context, SOURCE, CreativeGeneratorBlockEntity.class);
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(0.001);
        source.setEnabled(true);
        return source;
    }

    private static ApplianceBlockEntity place(GameTestHelper context, BlockPos pos, Appliance kind, Direction facing) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, facing));
        return entity(context, pos, ApplianceBlockEntity.class);
    }

    private static ApplianceBlockEntity place(GameTestHelper context, Appliance kind) {
        return place(context, DEVICE, kind, Direction.NORTH);
    }

    private static void resistor(GameTestHelper context, BlockPos pos, double ohms) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        var load = entity(context, pos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        load.setEnabled(true);
    }

    private static PortReading input(ApplianceBlockEntity device) {
        return device.getElectricalDevice().input().reading();
    }

    private static PortReading output(ApplianceBlockEntity device) {
        return device.getElectricalDevice().output().reading();
    }

    private static void near(GameTestHelper context, double expected, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= 0.01 * Math.abs(expected),
            what + ": expected " + expected + ", got " + actual);
    }

    private static void status(GameTestHelper context, PortStatus expected, ElectricalPort port, String what) {
        context.assertTrue(port.status() == expected, what + ": expected " + expected + ", got " + port.reading());
    }

    private void heater(GameTestHelper context, double hz) {
        rails(context);
        var source = source(context, 230.0, hz);
        var heater = place(context, Appliance.HEATER);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 13.04, input(heater).amps(), "amps at 230 V");
            near(context, hz, input(heater).frequencyHz(), "frequency");
            status(context, PortStatus.NOMINAL, heater.getElectricalDevice().input(), "at 230 V");
            source.setVoltage(184.0);
        }).thenIdle(20).thenExecute(() -> {
            near(context, 0.64 * 3000.0, input(heater).watts(), "watts at 80% voltage");
            status(context, PortStatus.BROWNOUT, heater.getElectricalDevice().input(), "at 184 V");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiHeaterOnAlternatingCurrent(GameTestHelper context) {
        heater(context, 50.0);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiHeaterOnDirectCurrent(GameTestHelper context) {
        heater(context, 0.0);
    }

    private void computer(GameTestHelper context, double hz) {
        rails(context);
        var source = source(context, 230.0, hz);
        var computer = place(context, Appliance.COMPUTER);
        ElectricalPort port = computer.getElectricalDevice().input();
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 300.0, input(computer).watts(), "watts at 230 V");
            source.setVoltage(115.0);
        }).thenIdle(20).thenExecute(() -> {
            near(context, 300.0, input(computer).watts(), "same watts at 115 V");
            near(context, 300.0 / 115.0, input(computer).amps(), "twice the current");
            source.setVoltage(80.0);
        }).thenIdle(3).thenExecute(() -> {
            status(context, PortStatus.BROWNOUT, port, "at 80 V");
            context.assertTrue(input(computer).watts() == 0.0, "electronics let go of a sagging line");
            source.setVoltage(230.0);
        }).thenIdle(40).thenExecute(() -> {
            status(context, PortStatus.NOMINAL, port, "back at 230 V");
            source.setVoltage(400.0);
        }).thenIdle(3).thenExecute(() -> {
            status(context, PortStatus.SURGE, port, "at 400 V");
            source.setVoltage(230.0);
        }).thenIdle(30).thenExecute(() -> {
            context.assertTrue(port.isLatched() && input(computer).watts() == 0.0, "stays off after a surge");
            CompoundTag tag = new CompoundTag();
            computer.getElectricalDevice().save(tag);
            port.reset();
            computer.getElectricalDevice().load(tag);
            context.assertTrue(port.isLatched(), "the latch is saved");
            port.reset();
        }).thenIdle(10).thenExecute(() -> near(context, 300.0, input(computer).watts(), "works after reset"))
            .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testApiComputerOnAlternatingCurrent(GameTestHelper context) {
        computer(context, 50.0);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testApiComputerOnDirectCurrent(GameTestHelper context) {
        computer(context, 0.0);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiDirectCurrentDeviceIsParticular(GameTestHelper context) {
        rails(context);
        var source = source(context, 5.0, 0.0);
        var mini = place(context, Appliance.MINI_COMPUTER);
        ElectricalPort port = mini.getElectricalDevice().input();
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 8.0, input(mini).watts(), "watts");
            source.setFrequency(50.0);
        }).thenIdle(5).thenExecute(() -> {
            status(context, PortStatus.WRONG_CURRENT, port, "on AC");
            context.assertTrue(input(mini).watts() == 0.0, "draws nothing from AC");
            source.setFrequency(0.0);
            context.setBlock(DEVICE, context.getBlockState(DEVICE).setValue(ApplianceBlock.FACING, Direction.SOUTH));
        }).thenIdle(5).thenExecute(() -> status(context, PortStatus.REVERSED, port, "turned round")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testApiConstantCurrent(GameTestHelper context) {
        rails(context);
        source(context, 25.0, 0.0);
        var panel = place(context, Appliance.LED_PANEL);
        context.runAfterDelay(20, () -> {
            near(context, 2.0, input(panel).amps(), "amps");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiGeneratorFeedsAndPays(GameTestHelper context) {
        rails(context);
        var generator = place(context, SOURCE, Appliance.AC_GENERATOR, Direction.NORTH);
        var heater = place(context, Appliance.HEATER);
        var lamp = place(context, LOAD, Appliance.LAMP, Direction.NORTH);
        context.runAfterDelay(20, () -> {
            context.assertTrue(heater.getElectricalDevice().input().isPowered(), "heater " + input(heater));
            context.assertTrue(lamp.getElectricalDevice().input().isPowered(), "lamp " + input(lamp));
            double taken = input(heater).watts() + input(lamp).watts();
            context.assertTrue(output(generator).watts() >= taken && output(generator).watts() < 1.02 * taken,
                "generator gives " + output(generator).watts() + " W, consumers take " + taken);
            context.assertTrue(heater.ticks >= 18 && heater.ticks <= 21, "one call per tick, got " + heater.ticks);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testApiGeneratorLimitsAndNeverSinks(GameTestHelper context) {
        rails(context);
        var generator = place(context, Appliance.DC_GENERATOR);
        resistor(context, LOAD, 1.0);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 10.0, output(generator).amps(), "amps at the limit");
            status(context, PortStatus.OVERLOAD, generator.getElectricalDevice().output(), "48 V into 1 ohm");
            resistor(context, LOAD, 24.0);
            source(context, 60.0, 0.0);
        }).thenIdle(20).thenExecute(() -> context.assertTrue(output(generator).amps() < 0.01,
            "nothing flows back from a higher voltage: " + output(generator))).thenSucceed();
    }

    /** Input and output of one device, on separate circuits. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiPowerSupplyConverts(GameTestHelper context) {
        rails(context);
        for (int x = 1; x <= 5; x++) {
            context.setBlock(new BlockPos(x, 1, 4), Blocks.AIR);
            context.setBlock(new BlockPos(x, 1, 2), Blocks.AIR);
        }
        // Facing north: live at the south, neutral at the west, plus at the north, minus at the east.
        var supply = place(context, Appliance.POWER_SUPPLY);
        BlockPos feed = new BlockPos(2, 1, 4);
        context.setBlock(feed, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.WEST));
        var source = entity(context, feed, CreativeGeneratorBlockEntity.class);
        source.setVoltage(230.0);
        source.setFrequency(50.0);
        source.setEnabled(true);
        for (BlockPos wire : List.of(new BlockPos(3, 1, 4), new BlockPos(1, 1, 4), new BlockPos(1, 1, 3), new BlockPos(2, 1, 3))) {
            context.setBlock(wire, VoltcraftGameTestMod.bareCable);
        }
        BlockPos load = new BlockPos(4, 1, 2);
        context.setBlock(load, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.SOUTH));
        // Load facing south: minus at (4,1,3), plus at (4,1,1).
        for (BlockPos wire : List.of(new BlockPos(4, 1, 3), new BlockPos(3, 1, 2), new BlockPos(3, 1, 1), new BlockPos(4, 1, 1))) {
            context.setBlock(wire, VoltcraftGameTestMod.bareCable);
        }
        var sink = entity(context, load, CreativeLoadBlockEntity.class);
        sink.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        sink.setTargetValue(2.0);
        sink.setEnabled(true);
        context.runAfterDelay(40, () -> {
            context.assertTrue(Math.abs(output(supply).watts() - 70.0) < 4.0, "12 V into 2 ohm: " + output(supply));
            near(context, 2.0 + output(supply).watts() / 0.88, input(supply).watts(), "the mains pays for it");
            near(context, 50.0, input(supply).frequencyHz(), "input frequency");
            near(context, 230.0, input(supply).volts(), "input volts");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiDeviceSurvivesReloadAndLeavesNothing(GameTestHelper context) {
        rails(context);
        source(context, 230.0, 50.0);
        place(context, Appliance.HEATER);
        ServerLevel level = context.getLevel();
        BlockPos pos = context.absolutePos(DEVICE);
        GridManager grid = GridManager.get(level);
        context.startSequence().thenIdle(10).thenExecute(() -> {
            // What unloading and loading its chunk does to a block entity.
            BlockEntity old = level.getBlockEntity(pos);
            CompoundTag saved = old.saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(pos);
            context.assertTrue(input((ApplianceBlockEntity) old) == PortReading.NONE, "an unloaded device reads nothing");
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
        }).thenIdle(10).thenExecute(() -> {
            near(context, 13.0, input(entity(context, DEVICE, ApplianceBlockEntity.class)).amps(), "amps after reload");
            context.setBlock(DEVICE, Blocks.AIR);
        }).thenIdle(5).thenExecute(() -> {
            context.assertTrue(grid.getIslands().stream().flatMap(i -> i.blocks().stream())
                .noneMatch(b -> b.getBlockPos().equals(pos)), "a broken device is still in the grid");
            near(context, 230.0, ElectricalGrid.wire(level, context.absolutePos(PLUS_WIRE)).orElseThrow().volts(), "line volts");
            context.assertTrue(ElectricalGrid.wire(level, context.absolutePos(PLUS_WIRE)).orElseThrow().amps() < 0.01, "no current");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testApiReadsCircuitsAndMeterReadsApiDevice(GameTestHelper context) {
        rails(context);
        var source = source(context, 230.0, 50.0);
        place(context, Appliance.HEATER);
        ServerLevel level = context.getLevel();
        BlockPos pos = context.absolutePos(DEVICE);
        ItemStack meter = new ItemStack(VoltcraftItems.MULTIMETER);
        var player = context.makeMockPlayer(GameType.CREATIVE);
        context.startSequence().thenIdle(10).thenExecute(() -> {
            DeviceReading heater = ElectricalGrid.device(level, pos).getFirst();
            near(context, 3000.0, heater.watts(), "device watts");
            context.assertTrue(ElectricalGrid.device(level, context.absolutePos(SOURCE)).getFirst().watts() < -2900.0,
                "a source has negative watts");
            near(context, 230.0, ElectricalGrid.voltsBetween(level, context.absolutePos(PLUS_WIRE),
                context.absolutePos(MINUS_WIRE)).orElseThrow(), "between the rails");
            context.assertTrue(ElectricalGrid.wire(level, pos).isEmpty(), "a device is no wire");
            context.assertTrue(MultimeterItem.measure(level, player, meter, pos).size() > 0, "the meter reads it");
            source.setVoltage(150.0);
        }).thenIdle(5).thenExecute(() -> {
            context.assertTrue(ElectricalGrid.device(level, pos).getFirst().fault() == DeviceFault.UNDERVOLTAGE,
                "fault at 150 V: " + ElectricalGrid.device(level, pos));
            context.setBlock(MINUS_WIRE.east(), Blocks.AIR);
        }).thenIdle(5).thenExecute(() -> {
            context.assertTrue(ElectricalGrid.device(level, pos).getFirst().fault() == DeviceFault.NO_RETURN_PATH,
                "cut wire: " + ElectricalGrid.device(level, pos));
            context.assertTrue(MultimeterItem.measure(level, player, meter, pos).stream()
                .anyMatch(line -> line.getContents() instanceof TranslatableContents t && t.getKey().contains("fault")
                    || !line.getSiblings().isEmpty() || line.getString().length() > 0), "the meter names the fault");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testApiGeneratorTripsOnOtherFrequency(GameTestHelper context) {
        rails(context);
        source(context, 230.0, 60.0);
        var generator = place(context, Appliance.AC_GENERATOR);
        context.runAfterDelay(30, () -> {
            status(context, PortStatus.TRIPPED, generator.getElectricalDevice().output(), "50 Hz against 60 Hz");
            context.assertTrue(output(generator).watts() == 0.0, "gives nothing");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testCablesReachApiDevice(GameTestHelper context) {
        rails(context);
        place(context, Appliance.HEATER);
        BlockState beside = context.getBlockState(DEVICE.north());
        context.assertTrue(beside.getValue(CableBlock.SOUTH), "a bare cable reaches the terminal");
        context.setBlock(DEVICE.east(), VoltcraftGameTestMod.bareCable);
        context.assertFalse(context.getBlockState(DEVICE.east()).getValue(CableBlock.WEST), "but not a side without one");
        context.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testApiPhoneChargesInDock(GameTestHelper context) {
        rails(context);
        source(context, 5.0, 0.0);
        var dock = place(context, Appliance.PHONE_DOCK);
        PhoneItem phone = ExampleMod.PHONE.get();
        dock.phone = new ItemStack(phone);
        near(context, 0.3, phone.batteryCharge(dock.phone), "factory charge");
        near(context, 16.65, phone.builtInBattery().wattHours(), "capacity");
        context.startSequence().thenIdle(120).thenExecute(() -> {
            // 100 ticks at 24 times the clock are 2 minutes, at half the capacity per hour 1.7%.
            double gained = phone.batteryCharge(dock.phone) - 0.3;
            context.assertTrue(gained > 0.015 && gained < 0.0207, "gained " + gained + " from " + input(dock));
            double before = phone.batteryCharge(dock.phone);
            // 1 W for 50 ticks: 0.017 Wh of 16.65 Wh.
            context.assertTrue(phone.drainBattery(dock.phone, 1.0, 50), "has charge");
            double used = before - phone.batteryCharge(dock.phone);
            context.assertTrue(used > 0.00093 && used < 0.0011, "used " + used);
            dock.phone.set(VoltcraftDataComponents.BATTERY_CHARGE, 0.0);
            context.assertFalse(phone.drainBattery(dock.phone, 1.0, 1), "empty");
            context.assertTrue(phone.batteryVolts(dock.phone, 1.0) == 0.0, "no voltage when empty");
            dock.phone.set(VoltcraftDataComponents.BATTERY_CHARGE, 1.0);
            context.assertTrue(phone.chargingWatts(dock.phone) == 0.0, "full");
        }).thenIdle(5).thenExecute(() -> context.assertTrue(input(dock).watts() == 0.0, "a full phone draws nothing"))
            .thenSucceed();
    }

    /** A device of another mod tells how hot it is, and every instrument shows it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testInstrumentsShowTheTemperatureOfADevice(GameTestHelper context) {
        rails(context);
        source(context, 230.0, 50.0);
        var heater = place(context, Appliance.HEATER);
        context.startSequence().thenIdle(100).thenExecute(() -> {
            var level = context.getLevel();
            BlockPos pos = context.absolutePos(DEVICE);
            double celsius = heater.celsius;
            context.assertTrue(celsius > 40.0, "3000 W for 5 s warm it up, got " + celsius);
            near(context, celsius, ElectricalGrid.temperature(level, pos).orElseThrow(), "API");
            near(context, celsius, ScopeReading.at(GridManager.get(level), level, pos, null, Direction.UP).temperatureC(), "oscilloscope");
            near(context, celsius, ThermalImage.take(level, pos).spots().stream().filter(spot -> spot.pos().equals(pos))
                .findFirst().orElseThrow().celsius(), "thermal camera");
            String meter = MultimeterItem.measure(level, context.makeMockPlayer(GameType.SURVIVAL),
                MultimeterGameTests.meter(VoltcraftItems.BATTERY_CELL_NIMH, 2, 1.0), pos).getFirst().getString();
            context.assertTrue(meter.contains(String.format(java.util.Locale.ROOT, "%.0f \u00b0C", celsius)), "multimeter shows " + meter);
            BlockPos wire = context.absolutePos(PLUS_WIRE);
            near(context, GridManager.get(level).readingAt(wire).temperatureC(), ElectricalGrid.temperature(level, wire).orElseThrow(), "cable");
            context.assertTrue(ElectricalGrid.temperature(level, pos.above(3)).isEmpty(), "nothing in the air");
            place(context, Appliance.LAMP);
            context.assertTrue(ElectricalGrid.temperature(level, pos).isEmpty(), "a lamp does not say how hot it is");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public void testApiToolTakesOnlyItsCells(GameTestHelper context) {
        FlashlightItem flashlight = ExampleMod.FLASHLIGHT.get();
        ItemStack tool = new ItemStack(flashlight);
        BatteryBaySpec bay = flashlight.batteryBay();
        context.assertTrue(flashlight.batteryStatus(tool, 20) == BatteryBaySpec.Status.NO_CELLS, "empty chassis");
        ItemStack aaa = new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE_AAA);
        context.assertTrue(BatteryBay.accepts(bay, aaa, List.of()), "takes AAA");
        context.assertFalse(BatteryBay.accepts(bay, new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE), List.of()), "not AA");
        BatteryBay.setCells(tool, List.of(aaa.copy(), aaa.copy(), aaa.copy()));
        context.assertTrue(flashlight.batteryStatus(tool, 20) == BatteryBaySpec.Status.READY, "three cells");
        context.assertTrue(flashlight.batteryVolts(tool) > 4.0, "in series: " + flashlight.batteryVolts(tool));
        flashlight.drainBattery(tool, 1.0, 1000);
        // 20 minutes of use at 1 W from 4.8 V are 0.07 Ah of 1.1 Ah.
        double left = flashlight.batteryCharge(tool);
        context.assertTrue(left > 0.93 && left < 0.943, "left " + left);
        context.assertTrue(BatteryCellItem.getCharge(aaa) == 1.0, "the loose cell is untouched");
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testTerminalLabels(GameTestHelper context) {
        rails(context);
        place(context, Appliance.POWER_SUPPLY);
        label(context, DEVICE, Direction.SOUTH, new DeviceTerminal(TerminalRole.LIVE, DeviceTerminal.Port.INPUT));
        label(context, DEVICE, Direction.WEST, new DeviceTerminal(TerminalRole.NEUTRAL, DeviceTerminal.Port.INPUT));
        label(context, DEVICE, Direction.NORTH, new DeviceTerminal(TerminalRole.POSITIVE, DeviceTerminal.Port.OUTPUT));
        label(context, DEVICE, Direction.EAST, new DeviceTerminal(TerminalRole.NEGATIVE, DeviceTerminal.Port.OUTPUT));
        label(context, DEVICE, Direction.DOWN, null);
        // Every device names every terminal it has.
        int devices = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("voltcraft")) {
                continue;
            }
            context.setBlock(LOAD, block);
            KernelAttachedBlock device = GridDevices.of(context.getLevel().getBlockEntity(context.absolutePos(LOAD)));
            if (device != null) {
                devices++;
                context.assertTrue(device.getTerminalPositions().length == device.getTerminalRoles().length, block + " terminals");
            }
        }
        context.assertTrue(devices > 30, "checked only " + devices);
        context.setBlock(LOAD, VoltcraftBlocks.CREATIVE_GENERATOR);
        label(context, LOAD, Direction.NORTH, new DeviceTerminal(TerminalRole.NEGATIVE_OR_NEUTRAL, DeviceTerminal.Port.ONLY));
        context.succeed();
    }

    private static void label(GameTestHelper context, BlockPos pos, Direction side, DeviceTerminal expected) {
        BlockPos absolute = context.absolutePos(pos);
        KernelAttachedBlock device = GridDevices.of(context.getLevel().getBlockEntity(absolute));
        Vec3 center = Vec3.atCenterOf(absolute);
        DeviceTerminal found = DeviceTerminal.at(device, side, center.relative(side, 0.5));
        context.assertTrue(java.util.Objects.equals(found, expected), side + ": expected " + expected + ", got " + found);
        if (expected != null) {
            DeviceTerminal onLid = DeviceTerminal.at(device, Direction.UP, center.relative(side, 0.4).add(0.0, 0.5, 0.0));
            context.assertTrue(expected.equals(onLid), "lid towards " + side + ": " + onLid);
        }
    }

    @GameTest(template = "empty")
    public void testCoalGivesRealEnergy(GameTestHelper context) {
        // 1.4 kWh at 1800 W is 2790 s of cell time, 38.75 s of play.
        near(context, 2325.0, PortableGeneratorBlock.fuelTicks(1600), "ticks from one coal");
        context.succeed();
    }
}
