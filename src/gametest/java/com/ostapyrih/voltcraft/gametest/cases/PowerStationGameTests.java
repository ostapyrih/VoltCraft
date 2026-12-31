package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlockEntity;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlockEntity;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;

/** Power stations: backup, solar input, overload, and energy that never comes from nothing. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class PowerStationGameTests {
    private static final BlockPos STATION = new BlockPos(2, 1, 4);
    private static final BlockPos DEVICE = new BlockPos(2, 1, 2);
    private static final BlockPos SOURCE = new BlockPos(0, 1, 5);

    /** A live socket with a station on it. */
    private static PortablePowerBlockEntity onMains(GameTestHelper context, PortablePowerBlock block, double charge) {
        BatteryChargerGameTests.charger(context);
        PortablePowerBlockEntity station = PortablePowerGameTests.power(context, STATION, block, charge);
        PortablePowerGameTests.join(context, BatteryChargerGameTests.socket(context), PlugType.SCHUKO, STATION);
        return station;
    }

    private static double joules(double wattHours) {
        return wattHours * 3600.0 / GridConstants.STORAGE_TIME_SCALE;
    }

    /** The device behind it does not notice that the mains failed. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testStationTakesOverWhenTheMainsFail(GameTestHelper context) {
        PortablePowerBlockEntity station = onMains(context, VoltcraftBlocks.POWER_STATION_256, 0.9999);
        ApplianceBlockEntity radio = PortablePowerGameTests.put(context, DEVICE, Appliance.RADIO);
        PortablePowerGameTests.join(context, station, PlugType.SCHUKO, DEVICE, PlugType.EURO);
        int[] dark = new int[1];
        for (int t = 100; t < 240; t++) {
            context.runAfterDelay(t, () -> dark[0] += radio.getElectricalDevice().input().isPowered() ? 0 : 1);
        }
        context.runAfterDelay(120, () -> {
            BatteryChargerGameTests.between(context, 30.0, 60.0, station.wattsIn(), "watts from the mains");
            context.setBlock(SOURCE, net.minecraft.world.level.block.Blocks.AIR);
        });
        context.runAfterDelay(240, () -> {
            context.assertTrue(dark[0] == 0, "the device was off for " + dark[0] + " ticks");
            BatteryChargerGameTests.between(context, 0.0, 0.1, station.wattsIn(), "watts in after the failure");
            BatteryChargerGameTests.between(context, 29.0, 31.0, station.wattsOut(), "watts out after the failure");
            context.assertTrue(station.battery().charge() < 0.999, "the battery did not pay");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public void testStationChargesFromASocket(GameTestHelper context) {
        PortablePowerBlockEntity station = onMains(context, VoltcraftBlocks.POWER_STATION_1024, 0.2);
        double[] before = new double[1];
        double[] taken = new double[1];
        context.runAfterDelay(80, () -> before[0] = station.battery().wattHours());
        for (int t = 80; t < 240; t++) {
            context.runAfterDelay(t, () -> taken[0] += station.getElectricalDevice().input().reading().watts() * GridConstants.DT);
        }
        context.runAfterDelay(240, () -> {
            BatteryChargerGameTests.between(context, 1100.0, 1210.0, station.wattsIn(), "watts");
            BatteryChargerGameTests.between(context, 0.82, 0.93, joules(station.battery().wattHours() - before[0]) / taken[0], "stored part");
            context.succeed();
        });
    }

    /** 2000 W are too much for 1800 W, and fine for 3600 W. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testKettleNeedsTheLargeStation(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos other = new BlockPos(5, 1, 4);
        BlockPos otherKettle = new BlockPos(5, 1, 2);
        PortablePowerBlockEntity medium = PortablePowerGameTests.power(context, STATION, VoltcraftBlocks.POWER_STATION_1024, 0.9);
        PortablePowerBlockEntity large = PortablePowerGameTests.power(context, other, VoltcraftBlocks.POWER_STATION_3600, 0.9);
        ApplianceBlockEntity off = PortablePowerGameTests.put(context, DEVICE, Appliance.KETTLE);
        ApplianceBlockEntity hot = PortablePowerGameTests.put(context, otherKettle, Appliance.KETTLE);
        PortablePowerGameTests.join(context, medium, PlugType.SCHUKO, DEVICE);
        PortablePowerGameTests.join(context, large, PlugType.SCHUKO, otherKettle);
        double[] before = new double[1];
        context.runAfterDelay(100, () -> before[0] = large.battery().wattHours());
        context.runAfterDelay(240, () -> {
            context.assertTrue(medium.port(PlugType.SCHUKO).isTripped(), "the medium one did not trip");
            BatteryChargerGameTests.between(context, 0.0, 1.0, PortablePowerGameTests.reading(off).watts(), "watts of the kettle on it");
            BatteryChargerGameTests.between(context, 1850.0, 2050.0, PortablePowerGameTests.reading(hot).watts(), "watts on the large one");
            double used = joules(before[0] - large.battery().wattHours());
            BatteryChargerGameTests.between(context, 0.80, 0.93, large.wattsOut() * 140.0 * GridConstants.DT / used, "part that came out");
            context.assertTrue(medium.resetSockets(), "reset");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 320)
    public void testStationTracksAFoldingPanel(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        FoldingPanelBlockEntity panel = PortablePowerGameTests.panel(context, DEVICE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_100);
        PortablePowerBlockEntity station = PortablePowerGameTests.power(context, STATION, VoltcraftBlocks.POWER_STATION_256, 0.3);
        PortablePowerGameTests.join(context, station, PlugType.SOLAR, DEVICE);
        double[] sum = new double[1];
        double[] before = new double[1];
        context.runAfterDelay(200, () -> before[0] = station.battery().wattHours());
        for (int t = 200; t < 300; t++) {
            context.runAfterDelay(t, () -> sum[0] += station.wattsIn() / 100.0);
        }
        context.runAfterDelay(300, () -> {
            BatteryChargerGameTests.between(context, 0.93 * panel.peakWatts(), 1.04 * panel.peakWatts(), sum[0], "average watts of the sun");
            context.assertTrue(station.battery().wattHours() > before[0], "nothing was stored");
            context.succeed();
        });
    }

    /** Two stations that feed each other only lose. */
    @GameTest(template = "empty", timeoutTicks = 420)
    public void testStationsInARingLose(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        PortablePowerBlockEntity one = PortablePowerGameTests.power(context, STATION, VoltcraftBlocks.POWER_STATION_3600, 0.5);
        PortablePowerBlockEntity two = PortablePowerGameTests.power(context, DEVICE, VoltcraftBlocks.POWER_STATION_1024, 0.5);
        PortablePowerGameTests.join(context, one, PlugType.SCHUKO, DEVICE);
        PortablePowerGameTests.join(context, two, PlugType.SCHUKO, STATION);
        context.assertTrue("itself".equals(Plugs.plugIn(context.getLevel(), one, 1, context.absolutePos(STATION), PlugType.SCHUKO)), "own socket");
        double[] last = {one.battery().wattHours() + two.battery().wattHours()};
        for (int t = 40; t <= 400; t += 40) {
            context.runAfterDelay(t, () -> {
                double now = one.battery().wattHours() + two.battery().wattHours();
                context.assertTrue(now < last[0], "energy rose from " + last[0] + " to " + now + " Wh");
                last[0] = now;
            });
        }
        context.runAfterDelay(405, context::succeed);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testStationRunsEveryLowVoltagePort(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        PortablePowerBlockEntity station = PortablePowerGameTests.power(context, STATION, VoltcraftBlocks.POWER_STATION_256, 0.5);
        BlockPos[] places = {DEVICE, new BlockPos(4, 1, 2), new BlockPos(0, 1, 2)};
        Appliance[] kinds = {Appliance.USB_LAMP, Appliance.USB_LAPTOP, Appliance.ROUTER};
        PlugType[] plugs = {PlugType.USB, PlugType.USB_C, PlugType.DC_12};
        // The port ends at 60 W, and the cable takes some of them.
        double[] least = {4.9, 50.0, 7.8};
        double[] most = {5.1, 60.0, 8.2};
        for (int i = 0; i < 3; i++) {
            PortablePowerGameTests.put(context, places[i], kinds[i]);
            PortablePowerGameTests.join(context, station, plugs[i], places[i]);
        }
        context.runAfterDelay(80, () -> {
            for (int i = 0; i < 3; i++) {
                ApplianceBlockEntity device = (ApplianceBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(places[i]));
                BatteryChargerGameTests.between(context, least[i], most[i], PortablePowerGameTests.reading(device).watts(), "watts on " + plugs[i]);
            }
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testStationSurvivesARestart(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        PortablePowerBlockEntity station = PortablePowerGameTests.power(context, STATION, VoltcraftBlocks.POWER_STATION_1024, 0.5);
        station.battery().set(0.37, 0.8, 31.0);
        var registries = context.getLevel().registryAccess();
        PortablePowerBlockEntity copy = new PortablePowerBlockEntity(station.getBlockPos(), station.getBlockState());
        copy.loadWithComponents(station.saveWithoutMetadata(registries), registries);
        BatteryChargerGameTests.between(context, 0.37, 0.37, copy.battery().charge(), "charge");
        BatteryChargerGameTests.between(context, 0.8, 0.8, copy.battery().health(), "health");
        BatteryChargerGameTests.between(context, 31.0, 31.0, copy.battery().temperatureC(), "temperature");
        context.succeed();
    }
}
