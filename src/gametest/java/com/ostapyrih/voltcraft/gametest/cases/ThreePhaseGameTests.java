package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.ElectricalPort;
import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.grid.ElectricalGrid;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.ThreePhaseRectifierBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Thin wires lead from the generator to four bare ones that run straight up around x = 3, z = 3: L1 south, L2 west, L3 east, neutral north. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ThreePhaseGameTests {
    private static final BlockPos CENTER = new BlockPos(3, 1, 3);
    private static final BlockPos GENERATOR = new BlockPos(6, 1, 5);
    private static final BlockPos BACK = GENERATOR.west();
    private static final BlockPos LAMP = CENTER.above(1);
    private static final BlockPos TOP = CENTER.above(2);

    private static void cable(GameTestHelper context, BlockPos pos) {
        context.setBlock(pos, VoltcraftGameTestMod.bareCable);
    }

    private static ThreePhaseGeneratorBlockEntity supply(GameTestHelper context, int height, Direction... wires) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 5, 7)) {
            context.setBlock(pos, Blocks.AIR);
        }
        for (Direction wire : wires) {
            for (int y = 0; y < height; y++) {
                cable(context, CENTER.relative(wire).above(y));
            }
        }
        context.setBlock(GENERATOR, VoltcraftBlocks.GENERATOR_THREE_PHASE.defaultBlockState()
            .setValue(DeviceBlock.FACING, Direction.EAST));
        ThreePhaseGeneratorBlockEntity generator = entity(context, GENERATOR);
        for (Direction wire : wires) {
            switch (wire) {
                case SOUTH -> TestWires.lead(context, GENERATOR, 0, BACK, TestWires.at(4, 1, 5), TestWires.at(3, 1, 5), TestWires.at(3, 1, 4));
                case WEST -> TestWires.lead(context, GENERATOR, 2, BACK, TestWires.at(4, 1, 5), TestWires.at(3, 1, 5), TestWires.at(2, 1, 5), TestWires.at(2, 1, 4), TestWires.at(2, 1, 3));
                case EAST -> TestWires.lead(context, GENERATOR, 4, BACK, TestWires.at(5, 1, 4), TestWires.at(5, 1, 3), TestWires.at(4, 1, 3));
                default -> TestWires.lead(context, GENERATOR, 1, BACK, TestWires.at(5, 1, 4), TestWires.at(5, 1, 3), TestWires.at(5, 1, 2), TestWires.at(4, 1, 2), TestWires.at(3, 1, 2));
            }
        }
        generator.addFuel(100000);
        generator.engine().start();
        return generator;
    }

    private static ElectricalPort appliance(GameTestHelper context, BlockPos pos, Appliance kind) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.NORTH));
        return ThreePhaseGameTests.<ApplianceBlockEntity>entity(context, pos).getElectricalDevice().input();
    }

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static double neutralAmps(GameTestHelper context) {
        return ElectricalGrid.wire(context.getLevel(), context.absolutePos(CENTER.north())).orElseThrow().amps();
    }

    private static double volts(GameTestHelper context, Direction a, Direction b) {
        return ElectricalGrid.voltsBetween(context.getLevel(), context.absolutePos(CENTER.relative(a)),
            context.absolutePos(CENTER.relative(b))).orElseThrow();
    }

    private static void near(GameTestHelper context, double expected, double tolerance, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= tolerance, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseMotorAndNeutral(GameTestHelper context) {
        ThreePhaseGeneratorBlockEntity generator = supply(context, 3, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
        ElectricalPort motor = appliance(context, TOP, Appliance.THREE_PHASE_MOTOR);
        context.runAfterDelay(30, () -> {
            near(context, 4000.0, 20.0, motor.reading().watts(), "motor watts");
            near(context, 4000.0 / 3.0 / motor.reading().volts(), 0.05, motor.reading().amps(), "amps per line");
            context.assertTrue(motor.phaseOrder() == PhaseOrder.FORWARD, "phase order, got " + motor.phaseOrder());
            near(context, 0.0, 0.01, neutralAmps(context), "neutral with equal loads");
            near(context, 230.0, 3.0, volts(context, Direction.SOUTH, Direction.NORTH), "line to neutral");
            near(context, 400.0, 5.0, volts(context, Direction.SOUTH, Direction.WEST), "line to line");
            near(context, 400.0, 5.0, volts(context, Direction.WEST, Direction.EAST), "line to line");
            context.assertTrue(ElectricalGrid.device(context.getLevel(), context.absolutePos(GENERATOR)).size() == 3, "three lines on the meter");
            ScopeReading scope = ScopeReading.at(GridManager.get(context.getLevel()), context.getLevel(), context.absolutePos(GENERATOR), null, Direction.UP);
            context.assertTrue(scope.volts().size() == 3, "three curves on the oscilloscope");
            double shift = Math.abs(Math.toDegrees(scope.volts().get(1).mul(scope.volts().get(0).conj()).phase()));
            near(context, 120.0, 1.0, shift, "degrees between two lines");
            appliance(context, LAMP, Appliance.HEATER);
        });
        context.runAfterDelay(60, () -> {
            PortReading line1 = generator.getElectricalDevice().output().lines().getFirst();
            // 230 V at 3000 W is more than one line gives beside the motor, so that line sags.
            context.assertTrue(neutralAmps(context) > 4.0, "one load on L1 returns through the neutral, got " + neutralAmps(context));
            near(context, ThreePhaseGeneratorBlockEntity.MAX_AMPS, 0.3, line1.amps(), "L1 at its limit");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testMotorNoticesAMissingLine(GameTestHelper context) {
        supply(context, 3, Direction.SOUTH, Direction.WEST, Direction.EAST);
        ElectricalPort motor = appliance(context, TOP, Appliance.THREE_PHASE_MOTOR);
        context.runAfterDelay(30, () -> {
            context.assertTrue(motor.isPowered(), "runs without its neutral, got " + motor.status());
            near(context, 4000.0, 20.0, motor.reading().watts(), "motor watts");
            context.setBlock(LAMP.east(), Blocks.AIR);
        });
        context.runAfterDelay(45, () -> {
            context.assertTrue(motor.status() == PortStatus.BROWNOUT, "a line is missing, got " + motor.status());
            context.assertTrue(motor.lines().get(2).status() == PortStatus.NO_POWER
                && motor.lines().get(1).status() != PortStatus.NO_POWER, "it is L3, got " + motor.lines());
            context.assertTrue(motor.phaseOrder() == PhaseOrder.NONE, "no order with two lines");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseRectifier(GameTestHelper context) {
        supply(context, 0);
        BlockPos place = TestWires.at(1, 1, 5);
        BlockPos joint = TestWires.at(4, 1, 4);
        context.setBlock(place, VoltcraftBlocks.RECTIFIER_THREE_PHASE.defaultBlockState().setValue(DeviceBlock.FACING, Direction.WEST));
        ThreePhaseRectifierBlockEntity rectifier = entity(context, place);
        cable(context, joint);
        cable(context, joint.west());
        for (int line = 0; line < 2; line++) {
            TestWires.lead(context, GENERATOR, 2 * line, BACK, TestWires.at(4, 1, 5), TestWires.at(3, 1, 5), TestWires.at(2, 1, 5), TestWires.at(1, 1, 5));
        }
        TestWires.lead(context, GENERATOR, 4, BACK, TestWires.at(5, 1, 4), TestWires.at(4, 1, 4));
        TestWires.lead(context, place, 4, TestWires.at(2, 1, 5), TestWires.at(2, 1, 4), TestWires.at(3, 1, 4));
        cable(context, TestWires.at(0, 1, 3));
        cable(context, TestWires.at(0, 1, 1));
        TestWires.lead(context, place, 6, TestWires.at(0, 1, 5), TestWires.at(0, 1, 4), TestWires.at(0, 1, 3));
        TestWires.lead(context, place, 7, TestWires.at(0, 1, 5), TestWires.at(0, 1, 4), TestWires.at(1, 1, 4), TestWires.at(1, 1, 3), TestWires.at(1, 1, 2), TestWires.at(1, 1, 1), TestWires.at(0, 1, 1));
        BlockPos loadPos = TestWires.at(0, 1, 2);
        context.setBlock(loadPos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState().setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = entity(context, loadPos);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(100.0);
        load.setEnabled(true);
        context.runAfterDelay(40, () -> {
            PortReading in = rectifier.getElectricalDevice().input().reading();
            PortReading out = rectifier.getElectricalDevice().output().reading();
            near(context, 535.0, 8.0, out.volts(), "540 V bus under load");
            near(context, out.watts() * 1.013, 20.0, in.watts(), "input pays for the output");
            context.assertTrue(!rectifier.missesLine(), "all lines live");
            context.setBlock(joint, Blocks.AIR);
        });
        context.runAfterDelay(60, () -> {
            double volts = rectifier.getElectricalDevice().output().reading().volts();
            context.assertTrue(volts > 200.0 && volts < 400.0, "two lines give a lower voltage, got " + volts);
            context.succeed();
        });
    }

    // Whether the solver finds the narrow working range after the line is lost depends on the place; five try more of them.
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseRectifierAgain1(GameTestHelper context) {
        testThreePhaseRectifier(context);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseRectifierAgain2(GameTestHelper context) {
        testThreePhaseRectifier(context);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseRectifierAgain3(GameTestHelper context) {
        testThreePhaseRectifier(context);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testThreePhaseRectifierAgain4(GameTestHelper context) {
        testThreePhaseRectifier(context);
    }

    private static TransformerBlockEntity transformer(GameTestHelper context, BlockPos pos, Direction facing) {
        Block block = VoltcraftBlocks.TRANSFORMER_AC;
        context.setBlock(pos, block.defaultBlockState().setValue(AbstractPowerConverterBlock.FACING, facing));
        return entity(context, pos);
    }

    /** Three single-phase transformers make a three-phase one, because each keeps the angle of its line. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testTransformerBankKeepsThePhases(GameTestHelper context) {
        supply(context, 0);
        for (int x = 3; x <= 7; x++) {
            cable(context, TestWires.at(x, 1, 7));
        }
        BlockPos l2 = TestWires.at(4, 1, 5);
        BlockPos l3 = TestWires.at(5, 1, 4);
        cable(context, l2);
        cable(context, l3);
        TestWires.lead(context, GENERATOR, 1, BACK, TestWires.at(5, 1, 6), TestWires.at(5, 1, 7));
        TestWires.lead(context, GENERATOR, 2, BACK, l2);
        TestWires.lead(context, GENERATOR, 4, BACK, l3);
        BlockPos secondPos = TestWires.at(2, 1, 5);
        BlockPos thirdPos = TestWires.at(5, 1, 2);
        TransformerBlockEntity second = transformer(context, secondPos, Direction.WEST);
        TransformerBlockEntity third = transformer(context, thirdPos, Direction.NORTH);
        TestWires.lead(context, secondPos, 0, TestWires.at(3, 1, 5), TestWires.at(4, 1, 5));
        TestWires.lead(context, secondPos, 1, TestWires.at(3, 1, 5), TestWires.at(3, 1, 6), TestWires.at(3, 1, 7));
        TestWires.lead(context, thirdPos, 0, TestWires.at(5, 1, 3), TestWires.at(5, 1, 4));
        TestWires.lead(context, thirdPos, 1, TestWires.at(5, 1, 3), TestWires.at(6, 1, 3), TestWires.at(7, 1, 3), TestWires.at(7, 1, 4), TestWires.at(7, 1, 5), TestWires.at(7, 1, 6), TestWires.at(7, 1, 7));
        context.runAfterDelay(40, () -> {
            context.assertTrue(second.lowVolts() > 23.0 && third.lowVolts() > 23.0, "both transformers work");
            double degrees = Math.toDegrees(Math.IEEEremainder(second.outputPhaseRadians() - third.outputPhaseRadians(), 2.0 * Math.PI));
            near(context, 120.0, 1.0, degrees, "L2 leads L3");
            context.succeed();
        });
    }
}
