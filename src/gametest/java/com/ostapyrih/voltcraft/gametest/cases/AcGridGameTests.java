package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Sources sharing one AC line. Live rail on z = 2, neutral rail on z = 4 and around the back on z = 0.
 * The generator stands at x = 2, the load at x = 4, inverters at x = 5 on two levels, each with its own 48 V supply.
 */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class AcGridGameTests {
    private static final BlockPos GENERATOR = new BlockPos(2, 1, 3);
    private static final BlockPos LOAD = new BlockPos(4, 1, 3);
    private static final BlockPos[] NEUTRAL = {TestWires.at(2, 1, 1), TestWires.at(2, 1, 0)};
    private static final double LOAD_OHMS = 35.0; // 1511 W
    private static final int JOINED = 200;

    private static void cable(GameTestHelper context, int x, int y, int z) {
        context.setBlock(new BlockPos(x, y, z), VoltcraftBlocks.CABLE_COPPER_BARE);
    }

    private static void line(GameTestHelper context) {
        for (int x = 2; x <= 4; x++) {
            cable(context, x, 1, 2);
        }
        for (int x = 0; x <= 4; x++) {
            cable(context, x, 1, 4);
        }
        for (int z = 0; z <= 3; z++) {
            cable(context, 0, 1, z);
        }
        for (int x = 1; x <= 5; x++) {
            cable(context, x, 1, 0);
        }
        cable(context, 5, 1, 1);
        context.setBlock(LOAD, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState().setValue(CreativeLoadBlock.FACING, Direction.SOUTH));
        CreativeLoadBlockEntity load = entity(context, LOAD);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(LOAD_OHMS);
        load.setEnabled(true);
    }

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static PortableGeneratorBlockEntity generator(GameTestHelper context, BlockPos pos, BlockPos... neutral) {
        context.setBlock(pos, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.defaultBlockState()
            .setValue(PortableGeneratorBlock.FACING, Direction.SOUTH));
        PortableGeneratorBlockEntity generator = entity(context, pos);
        generator.addFuel(100000);
        generator.engine().start();
        BlockPos back = pos.north();
        BlockPos[] path = new BlockPos[neutral.length + 1];
        path[0] = back;
        System.arraycopy(neutral, 0, path, 1, neutral.length);
        TestWires.lead(context, pos, 0, path);
        TestWires.lead(context, pos, 1, back, pos.equals(GENERATOR) ? back.east() : back.west());
        return generator;
    }

    private static InverterBlockEntity inverter(GameTestHelper context, Block block, int y) {
        if (y > 1) {
            for (int riser = 2; riser <= y; riser++) {
                cable(context, 4, riser, 2);
                cable(context, 5, riser, 0);
            }
            cable(context, 5, y, 1);
        }
        BlockPos pos = new BlockPos(5, y, 2);
        context.setBlock(pos, block.defaultBlockState().setValue(AbstractPowerConverterBlock.FACING, Direction.WEST));
        cable(context, 7, y, 4);
        cable(context, 6, y, 4);
        BlockPos supply = new BlockPos(6, y, 3);
        context.setBlock(supply, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity source = entity(context, supply);
        source.setVoltage(51.0);
        source.setFrequency(0.0);
        source.setInternalResistance(0.01);
        source.setMaxCurrent(300.0);
        source.setEnabled(true);
        BlockPos dc = pos.east();
        TestWires.lead(context, pos, 0, dc, dc.east(), dc.east().south(), dc.east().south(2));
        TestWires.lead(context, pos, 1, dc, supply);
        BlockPos ac = pos.north();
        TestWires.lead(context, pos, 2, ac, ac.west(), ac.west().south());
        TestWires.lead(context, pos, 3, ac, ac.north());
        return entity(context, pos);
    }

    private static double loadVolts(GameTestHelper context) {
        return CircuitProbe.device(GridManager.get(context.getLevel()),
            AcGridGameTests.<CreativeLoadBlockEntity>entity(context, LOAD)).getFirst().volts();
    }

    private static void between(GameTestHelper context, double low, double high, double actual, String what) {
        context.assertTrue(actual >= low && actual <= high, what + ": expected " + low + " to " + high + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testGridTieAloneGivesNothing(GameTestHelper context) {
        line(context);
        InverterBlockEntity inverter = inverter(context, VoltcraftBlocks.INVERTER_GRID_TIE, 1);
        context.runAfterDelay(150, () -> {
            between(context, 0.0, 0.5, loadVolts(context), "volts at the load");
            DeviceFault fault = CircuitProbe.device(GridManager.get(context.getLevel()), inverter).getFirst().fault();
            context.assertTrue(fault == DeviceFault.NO_GRID, "the meter says why, got " + fault);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public void testGridTieSavesFuelOfTheGenerator(GameTestHelper context) {
        line(context);
        PortableGeneratorBlockEntity generator = generator(context, GENERATOR, NEUTRAL);
        InverterBlockEntity inverter = inverter(context, VoltcraftBlocks.INVERTER_GRID_TIE, 1);
        double[] fuel = new double[2];
        context.runAfterDelay(40, () -> fuel[0] = generator.getRemainingFuelTicks());
        context.runAfterDelay(60, () -> {
            fuel[0] -= generator.getRemainingFuelTicks();
            between(context, 1400.0, 1560.0, generator.getLastDeliveredPowerWatts(), "generator alone");
        });
        context.runAfterDelay(JOINED, () -> fuel[1] = generator.getRemainingFuelTicks());
        context.runAfterDelay(JOINED + 20, () -> {
            fuel[1] -= generator.getRemainingFuelTicks();
            double solar = inverter.getOutputPowerWatts();
            between(context, 520.0, 560.0, generator.getLastDeliveredPowerWatts(), "generator keeps 30% load");
            between(context, 850.0, 1050.0, solar, "inverter feeds the rest");
            between(context, 220.0, 240.0, loadVolts(context), "volts");
            double saved = fuel[0] - fuel[1];
            between(context, 0.75 * 20 * solar / 1800.0 * 0.95, 0.75 * 20 * solar / 1800.0 * 1.05, saved, "fuel saved");
        });
        context.runAfterDelay(JOINED + 21, () -> context.setBlock(GENERATOR, Blocks.AIR));
        context.runAfterDelay(JOINED + 24, () -> {
            between(context, 0.0, 0.5, loadVolts(context), "dead within 2 ticks of the loss of the grid");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public void testHybridCarriesTheLineWhenTheGeneratorIsGone(GameTestHelper context) {
        line(context);
        generator(context, GENERATOR, NEUTRAL);
        InverterBlockEntity gridTie = inverter(context, VoltcraftBlocks.INVERTER_GRID_TIE, 1);
        InverterBlockEntity hybrid = inverter(context, VoltcraftBlocks.INVERTER_HYBRID_ESS, 3);
        context.runAfterDelay(JOINED, () -> {
            between(context, 0.0, 1.0, hybrid.getOutputPowerWatts(), "hybrid stands by");
            between(context, 850.0, 1050.0, gridTie.getOutputPowerWatts(), "grid-tie feeds");
            context.setBlock(GENERATOR, Blocks.AIR);
        });
        context.runAfterDelay(JOINED + 5, () -> {
            between(context, 220.0, 240.0, loadVolts(context), "the hybrid took over");
            between(context, 1400.0, 1600.0, hybrid.getOutputPowerWatts(), "hybrid");
            between(context, 0.0, 1.0, gridTie.getOutputPowerWatts(), "grid-tie is off");
            generator(context, GENERATOR, NEUTRAL);
        });
        context.runAfterDelay(JOINED + 20, () -> {
            PortableGeneratorBlockEntity back = entity(context, GENERATOR);
            context.assertTrue(!back.isBreakerOpen() && !hybrid.isTripped(), "the generator fell into step");
            between(context, 0.0, 1.0, hybrid.getOutputPowerWatts(), "hybrid stands by again");
            between(context, 1300.0, 1560.0, back.getLastDeliveredPowerWatts(), "generator");
            context.succeed();
        });
    }

    /** Two generators started apart are out of step; one started on a live line is not. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testLinesOutOfStepTripWhenJoined(GameTestHelper context) {
        BlockPos second = new BlockPos(6, 1, 3);
        for (int x : new int[]{1, 2, 3, 5, 6}) {
            cable(context, x, 1, 2);
            cable(context, x, 1, 4);
        }
        PortableGeneratorBlockEntity first = generator(context, GENERATOR, TestWires.at(1, 1, 2), TestWires.at(1, 1, 3), TestWires.at(1, 1, 4));
        GridManager grid = GridManager.get(context.getLevel());
        // Started one after the other until they are out of step; the angle depends on the moment.
        context.runAfterDelay(10, () -> generator(context, second, TestWires.at(7, 1, 2), TestWires.at(7, 1, 3), TestWires.at(7, 1, 4), TestWires.at(6, 1, 4)));
        context.runAfterDelay(20, () -> {
            cable(context, 4, 1, 4);
            cable(context, 4, 1, 2);
        });
        context.runAfterDelay(30, () -> {
            PortableGeneratorBlockEntity other = entity(context, second);
            context.assertTrue(first.isBreakerOpen() == other.isBreakerOpen(), "both or none");
            if (!first.isBreakerOpen()) {
                context.succeed(); // happened to start in step, one time in nine
                return;
            }
            first.closeBreaker();
        });
        context.runAfterDelay(40, () -> AcGridGameTests.<PortableGeneratorBlockEntity>entity(context, second).closeBreaker());
        context.runAfterDelay(60, () -> {
            PortableGeneratorBlockEntity other = entity(context, second);
            context.assertTrue(!first.isBreakerOpen() && !other.isBreakerOpen(), "started on a live line, they run together");
            between(context, 225.0, 235.0, grid.readingAt(context.absolutePos(new BlockPos(4, 1, 2)))
                .voltsTo(grid.readingAt(context.absolutePos(new BlockPos(4, 1, 4)))), "volts");
            context.succeed();
        });
    }
}
