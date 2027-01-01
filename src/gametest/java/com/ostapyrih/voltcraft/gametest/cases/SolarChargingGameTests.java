package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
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
import com.ostapyrih.voltcraft.simulation.generation.MPPTLogic;
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.ArrayList;
import java.util.List;

/**
 * Current needs a complete loop of real cables, above all when charging from the sun.
 * Blocks are only placed, as a player would.
 *
 * <pre>
 *   PANEL   (0,1,1) NORTH: (-) (0,1,0), (+) (0,1,2)
 *   MPPT    (1,1,3) SOUTH: input screws at (1,1,2), output screws at (1,1,4)
 *   BATTERY (1,1,6) SOUTH: (+) (1,1,5), (-) (1,1,7)
 * </pre>
 */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class SolarChargingGameTests {

    private static final BlockPos PANEL = new BlockPos(0, 1, 1);
    private static final BlockPos MPPT = new BlockPos(1, 1, 3);
    private static final BlockPos BATTERY = new BlockPos(1, 1, 6);

    private static final int[][] CABLES = {
        {0, 1, 2}, {0, 1, 0}, {1, 1, 0}, {2, 1, 0}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2},
        {1, 1, 5}, {0, 1, 6}, {0, 1, 7}, {1, 1, 7},
    };
    private static final int[][] THIN_WIRES = {{1, 1, 2}, {2, 1, 2}, {1, 1, 4}, {0, 1, 4}, {0, 1, 5}};

    private static void clear(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static void cable(GameTestHelper context, int... at) {
        context.setBlock(new BlockPos(at[0], at[1], at[2]), VoltcraftGameTestMod.bareCable);
    }

    private static <T extends BlockEntity> T entity(GameTestHelper context, BlockPos pos, Class<T> type) {
        return type.cast(context.getLevel().getBlockEntity(context.absolutePos(pos)));
    }

    private static SolarPanelBlockEntity placePanel(GameTestHelper context, BlockPos pos) {
        BlockPos abs = context.absolutePos(pos);
        for (int y = abs.getY() + 1; y <= 320; y++) {
            context.getLevel().setBlock(new BlockPos(abs.getX(), y, abs.getZ()), Blocks.AIR.defaultBlockState(), 2);
        }
        context.setBlock(pos, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(SolarPanelBlock.FACING, Direction.SOUTH));
        return entity(context, pos, SolarPanelBlockEntity.class);
    }

    private static ChargeControllerBlockEntity placeController(GameTestHelper context, BlockPos pos, double bank) {
        context.setBlock(pos, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        ChargeControllerBlockEntity mppt = entity(context, pos, ChargeControllerBlockEntity.class);
        mppt.setTargetOutputVoltage(bank);
        return mppt;
    }

    private static BatteryBlockEntity placeBattery(GameTestHelper context, BlockPos pos, Block block,
                                                   Direction facing, double soc) {
        context.setBlock(pos, block.defaultBlockState().setValue(BatteryBlock.FACING, facing));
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

    private static void wireCharger(GameTestHelper context) {
        for (int[] wire : CABLES) {
            cable(context, wire);
        }
        TestWires.lead(context, MPPT, 0, TestWires.at(1, 1, 2), TestWires.at(0, 1, 2));
        TestWires.lead(context, MPPT, 1, TestWires.at(1, 1, 2), TestWires.at(2, 1, 2), TestWires.at(3, 1, 2));
        TestWires.lead(context, MPPT, 2, TestWires.at(1, 1, 4), TestWires.at(1, 1, 5));
        TestWires.lead(context, MPPT, 3, TestWires.at(1, 1, 4), TestWires.at(0, 1, 4), TestWires.at(0, 1, 5), TestWires.at(0, 1, 6));
    }

    /** Takes out every single cable of the charging circuit in turn: each one must stop the charge. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 500)
    public void testEveryPanelSideCableIsNeeded(GameTestHelper context) {
        assertEveryWireNeeded(context, CABLES, 0, 7);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 500)
    public void testEveryBatterySideCableIsNeeded(GameTestHelper context) {
        assertEveryWireNeeded(context, CABLES, 7, CABLES.length);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 500)
    public void testEveryThinWireIsNeeded(GameTestHelper context) {
        assertEveryWireNeeded(context, THIN_WIRES, 0, THIN_WIRES.length);
    }

    private static void assertEveryWireNeeded(GameTestHelper context, int[][] wires, int from, int to) {
        clear(context);
        placePanel(context, PANEL);
        placeController(context, MPPT, 12.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        wireCharger(context);
        List<String> failures = new ArrayList<>();
        int t = 60;
        for (int[] wire : List.of(wires).subList(from, to)) {
            String name = "(" + wire[0] + "," + wire[1] + "," + wire[2] + ")";
            context.runAtTickTime(t, () -> {
                if (chargeAmps(battery) < 5.0) {
                    failures.add("complete circuit before " + name + " charges at only " + chargeAmps(battery) + " A");
                }
                context.setBlock(new BlockPos(wire[0], wire[1], wire[2]), Blocks.AIR);
            });
            context.runAtTickTime(t + 10, () -> {
                if (Math.abs(chargeAmps(battery)) > 0.05) {
                    failures.add("without " + name + " still " + chargeAmps(battery) + " A");
                }
                wireCharger(context);
            });
            t += 50;
        }
        context.runAtTickTime(t, () -> {
            context.assertTrue(failures.isEmpty(), String.join("; ", failures));
            context.succeed();
        });
    }

    private static void assertChargesFromEmpty(GameTestHelper context, Block block, double bank) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, bank);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, block, Direction.SOUTH, 0.0);
        wireCharger(context);
        double[] mark = new double[1];
        context.runAtTickTime(80, () -> mark[0] = battery.getStateOfCharge());
        context.runAtTickTime(180, () -> {
            context.assertFalse(mppt.isTripped(), "The controller must not trip on an empty " + block);
            context.assertTrue(battery.getStateOfCharge() > mark[0],
                "An empty " + block + " must take charge, current " + chargeAmps(battery) + " A");
            double watts = chargeAmps(battery) * battery.getLastTerminalVoltage();
            context.assertTrue(watts > 0.7 * panel.getPeakPowerAvailable(),
                "Charging must use the sun: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.assertTrue(watts < 1.02 * panel.getPeakPowerAvailable(),
                "Charging must not create energy: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 220)
    public void testChargesEmptyLifepo4(GameTestHelper context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 48.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 220)
    public void testChargesEmptyLeadAcid(GameTestHelper context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 12.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 220)
    public void testChargesEmptyLto(GameTestHelper context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, 24.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 220)
    public void testChargesEmptyNimh(GameTestHelper context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_NIMH, 24.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 220)
    public void testChargesEmptyNicd(GameTestHelper context) {
        assertChargesFromEmpty(context, VoltcraftBlocks.BATTERY_BLOCK_NICD, 24.0);
    }

    /** A full pack takes nothing, whatever its chemistry, and the controller settles in Float. */
    private static void assertFullTakesNothing(GameTestHelper context, Block block, double bank) {
        clear(context);
        placePanel(context, PANEL);
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, bank);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, block, Direction.SOUTH, 1.0);
        wireCharger(context);
        for (int tick = 20; tick <= 160; tick += 5) {
            context.runAtTickTime(tick, () -> context.assertTrue(Math.abs(battery.getLastCurrentAmps()) < 0.01,
                "A full " + block + " must take no current, got " + chargeAmps(battery) + " A"));
        }
        context.runAtTickTime(165, () -> {
            context.assertTrue(mppt.getMpptLogic().getStage() == MPPTLogic.ChargeStage.FLOAT,
                "A full bank means Float, got " + mppt.getMpptLogic().getStage());
            context.assertFalse(mppt.isTripped(), "A full bank must not trip the controller");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testFullLifepo4TakesNothing(GameTestHelper context) {
        assertFullTakesNothing(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 48.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testFullLeadAcidTakesNothing(GameTestHelper context) {
        assertFullTakesNothing(context, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 12.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testFullLtoTakesNothing(GameTestHelper context) {
        assertFullTakesNothing(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, 24.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testFullNimhTakesNothing(GameTestHelper context) {
        assertFullTakesNothing(context, VoltcraftBlocks.BATTERY_BLOCK_NIMH, 24.0);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testFullNicdTakesNothing(GameTestHelper context) {
        assertFullTakesNothing(context, VoltcraftBlocks.BATTERY_BLOCK_NICD, 24.0);
    }

    /** The last percent: the pack never sees more than its limit, the current fades, Float follows. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 520)
    public void testChargeFinishesAndStops(GameTestHelper context) {
        clear(context);
        placePanel(context, PANEL);
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, 48.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4,
            Direction.SOUTH, 0.9975);
        wireCharger(context);
        double[] bulk = new double[1];
        for (int tick = 20; tick <= 500; tick += 5) {
            context.runAtTickTime(tick, () -> {
                bulk[0] = Math.max(bulk[0], chargeAmps(battery));
                context.assertTrue(battery.getLastTerminalVoltage() <= battery.getFullPackVoltage() + 0.01,
                    "Overvoltage at the pack: " + battery.getLastTerminalVoltage());
            });
        }
        context.runAtTickTime(501, () -> {
            context.assertTrue(bulk[0] > 1.0, "The pack must have charged, peak " + bulk[0] + " A");
            context.assertTrue(battery.getStateOfCharge() >= 0.998, "Must finish, SoC " + battery.getStateOfCharge());
            context.assertTrue(Math.abs(battery.getLastCurrentAmps()) < 0.01,
                "Then stop, got " + chargeAmps(battery) + " A");
            context.assertTrue(mppt.getMpptLogic().getStage() == MPPTLogic.ChargeStage.FLOAT, "Float after charging");
            context.succeed();
        });
    }

    /** With a full bank the sun carries the load and the bank stays full. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testSunCarriesLoadOfFullBank(GameTestHelper context) {
        clear(context);
        placePanel(context, PANEL);
        placeController(context, MPPT, 48.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4,
            Direction.SOUTH, 1.0);
        wireCharger(context);
        // Load across the battery rails: (+) taken from (1,1,5) east, (-) from (1,1,7) east.
        for (int[] at : new int[][] {{2, 1, 5}, {3, 1, 5}, {2, 1, 7}, {3, 1, 7}}) {
            cable(context, at);
        }
        BlockPos loadPos = new BlockPos(3, 1, 6);
        context.setBlock(loadPos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.SOUTH));
        CreativeLoadBlockEntity load = entity(context, loadPos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
        load.setTargetValue(60.0);
        load.setEnabled(true);
        context.runAtTickTime(180, () -> {
            context.assertTrue(Math.abs(load.getLastDeliveredPower()) > 55.0,
                "The load must run, got " + load.getLastDeliveredPower() + " W");
            context.assertTrue(Math.abs(battery.getLastCurrentAmps()) < 0.3,
                "The sun must carry the load, battery gives " + battery.getLastCurrentAmps() + " A");
            context.assertTrue(battery.getStateOfCharge() > 0.999, "The bank must stay full");
            context.succeed();
        });
    }

    /** A second panel hanging on its (+) wire only must add nothing. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 200)
    public void testPanelOnOneWireAddsNoPower(GameTestHelper context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        placePanel(context, new BlockPos(5, 1, 1));
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, 12.0);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        wireCharger(context);
        bridgePlus(context);
        context.runAtTickTime(150, () -> {
            double watts = chargeAmps(battery) * battery.getLastTerminalVoltage();
            double sun = panel.getPeakPowerAvailable();
            context.assertTrue(mppt.getUpstreamAvailableSolarWatts() < 1.02 * sun,
                "Only the wired panel counts: " + mppt.getUpstreamAvailableSolarWatts() + " W of " + sun);
            context.assertTrue(watts > 0.7 * sun && watts < 1.02 * sun, "Charge power " + watts + " W of " + sun);
            context.succeed();
        });
    }

    /** (0,1,2) to (5,1,2) at height 3, clear of the (-) column at x=3. */
    private static void bridgePlus(GameTestHelper context) {
        cable(context, 0, 2, 2);
        for (int x = 0; x <= 5; x++) {
            cable(context, x, 3, 2);
        }
        cable(context, 5, 2, 2);
        cable(context, 5, 1, 2);
    }

    /** Two controllers on one panel split its power instead of each taking all of it. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 260)
    public void testTwoControllersShareOnePanel(GameTestHelper context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        placeController(context, MPPT, 12.0);
        BlockPos secondMppt = new BlockPos(6, 1, 3);
        placeController(context, secondMppt, 12.0);
        BatteryBlockEntity first = placeBattery(context, BATTERY, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID,
            Direction.SOUTH, 0.5);
        BatteryBlockEntity second = placeBattery(context, new BlockPos(6, 1, 6),
            VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 0.5);
        wireCharger(context);
        bridgePlus(context);
        for (int[] wire : new int[][]{{4, 1, 0}, {5, 1, 0}, {6, 1, 0}, {7, 1, 0}, {7, 1, 1}, {7, 1, 2},
            {6, 1, 5}, {5, 1, 6}, {5, 1, 7}, {6, 1, 7}}) {
            cable(context, wire);
        }
        TestWires.lead(context, secondMppt, 0, TestWires.at(6, 1, 2), TestWires.at(5, 1, 2));
        TestWires.lead(context, secondMppt, 1, TestWires.at(6, 1, 2), TestWires.at(7, 1, 2));
        TestWires.lead(context, secondMppt, 2, TestWires.at(6, 1, 4), TestWires.at(6, 1, 5));
        TestWires.lead(context, secondMppt, 3, TestWires.at(6, 1, 4), TestWires.at(5, 1, 4), TestWires.at(5, 1, 5), TestWires.at(5, 1, 6));
        context.runAtTickTime(200, () -> {
            double sun = panel.getPeakPowerAvailable();
            double a = chargeAmps(first) * first.getLastTerminalVoltage();
            double b = chargeAmps(second) * second.getLastTerminalVoltage();
            String got = "charging " + a + " W + " + b + " W from " + sun + " W";
            context.assertTrue(a + b < 1.02 * sun, "Energy from nowhere: " + got);
            context.assertTrue(a > 0.2 * sun && b > 0.2 * sun, "Both must charge: " + got);
            context.succeed();
        });
    }

    private static void rails(GameTestHelper context) {
        for (int x = 0; x <= 3; x++) {
            cable(context, x, 1, 0);
            cable(context, x, 1, 2);
        }
    }

    /** A 48 V pack on a ~38 V panel must not discharge through it. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 80)
    public void testBatteryDoesNotDischargeThroughAPanel(GameTestHelper context) {
        clear(context);
        placePanel(context, PANEL);
        BatteryBlockEntity battery = placeBattery(context, new BlockPos(3, 1, 1),
            VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.NORTH, 0.8);
        rails(context);
        context.runAtTickTime(40, () -> {
            context.assertTrue(Math.abs(chargeAmps(battery)) < 0.05,
                "Battery current into the panel must be zero, got " + chargeAmps(battery));
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 80)
    public void testPanelChargesABatteryDirectly(GameTestHelper context) {
        clear(context);
        SolarPanelBlockEntity panel = placePanel(context, PANEL);
        BatteryBlockEntity battery = placeBattery(context, new BlockPos(3, 1, 1),
            VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.NORTH, 0.5);
        rails(context);
        context.runAtTickTime(40, () -> {
            double amps = chargeAmps(battery);
            context.assertTrue(amps > 3.0, "The panel must charge the battery, got " + amps + " A");
            double watts = amps * battery.getLastTerminalVoltage();
            context.assertTrue(watts < 1.02 * panel.getPeakPowerAvailable(),
                "Charging must not create energy: " + watts + " W of " + panel.getPeakPowerAvailable());
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 80)
    public void testPanelUnderAPanelIsShaded(GameTestHelper context) {
        clear(context);
        SolarPanelBlockEntity lower = placePanel(context, PANEL);
        SolarPanelBlockEntity upper = placePanel(context, PANEL.above(2));
        context.runAtTickTime(40, () -> {
            context.assertTrue(upper.getPeakPowerAvailable() > 135.0, "The top panel works: "
                + upper.getPeakPowerAvailable());
            context.assertTrue(lower.getPeakPowerAvailable() < 1.0, "The panel below is in its shadow: "
                + lower.getPeakPowerAvailable());
            context.succeed();
        });
    }

    /** Source and load side by side: no wires, only (+), only (-), then both. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public void testSideBySideDevicesNeedBothWires(GameTestHelper context) {
        clear(context);
        BlockPos source = new BlockPos(1, 1, 1);
        context.setBlock(source, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity gen = entity(context, source, CreativeGeneratorBlockEntity.class);
        gen.setVoltage(48.0);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
        BlockPos loadPos = new BlockPos(2, 1, 1);
        context.setBlock(loadPos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = entity(context, loadPos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(10.0);

        context.runAtTickTime(15, () -> {
            assertAmps(context, load, 0.0, "no wires");
            cable(context, 1, 1, 2);
            cable(context, 2, 1, 2);
        });
        context.runAtTickTime(30, () -> {
            assertAmps(context, load, 0.0, "only the (+) wire");
            context.setBlock(new BlockPos(1, 1, 2), Blocks.AIR);
            context.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
            cable(context, 1, 1, 0);
            cable(context, 2, 1, 0);
        });
        context.runAtTickTime(45, () -> {
            assertAmps(context, load, 0.0, "only the (-) wire");
            cable(context, 1, 1, 2);
        });
        context.runAtTickTime(60, () -> {
            assertAmps(context, load, 0.0, "the last cable missing");
            cable(context, 2, 1, 2);
        });
        context.runAtTickTime(75, () -> {
            assertAmps(context, load, 4.8, "both wires");
            context.succeed();
        });
    }

    private static void assertAmps(GameTestHelper context, CreativeLoadBlockEntity load, double expected, String with) {
        context.assertTrue(Math.abs(load.getLastDeliveredCurrent() - expected) < 0.1,
            "With " + with + ": expected " + expected + " A, got " + load.getLastDeliveredCurrent());
    }
    /** Charges to the very end, also with a load on the same wires, and never above the limit of the pack. */
    private static void assertFills(GameTestHelper context, Block block, double bank, double from, boolean wasFull, double loadWatts, int ticks) {
        clear(context);
        placePanel(context, PANEL);
        ChargeControllerBlockEntity mppt = placeController(context, MPPT, bank);
        BatteryBlockEntity battery = placeBattery(context, BATTERY, block, Direction.SOUTH, wasFull ? 1.0 : from);
        wireCharger(context);
        if (loadWatts > 0.0) {
            for (int[] at : new int[][] {{2, 1, 5}, {3, 1, 5}, {2, 1, 7}, {3, 1, 7}}) {
                cable(context, at);
            }
            BlockPos loadPos = new BlockPos(3, 1, 6);
            context.setBlock(loadPos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
                .setValue(CreativeLoadBlock.FACING, Direction.SOUTH));
            CreativeLoadBlockEntity load = entity(context, loadPos, CreativeLoadBlockEntity.class);
            load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
            load.setTargetValue(loadWatts);
            load.setEnabled(true);
        }
        if (wasFull) {
            context.runAtTickTime(60, () -> {
                context.assertTrue(mppt.getMpptLogic().getStage() == MPPTLogic.ChargeStage.FLOAT, "full at first");
                double[] state = battery.getStateArray();
                state[BatteryElement.STATE_SOC] = from;
                battery.setStateArray(state);
            });
        }
        double[] most = new double[1];
        for (int tick = 80; tick < ticks; tick += 5) {
            context.runAtTickTime(tick, () -> {
                most[0] = Math.max(most[0], battery.getStateOfCharge());
                context.assertTrue(battery.getLastTerminalVoltage() <= 1.003 * battery.getFullPackVoltage(),
                    "Overvoltage at the pack: " + battery.getLastTerminalVoltage());
            });
        }
        context.runAtTickTime(ticks, () -> {
            context.assertTrue(most[0] >= 0.9994, "Must fill up, got " + most[0] + " with " + chargeAmps(battery) + " A");
            context.succeed();
        });
    }

    /** A night's use must not leave the bank at 97% for good. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 1100)
    public void testFullLeadAcidIsToppedUpAgain(GameTestHelper context) {
        assertFills(context, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 12.0, 0.987, true, 0.0, 1050);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 800)
    public void testFullLtoIsToppedUpAgain(GameTestHelper context) {
        assertFills(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, 24.0, 0.982, true, 0.0, 750);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 800)
    public void testNicdFillsUpBesideALoad(GameTestHelper context) {
        assertFills(context, VoltcraftBlocks.BATTERY_BLOCK_NICD, 24.0, 0.98, false, 60.0, 750);
    }
}
