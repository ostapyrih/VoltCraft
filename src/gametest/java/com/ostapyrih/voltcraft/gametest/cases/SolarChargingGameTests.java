package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ChargeControllerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Current needs a complete loop of real cables, above all when charging from the sun.
 * Blocks are only placed, as a player would.
 *
 * <pre>
 *   PANEL   (1,1,1) NORTH: (-) (1,1,0), (+) (1,1,2)
 *   MPPT    (1,1,3) SOUTH: in+ (1,1,2), in- (2,1,3), out+ (1,1,4), out- (0,1,3)
 *   BATTERY (1,1,5) SOUTH: (+) (1,1,4), (-) (1,1,6)
 * </pre>
 */
public class SolarChargingGameTests {

    private static final BlockPos PANEL = new BlockPos(1, 1, 1);
    private static final BlockPos MPPT = new BlockPos(1, 1, 3);
    private static final BlockPos BATTERY = new BlockPos(1, 1, 5);

    private static final int[][] WIRES = {
        {1, 1, 2},
        {1, 1, 0}, {2, 1, 0}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {2, 1, 3},
        {1, 1, 4},
        {0, 1, 3}, {0, 2, 3}, {0, 2, 4}, {0, 2, 5}, {0, 2, 6}, {0, 1, 6}, {1, 1, 6},
    };

    private static void clear(TestContext context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlockState(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlockState(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static void cable(TestContext context, int... at) {
        context.setBlockState(new BlockPos(at[0], at[1], at[2]), VoltcraftBlocks.CABLE_COPPER_HEAVY);
    }

    private static <T extends BlockEntity> T entity(TestContext context, BlockPos pos, Class<T> type) {
        return type.cast(context.getWorld().getBlockEntity(context.getAbsolutePos(pos)));
    }

    private static SolarPanelBlockEntity placePanel(TestContext context, BlockPos pos) {
        BlockPos abs = context.getAbsolutePos(pos);
        for (int y = abs.getY() + 1; y <= 320; y++) {
            context.getWorld().setBlockState(new BlockPos(abs.getX(), y, abs.getZ()), Blocks.AIR.getDefaultState(), 2);
        }
        context.setBlockState(pos, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.getDefaultState()
            .with(SolarPanelBlock.FACING, Direction.NORTH));
        return entity(context, pos, SolarPanelBlockEntity.class);
    }

    private static ChargeControllerBlockEntity placeController(TestContext context, BlockPos pos, double bank) {
        context.setBlockState(pos, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT.getDefaultState()
            .with(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        ChargeControllerBlockEntity mppt = entity(context, pos, ChargeControllerBlockEntity.class);
        mppt.setTargetOutputVoltage(bank);
        return mppt;
    }

    private static BatteryBlockEntity placeBattery(TestContext context, BlockPos pos, Block block,
                                                   Direction facing, double soc) {
        context.setBlockState(pos, block.getDefaultState().with(BatteryBlock.FACING, facing));
        BatteryBlockEntity battery = entity(context, pos, BatteryBlockEntity.class);
        double[] state = battery.getStateArray();
        state[BatteryElement.STATE_SOC] = soc;
        battery.setStateArray(state);
        return battery;
    }

    /** Amps into the battery: positive while charging. */
    private static double chargeAmps(BatteryBlockEntity battery) {
        return -battery.getLastCurrentAmps();
    }

    private static void wireCharger(TestContext context) {
        for (int[] wire : WIRES) {
            cable(context, wire);
        }
    }

    /** Takes out every single cable of the charging circuit in turn: each one must stop the charge. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 500)
    public void testEveryPanelSideCableIsNeeded(TestContext context) {
        assertEveryCableNeeded(context, 0, 8);
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 500)
    public void testEveryBatterySideCableIsNeeded(TestContext context) {
        assertEveryCableNeeded(context, 8, WIRES.length);
    }

    private static void assertEveryCableNeeded(TestContext context, int from, int to) {
        clear(context);
        placePanel(context, PANEL);
        placeController(context, MPPT, 12.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        wireCharger(context);
        List<String> failures = new ArrayList<>();
        int t = 60;
        for (int[] wire : List.of(WIRES).subList(from, to)) {
            String name = "(" + wire[0] + "," + wire[1] + "," + wire[2] + ")";
            context.runAtTick(t, () -> {
                if (chargeAmps(battery) < 5.0) {
                    failures.add("complete circuit before " + name + " charges at only " + chargeAmps(battery) + " A");
                }
                context.setBlockState(new BlockPos(wire[0], wire[1], wire[2]), Blocks.AIR);
            });
            context.runAtTick(t + 10, () -> {
                if (Math.abs(chargeAmps(battery)) > 0.05) {
                    failures.add("without " + name + " still " + chargeAmps(battery) + " A");
                }
                cable(context, wire);
            });
            t += 50;
        }
        context.runAtTick(t, () -> {
            context.assertTrue(failures.isEmpty(), String.join("; ", failures));
            context.complete();
        });
    }

    private static void assertChargesFromEmpty(TestContext context, Block block, double bank) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, bank);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, block, Direction.SOUTH, 0.0);
        wireCharger(context);
        double[] mark = new double[1];
        context.runAtTick(80, () -> mark[0] = battery.getStateOfCharge());
        context.runAtTick(180, () -> {
            context.assertFalse(mppt.isTripped(), "The controller must not trip on an empty " + block);
            context.assertTrue(battery.getStateOfCharge() > mark[0],
                "An empty " + block + " must take charge, current " + chargeAmps(battery) + " A");
            double watts = chargeAmps(battery) * battery.getLastTerminalVoltage();
            context.assertTrue(watts > 0.7 * panel.getPeakPowerAvailable(),
                "Charging must use the sun: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.assertTrue(watts < 1.02 * panel.getPeakPowerAvailable(),
                "Charging must not create energy: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 220)
    public void testChargesEmptyLifepo4(TestContext context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 48.0);
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 220)
    public void testChargesEmptyLeadAcid(TestContext context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 12.0);
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 220)
    public void testChargesEmptyLto(TestContext context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, 24.0);
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 220)
    public void testChargesEmptyNimh(TestContext context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_NIMH, 24.0);
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 220)
    public void testChargesEmptyNicd(TestContext context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_NICD, 24.0);
    }

    /** A second panel hanging on its (+) wire only must add nothing. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 200)
    public void testPanelOnOneWireAddsNoPower(TestContext context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        placePanel(context, new BlockPos(5, 1, 1));
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, 12.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        wireCharger(context);
        bridgePlus(context);
        context.runAtTick(150, () -> {
            double watts = chargeAmps(battery) * battery.getLastTerminalVoltage();
            double sun = panel.getPeakPowerAvailable();
            context.assertTrue(mppt.getUpstreamAvailableSolarWatts() < 1.02 * sun,
                "Only the wired panel counts: " + mppt.getUpstreamAvailableSolarWatts() + " W of " + sun);
            context.assertTrue(watts > 0.7 * sun && watts < 1.02 * sun, "Charge power " + watts + " W of " + sun);
            context.complete();
        });
    }

    /** (1,1,2) to (5,1,2) at height 3, clear of the (-) column at x=3. */
    private static void bridgePlus(TestContext context) {
        cable(context, 1, 2, 2);
        for (int x = 1; x <= 5; x++) {
            cable(context, x, 3, 2);
        }
        cable(context, 5, 2, 2);
        cable(context, 5, 1, 2);
    }

    /** Two controllers on one panel split its power instead of each taking all of it. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 260)
    public void testTwoControllersShareOnePanel(TestContext context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        placeController(context, MPPT, 12.0);
        placeController(context, new BlockPos(5, 1, 3), 12.0);
        BatteryBlockEntity first = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        BatteryBlockEntity second = placeBattery(context, new BlockPos(5, 1, 5),
            VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 0.5);
        wireCharger(context);
        bridgePlus(context);
        int[][] more = {
            {4, 1, 0}, {5, 1, 0}, {6, 1, 0}, {7, 1, 0}, {7, 1, 1}, {7, 1, 2}, {7, 1, 3}, {6, 1, 3},
            {5, 1, 4}, {4, 1, 3}, {4, 2, 3}, {4, 2, 4}, {4, 2, 5}, {4, 2, 6}, {4, 1, 6}, {5, 1, 6},
        };
        for (int[] wire : more) {
            cable(context, wire);
        }
        context.runAtTick(200, () -> {
            double sun = panel.getPeakPowerAvailable();
            double a = chargeAmps(first) * first.getLastTerminalVoltage();
            double b = chargeAmps(second) * second.getLastTerminalVoltage();
            String got = "charging " + a + " W + " + b + " W from " + sun + " W";
            context.assertTrue(a + b < 1.02 * sun, "Energy from nowhere: " + got);
            context.assertTrue(a > 0.2 * sun && b > 0.2 * sun, "Both must charge: " + got);
            context.complete();
        });
    }

    private static void rails(TestContext context) {
        for (int x = 1; x <= 3; x++) {
            cable(context, x, 1, 0);
            cable(context, x, 1, 2);
        }
    }

    /** A 48 V pack on a ~38 V panel must not discharge through it. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 80)
    public void testBatteryDoesNotDischargeThroughAPanel(TestContext context) {
        clear(context);
        placePanel(context, PANEL);
        BatteryBlockEntity battery = placeBattery(context, new BlockPos(3, 1, 1),
            VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.NORTH, 0.8);
        rails(context);
        context.runAtTick(40, () -> {
            context.assertTrue(Math.abs(chargeAmps(battery)) < 0.05,
                "Battery current into the panel must be zero, got " + chargeAmps(battery));
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 80)
    public void testPanelChargesABatteryDirectly(TestContext context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        BatteryBlockEntity battery = placeBattery(context, new BlockPos(3, 1, 1),
            VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.NORTH, 0.5);
        rails(context);
        context.runAtTick(40, () -> {
            double amps = chargeAmps(battery);
            context.assertTrue(amps > 3.0, "The panel must charge the battery, got " + amps + " A");
            double watts = amps * battery.getLastTerminalVoltage();
            context.assertTrue(watts < 1.02 * panel.getPeakPowerAvailable(),
                "Charging must not create energy: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", skyAccess = true, maxTicks = 80)
    public void testPanelUnderAPanelIsShaded(TestContext context) {
        clear(context);
        SolarPanelBlockEntity lower = placePanel(context, PANEL);
        SolarPanelBlockEntity upper = placePanel(context, PANEL.up(2));
        context.runAtTick(40, () -> {
            context.assertTrue(upper.getPeakPowerAvailable() > 135.0, "The top panel works: "
                + upper.getPeakPowerAvailable());
            context.assertTrue(lower.getPeakPowerAvailable() < 1.0, "The panel below is in its shadow: "
                + lower.getPeakPowerAvailable());
            context.complete();
        });
    }

    /** Source and load side by side: no wires, only (+), only (-), then both. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 120)
    public void testSideBySideDevicesNeedBothWires(TestContext context) {
        clear(context);
        context.setBlockState(PANEL, VoltcraftBlocks.CREATIVE_GENERATOR.getDefaultState()
            .with(CreativeGeneratorBlock.FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity gen = entity(context, PANEL, CreativeGeneratorBlockEntity.class);
        gen.setVoltage(48.0);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
        BlockPos loadPos = new BlockPos(2, 1, 1);
        context.setBlockState(loadPos, VoltcraftBlocks.CREATIVE_LOAD.getDefaultState()
            .with(CreativeLoadBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = entity(context, loadPos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(10.0);

        context.runAtTick(15, () -> {
            assertAmps(context, load, 0.0, "no wires");
            cable(context, 1, 1, 2);
            cable(context, 2, 1, 2);
        });
        context.runAtTick(30, () -> {
            assertAmps(context, load, 0.0, "only the (+) wire");
            context.setBlockState(new BlockPos(1, 1, 2), Blocks.AIR);
            context.setBlockState(new BlockPos(2, 1, 2), Blocks.AIR);
            cable(context, 1, 1, 0);
            cable(context, 2, 1, 0);
        });
        context.runAtTick(45, () -> {
            assertAmps(context, load, 0.0, "only the (-) wire");
            cable(context, 1, 1, 2);
        });
        context.runAtTick(60, () -> {
            assertAmps(context, load, 0.0, "the last cable missing");
            cable(context, 2, 1, 2);
        });
        context.runAtTick(75, () -> {
            assertAmps(context, load, 4.8, "both wires");
            context.complete();
        });
    }

    private static void assertAmps(TestContext context, CreativeLoadBlockEntity load, double expected, String with) {
        context.assertTrue(Math.abs(load.getLastDeliveredCurrent() - expected) < 0.1,
            "With " + with + ": expected " + expected + " A, got " + load.getLastDeliveredCurrent());
    }
}
