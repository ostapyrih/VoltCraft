package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.MainsChargerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.MainsChargerBlockEntity.Status;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A charger on a fuel generator fills battery blocks.
 *
 * <pre>
 *   CHARGER (2,1,1) SOUTH: screws at (2,1,2)     GENERATOR (5,1,1)
 *   FIRST   (2,1,4) SOUTH: (+) (2,1,3), (-) (2,1,5)
 *   SECOND  (2,1,6) SOUTH: (+) (2,1,5), (-) (2,1,7)
 * </pre>
 */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class MainsChargerGameTests {
    private static final BlockPos CHARGER = new BlockPos(2, 1, 1);
    private static final BlockPos GENERATOR = new BlockPos(5, 1, 1);
    private static final BlockPos FIRST = new BlockPos(2, 1, 4);
    private static final BlockPos SECOND = new BlockPos(2, 1, 6);

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void place(GameTestHelper context, BlockPos pos, Block block, Direction facing) {
        context.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    private static BatteryBlockEntity battery(GameTestHelper context, BlockPos pos, Block block, Direction facing, double soc) {
        place(context, pos, block, facing);
        BatteryBlockEntity battery = entity(context, pos);
        setCharge(battery, soc);
        return battery;
    }

    private static void setCharge(BatteryBlockEntity battery, double soc) {
        double[] state = battery.getStateArray();
        state[BatteryElement.STATE_SOC] = soc;
        battery.setStateArray(state);
    }

    private static double chargeAmps(BatteryBlockEntity battery) {
        return -battery.getLastCurrentAmps();
    }

    private static PortableGeneratorBlockEntity supply(GameTestHelper context) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
        place(context, GENERATOR, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, Direction.NORTH);
        PortableGeneratorBlockEntity generator = entity(context, GENERATOR);
        generator.addFuel(100000);
        generator.engine().start();
        place(context, CHARGER, VoltcraftBlocks.BATTERY_CHARGER_MAINS, Direction.SOUTH);
        String problem = TestCords.plugIn(context.getLevel(), (OutletHost) generator, 0, context.absolutePos(CHARGER));
        context.assertTrue(problem == null, "plug goes in, got " + problem);
        return generator;
    }

    /** From the charger to the plus of the first block and from the far end back to its minus. */
    private static void wire(GameTestHelper context, int blocks) {
        int end = 3 + 2 * blocks;
        cable(context, 2, 3);
        for (int z = 5; z <= end; z += 2) {
            cable(context, 2, z);
        }
        cable(context, 1, end);
        for (int z = 3; z <= end; z++) {
            cable(context, 0, z);
        }
        TestWires.lead(context, CHARGER, 2, TestWires.at(2, 1, 2), TestWires.at(2, 1, 3));
        TestWires.lead(context, CHARGER, 3, TestWires.at(2, 1, 2), TestWires.at(1, 1, 2), TestWires.at(0, 1, 2), TestWires.at(0, 1, 3));
    }

    private static void cable(GameTestHelper context, int x, int z) {
        context.setBlock(new BlockPos(x, 1, z), VoltcraftGameTestMod.bareCable);
    }

    private static void assertCharges(GameTestHelper context, Block block, double soc) {
        PortableGeneratorBlockEntity generator = supply(context);
        BatteryBlockEntity battery = battery(context, FIRST, block, Direction.SOUTH, soc);
        wire(context, 1);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        double[] mark = new double[1];
        context.runAtTickTime(160, () -> mark[0] = battery.getStateOfCharge());
        context.runAtTickTime(200, () -> {
            double watts = charger.output().watts();
            double taken = charger.getElectricalDevice().input().reading().watts();
            double expected = Math.min(MainsChargerBlockEntity.MAX_WATTS, MainsChargerBlockEntity.MAX_AMPS * charger.output().volts());
            context.assertTrue(charger.status() == Status.CHARGING, "charging, got " + charger.status());
            // Either the charger is at its rating or the pack is at the voltage it must not exceed.
            context.assertTrue(watts > 0.9 * expected || charger.output().volts() > 0.97 * battery.getFullPackVoltage(),
                block + " gets " + watts + " W of " + expected + " at " + charger.output().volts() + " V");
            context.assertTrue(watts > 300.0 && watts < 1.02 * expected, block + " gets " + watts + " W of " + expected);
            context.assertTrue(taken > watts / 0.95 && taken < 1.02 * (watts / MainsChargerBlockEntity.EFFICIENCY + 5.0),
                "takes " + taken + " W for " + watts);
            context.assertTrue(battery.getStateOfCharge() > mark[0], block + " fills up");
            context.assertTrue(battery.getLastTerminalVoltage() <= battery.getFullPackVoltage() + 0.05,
                "never above full, got " + battery.getLastTerminalVoltage());
            context.assertTrue(generator.getLastDeliveredPowerWatts() > watts, "the generator pays for it");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesLifepo4(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 0.3);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesDeadLifepo4(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 0.0);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesLeadAcid(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 0.1);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesLto(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, 0.1);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesNimh(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_NIMH, 0.1);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesNicd(GameTestHelper context) {
        assertCharges(context, VoltcraftBlocks.BATTERY_BLOCK_NICD, 0.1);
    }

    /** Two empty blocks in series have the voltage of one full one, and are still told apart. */
    @GameTest(template = "empty", timeoutTicks = 240)
    public void testMainsChargesTwoInSeries(GameTestHelper context) {
        supply(context);
        BatteryBlockEntity first = battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LTO, Direction.SOUTH, 0.0);
        BatteryBlockEntity second = battery(context, SECOND, VoltcraftBlocks.BATTERY_BLOCK_LTO, Direction.SOUTH, 0.0);
        wire(context, 2);
        context.runAtTickTime(200, () -> {
            context.assertTrue(chargeAmps(first) > 20.0 && chargeAmps(second) > 20.0,
                "both charge, got " + chargeAmps(first) + " and " + chargeAmps(second) + " A");
            context.succeed();
        });
    }

    /** The one that is full first lets a little current past, so the other fills too. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public void testUnevenPairInSeriesEvensOut(GameTestHelper context) {
        supply(context);
        BatteryBlockEntity first = battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 1.0);
        BatteryBlockEntity second = battery(context, SECOND, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 0.9);
        wire(context, 2);
        context.runAtTickTime(650, () -> {
            context.assertTrue(first.getStateOfCharge() > 0.995 && second.getStateOfCharge() > 0.91,
                "the second catches up, got " + first.getStateOfCharge() + " and " + second.getStateOfCharge());
            context.assertTrue(first.getTemperatureCelsius() < 45.0, "stays cool, got " + first.getTemperatureCelsius());
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public void testMainsChargerStopsWhenFull(GameTestHelper context) {
        supply(context);
        BatteryBlockEntity battery = battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.SOUTH, 0.99);
        wire(context, 1);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        context.runAtTickTime(100, () -> context.assertTrue(chargeAmps(battery) > 0.5, "still charging at 99%, got " + chargeAmps(battery)));
        context.runAtTickTime(650, () -> {
            context.assertTrue(charger.status() == Status.FULL, "full, got " + charger.status() + " at " + battery.getStateOfCharge());
            context.assertTrue(Math.abs(chargeAmps(battery)) < 0.05, "a full pack takes nothing, got " + chargeAmps(battery));
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public void testMainsChargerTopsUpAgain(GameTestHelper context) {
        supply(context);
        BatteryBlockEntity battery = battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LTO, Direction.SOUTH, 1.0);
        wire(context, 1);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        context.runAtTickTime(80, () -> {
            context.assertTrue(charger.status() == Status.FULL, "full at first, got " + charger.status());
            setCharge(battery, 0.98);
        });
        for (int tick = 100; tick < 650; tick += 5) {
            context.runAtTickTime(tick, () -> context.assertTrue(battery.getLastTerminalVoltage() <= 1.003 * battery.getFullPackVoltage(),
                "no overvoltage, got " + battery.getLastTerminalVoltage()));
        }
        context.runAtTickTime(650, () -> {
            context.assertTrue(battery.getStateOfCharge() >= 0.9994, "full again, got " + battery.getStateOfCharge() + " with " + chargeAmps(battery) + " A");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public void testMainsChargerNeedsTheRightCircuit(GameTestHelper context) {
        PortableGeneratorBlockEntity generator = supply(context);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        context.runAtTickTime(50, () -> {
            context.assertTrue(charger.status() == Status.NO_BATTERY && charger.output().volts() < 0.1, "nothing without a battery, got " + charger.status());
            battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 0.5);
            wire(context, 1);
            context.setBlock(new BlockPos(1, 1, 5), Blocks.AIR);
        });
        context.runAtTickTime(80, () -> {
            context.assertTrue(charger.status() == Status.NO_BATTERY, "one wire is no circuit, got " + charger.status());
            battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.NORTH, 0.5);
            cable(context, 1, 5);
        });
        context.runAtTickTime(110, () -> {
            context.assertTrue(charger.status() == Status.REVERSED && charger.output().amps() < 0.1, "swapped wires, got " + charger.status());
            battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.SOUTH, 0.5);
        });
        context.runAtTickTime(190, () -> {
            context.assertTrue(charger.output().amps() > 20.0, "right again, got " + charger.output().amps() + " A, " + charger.status());
            generator.engine().stop(context.getLevel(), generator.getBlockPos());
        });
        context.runAtTickTime(250, () -> {
            BatteryBlockEntity battery = entity(context, FIRST);
            context.assertTrue(charger.status() == Status.NO_SUPPLY, "no supply, got " + charger.status());
            context.assertTrue(Math.abs(chargeAmps(battery)) < 0.01, "the battery does not feed the charger, got " + chargeAmps(battery));
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public void testMainsChargerRefusesTooManyInSeries(GameTestHelper context) {
        supply(context);
        battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.SOUTH, 0.5);
        battery(context, SECOND, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.SOUTH, 0.5);
        wire(context, 2);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        context.runAtTickTime(80, () -> {
            context.assertTrue(charger.status() == Status.TOO_MANY_VOLTS && charger.output().amps() < 0.1, "96 V is too much, got " + charger.status());
            context.succeed();
        });
    }

    /** A bare cable across the screws; the charger goes on by itself once it is gone. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public void testMainsChargerSurvivesAShort(GameTestHelper context) {
        supply(context);
        battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.SOUTH, 0.5);
        wire(context, 1);
        MainsChargerBlockEntity charger = entity(context, CHARGER);
        context.runAtTickTime(100, () -> cable(context, 2, 2));
        context.runAtTickTime(110, () -> {
            context.assertTrue(charger.output().watts() < 100.0, "no power into a short, got " + charger.output().watts());
            context.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
            battery(context, FIRST, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.SOUTH, 0.5);
            wire(context, 1);
        });
        context.runAtTickTime(350, () -> {
            context.assertTrue(charger.output().amps() > 20.0, "charges again, got " + charger.output().amps() + " A, " + charger.status());
            context.succeed();
        });
    }
}
