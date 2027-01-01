package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.ConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The transformer in both directions, the DC converter up and down, the hybrid inverter charging its battery. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ConversionGameTests {
    private static final BlockPos DEVICE = new BlockPos(3, 1, 3);

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void between(GameTestHelper context, double low, double high, double actual, String what) {
        AcGridGameTests.between(context, low, high, actual, what);
    }

    private static void bare(GameTestHelper context, int... xz) {
        for (int i = 0; i < xz.length; i += 2) {
            AcGridGameTests.cable(context, xz[i], 1, xz[i + 1]);
        }
    }

    /** Feeds terminals {@code first} and the next at (3,1,2) of the device from the north, loads the other two at (3,1,4). */
    private static CreativeGeneratorBlockEntity circuit(GameTestHelper context, int first, double volts, double hertz, double ohms) {
        BlockPos supply = new BlockPos(3, 1, 0);
        context.setBlock(supply, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState().setValue(CreativeGeneratorBlock.FACING, Direction.EAST));
        CreativeGeneratorBlockEntity source = entity(context, supply);
        source.setVoltage(volts);
        source.setFrequency(hertz);
        source.setInternalResistance(0.001);
        source.setMaxCurrent(2000.0);
        source.setEnabled(true);
        bare(context, 2, 0, 2, 1, 2, 2, 4, 0, 4, 1, 4, 2);
        TestWires.lead(context, DEVICE, first, TestWires.at(3, 1, 2), TestWires.at(2, 1, 2));
        TestWires.lead(context, DEVICE, first + 1, TestWires.at(3, 1, 2), TestWires.at(4, 1, 2));
        BlockPos loadPos = new BlockPos(3, 1, 6);
        context.setBlock(loadPos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState().setValue(CreativeLoadBlock.FACING, Direction.EAST));
        CreativeLoadBlockEntity load = entity(context, loadPos);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        load.setEnabled(true);
        bare(context, 2, 4, 2, 5, 2, 6, 4, 4, 4, 5, 4, 6);
        int out = 2 - first;
        TestWires.lead(context, DEVICE, out, TestWires.at(3, 1, 4), TestWires.at(2, 1, 4));
        TestWires.lead(context, DEVICE, out + 1, TestWires.at(3, 1, 4), TestWires.at(4, 1, 4));
        return source;
    }

    private static TransformerBlockEntity transformer(GameTestHelper context, BlockPos pos, Direction facing) {
        context.setBlock(pos, VoltcraftBlocks.TRANSFORMER_AC.defaultBlockState().setValue(AbstractPowerConverterBlock.FACING, facing));
        return entity(context, pos);
    }

    /** 24 V on the small winding give 230 V on the large one; the meter and the window show it that way round. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testTransformerStepsUpToo(GameTestHelper context) {
        TransformerBlockEntity transformer = transformer(context, DEVICE, Direction.NORTH);
        circuit(context, 2, 24.0, 50.0, 200.0);
        context.runAfterDelay(30, () -> {
            context.assertTrue(transformer.isFedFromLow(), "fed from the 24 V side");
            between(context, 218.0, 229.0, transformer.highVolts(), "volts on the large winding");
            between(context, 23.0, 24.0, transformer.getInputVoltage(), "input in the window");
            between(context, 0.80, 0.86, transformer.getEfficiency(), "the iron takes its share of a small load");
            between(context, 235.0, 265.0, transformer.getOutputPowerWatts(), "output");
            context.succeed();
        });
    }

    /** 230 V on the 24 V winding saturates the iron instead of making 2.2 kV. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testTransformerDoesNotMakeKilovolts(GameTestHelper context) {
        TransformerBlockEntity transformer = transformer(context, DEVICE, Direction.NORTH);
        circuit(context, 2, 230.0, 50.0, 100.0);
        context.runAfterDelay(30, () -> {
            between(context, 0.0, 1.0, transformer.highVolts(), "volts on the large winding");
            context.succeed();
        });
    }

    /**
     * Two generators joined by a 24 V line between two transformers. The second one starts on a live line and has to
     * fall into step with the first through both of them.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testGeneratorsKeepStepThroughTransformers(GameTestHelper context) {
        BlockPos left = new BlockPos(2, 1, 3);
        BlockPos right = new BlockPos(4, 1, 3);
        TransformerBlockEntity first = transformer(context, left, Direction.EAST);
        TransformerBlockEntity second = transformer(context, right, Direction.WEST);
        for (int line = 2; line < 4; line++) {
            TestWires.lead(context, left, line, TestWires.at(3, 1, 3), right);
        }
        PortableGeneratorBlockEntity a = joined(context, new BlockPos(2, 1, 6), TestWires.at(2, 1, 5), TestWires.at(1, 1, 5), TestWires.at(1, 1, 4), TestWires.at(1, 1, 3), left);
        context.runAfterDelay(40, () -> {
            between(context, 222.0, 231.0, second.highVolts(), "volts at the far end");
            context.assertTrue(second.isFedFromLow() && !first.isFedFromLow(), "down and up again");
        });
        PortableGeneratorBlockEntity[] b = new PortableGeneratorBlockEntity[1];
        context.runAfterDelay(47, () -> b[0] = joined(context, new BlockPos(4, 1, 6), TestWires.at(4, 1, 5), TestWires.at(5, 1, 5), TestWires.at(5, 1, 4), TestWires.at(5, 1, 3), right));
        context.runAfterDelay(90, () -> {
            context.assertTrue(!a.isBreakerOpen() && !b[0].isBreakerOpen(), "both keep running");
            between(context, -60.0, 120.0, b[0].getLastDeliveredPowerWatts(), "no current between them");
            between(context, 226.0, 232.0, second.highVolts(), "volts");
            context.succeed();
        });
    }

    private static PortableGeneratorBlockEntity joined(GameTestHelper context, BlockPos pos, BlockPos... path) {
        context.setBlock(pos, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.defaultBlockState().setValue(PortableGeneratorBlock.FACING, Direction.SOUTH));
        PortableGeneratorBlockEntity generator = entity(context, pos);
        generator.addFuel(100000);
        generator.engine().start();
        TestWires.lead(context, pos, 0, path);
        TestWires.lead(context, pos, 1, path);
        return generator;
    }

    /** One block for both ways: 12 V up to 24 V, and after a change of the supply 48 V down to them. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testDcConverterGoesUpAndDown(GameTestHelper context) {
        context.setBlock(DEVICE, VoltcraftBlocks.CONVERTER_DC.defaultBlockState().setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        ConverterBlockEntity converter = entity(context, DEVICE);
        converter.setTargetOutputVoltage(24.0);
        CreativeGeneratorBlockEntity source = circuit(context, 0, 12.0, 0.0, 2.4);
        context.runAfterDelay(40, () -> {
            between(context, 23.0, 24.1, converter.getOutputVoltage(), "up from 12 V");
            between(context, 220.0, 242.0, converter.getOutputPowerWatts(), "power");
            between(context, 1.04, 1.08, converter.getInputPowerWatts() / converter.getOutputPowerWatts(), "power in against power out");
            source.setVoltage(48.0);
        });
        context.runAfterDelay(90, () -> {
            between(context, 23.0, 24.1, converter.getOutputVoltage(), "down from 48 V");
            context.succeed();
        });
    }

    /** With a battery instead of a supply, plus on the south side. */
    private static BatteryBlockEntity battery(GameTestHelper context, double charge) {
        BlockPos pos = new BlockPos(6, 1, 3);
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
            context.setBlock(pos, Blocks.AIR);
            context.setBlock(pos, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4.defaultBlockState().setValue(BatteryBlock.FACING, facing));
            BatteryBlockEntity battery = entity(context, pos);
            int south = battery.getTerminalPositions()[0].equals(context.absolutePos(pos.south())) ? 0 : 1;
            if (battery.getTerminalRoles()[south] == TerminalRole.POSITIVE) {
                double[] state = battery.getStateArray();
                state[BatteryElement.STATE_SOC] = charge;
                battery.setStateArray(state);
                return battery;
            }
        }
        throw new IllegalStateException("no way round has plus in the south");
    }

    private static double charge(BatteryBlockEntity battery) {
        return battery.getStateArray()[BatteryElement.STATE_SOC];
    }

    private static InverterBlockEntity hybrid(GameTestHelper context, BatteryBlockEntity battery) {
        InverterBlockEntity hybrid = entity(context, new BlockPos(5, 1, 2));
        hybrid.setNominalInputVoltage(battery.getNominalPackVoltage());
        return hybrid;
    }

    /** The hybrid charges with what the generator has left over, makes room for the house, and takes over afterwards. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public void testHybridChargesFromTheGenerator(GameTestHelper context) {
        AcGridGameTests.line(context);
        CreativeLoadBlockEntity load = entity(context, AcGridGameTests.LOAD);
        load.setEnabled(false);
        PortableGeneratorBlockEntity generator = AcGridGameTests.generator(context, AcGridGameTests.GENERATOR, AcGridGameTests.NEUTRAL);
        AcGridGameTests.inverter(context, VoltcraftBlocks.INVERTER_HYBRID_ESS, 1);
        BatteryBlockEntity battery = battery(context, 0.3);
        InverterBlockEntity hybrid = hybrid(context, battery);
        double[] before = new double[1];
        context.runAfterDelay(150, () -> {
            context.assertTrue(hybrid.isCharging(), "it charges");
            before[0] = charge(battery);
            between(context, 1650.0, 1850.0, generator.getLastDeliveredPowerWatts(), "generator at its rating");
            between(context, 1480.0, 1750.0, hybrid.getInputPowerWatts(), "into the battery");
            between(context, 222.0, 233.0, hybrid.getOutputVoltage(), "line volts in the window");
            load.setEnabled(true);
        });
        context.runAfterDelay(220, () -> {
            context.assertFalse(generator.isBreakerOpen(), "the kettle does not trip the generator");
            context.assertTrue(charge(battery) > before[0], "the charge rises");
            between(context, 222.0, 233.0, AcGridGameTests.loadVolts(context), "volts for the house");
            between(context, 1650.0, 1850.0, generator.getLastDeliveredPowerWatts(), "house and battery together");
            between(context, 150.0, 330.0, hybrid.getInputPowerWatts(), "the rest goes into the battery");
            context.setBlock(AcGridGameTests.GENERATOR, Blocks.AIR);
        });
        context.runAfterDelay(226, () -> {
            context.assertFalse(hybrid.isCharging(), "no charging without a grid");
            between(context, 220.0, 240.0, AcGridGameTests.loadVolts(context), "the hybrid took over");
            context.succeed();
        });
    }

    /** An empty battery opens its protection and the inverter is off; the grid still brings both back. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public void testHybridWakesAnEmptyBattery(GameTestHelper context) {
        AcGridGameTests.line(context);
        AcGridGameTests.generator(context, AcGridGameTests.GENERATOR, AcGridGameTests.NEUTRAL);
        AcGridGameTests.inverter(context, VoltcraftBlocks.INVERTER_HYBRID_ESS, 1);
        BatteryBlockEntity battery = battery(context, 0.0);
        hybrid(context, battery);
        context.runAfterDelay(300, () -> {
            context.assertTrue(charge(battery) > 0.0005, "the charge rises, got " + charge(battery));
            context.succeed();
        });
    }

    /** Full means full: the current ends at float and the generator is relieved. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public void testHybridStopsWhenFull(GameTestHelper context) {
        AcGridGameTests.line(context);
        AcGridGameTests.generator(context, AcGridGameTests.GENERATOR, AcGridGameTests.NEUTRAL);
        AcGridGameTests.inverter(context, VoltcraftBlocks.INVERTER_HYBRID_ESS, 1);
        BatteryBlockEntity battery = battery(context, 0.995);
        InverterBlockEntity hybrid = hybrid(context, battery);
        context.runAfterDelay(1100, () -> {
            context.assertTrue(charge(battery) > 0.998, "full, got " + charge(battery));
            between(context, 0.0, 1.5, hybrid.getChargeAmps(), "current at the end");
            context.succeed();
        });
    }
}
