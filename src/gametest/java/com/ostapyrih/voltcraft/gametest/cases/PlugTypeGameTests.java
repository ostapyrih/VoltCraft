package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Objects;

@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class PlugTypeGameTests {
    private static final BlockPos GENERATOR = new BlockPos(3, 1, 3);
    private static final BlockPos BACK = GENERATOR.south();
    private static final BlockPos DEVICE = new BlockPos(3, 1, 1);

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static ThreePhaseGeneratorBlockEntity generator(GameTestHelper context) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 3, 7)) {
            context.setBlock(pos, Blocks.AIR);
        }
        context.setBlock(GENERATOR, VoltcraftBlocks.GENERATOR_THREE_PHASE.defaultBlockState().setValue(DeviceBlock.FACING, Direction.NORTH));
        ThreePhaseGeneratorBlockEntity generator = entity(context, GENERATOR);
        generator.addFuel(100000);
        generator.engine().start();
        return generator;
    }

    private static ApplianceBlockEntity appliance(GameTestHelper context, BlockPos pos, Appliance kind) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.NORTH));
        return entity(context, pos);
    }

    private static void socket(GameTestHelper context, BlockPos pos, Block block) {
        context.setBlock(pos.below(), Blocks.SMOOTH_STONE);
        context.setBlock(pos, block.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
    }

    private static void plug(GameTestHelper context, BlockPos host, int outlet, BlockPos device, String expected) {
        String result = TestCords.plugIn(context.getLevel(), (OutletHost) entity(context, host), outlet, context.absolutePos(device));
        context.assertTrue(Objects.equals(expected, result), "outlet " + outlet + " of " + host + ": expected " + expected + ", got " + result);
    }

    private static void near(GameTestHelper context, double expected, double tolerance, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= tolerance, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public void testPlugsOnlyFitTheirSockets(GameTestHelper context) {
        generator(context);
        BlockPos small = new BlockPos(5, 1, 2);
        BlockPos big = new BlockPos(5, 1, 1);
        socket(context, small, VoltcraftBlocks.SOCKET_CEE_16);
        socket(context, big, VoltcraftBlocks.SOCKET_CEE_32);
        appliance(context, DEVICE, Appliance.LATHE);
        plug(context, GENERATOR, 0, DEVICE, "wrong_socket");
        plug(context, big, 0, DEVICE, "wrong_socket");
        plug(context, small, 0, DEVICE, null);
        appliance(context, DEVICE, Appliance.PRESS);
        plug(context, GENERATOR, 1, DEVICE, "wrong_socket");
        plug(context, big, 0, DEVICE, null);
        appliance(context, DEVICE, Appliance.KETTLE);
        plug(context, GENERATOR, 1, DEVICE, "wrong_socket");
        plug(context, GENERATOR, 2, DEVICE, null);
        appliance(context, DEVICE, Appliance.RADIO);
        plug(context, GENERATOR, 1, DEVICE, "wrong_socket");
        plug(context, GENERATOR, 0, DEVICE, null);
        context.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testLatheOnTheRedSocketOfTheGenerator(GameTestHelper context) {
        ThreePhaseGeneratorBlockEntity generator = generator(context);
        ApplianceBlockEntity lathe = appliance(context, DEVICE, Appliance.LATHE);
        plug(context, GENERATOR, 1, DEVICE, null);
        context.runAfterDelay(40, () -> {
            var input = lathe.getElectricalDevice().input();
            near(context, 4000.0, 20.0, input.reading().watts(), "lathe watts");
            context.assertTrue(input.phaseOrder() == PhaseOrder.FORWARD, "phase order " + input.phaseOrder());
            for (var line : generator.getElectricalDevice().output().lines()) {
                near(context, 5.8, 0.2, line.amps(), "amps of a line");
            }
            context.succeed();
        });
    }

    /** The kettle and the lathe share L1. Together they want 14 A of it, more than it gives, so the lathe drops out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testKettleOverloadsTheLineOfTheLathe(GameTestHelper context) {
        generator(context);
        BlockPos kettlePos = new BlockPos(5, 1, 1);
        BlockPos radioPos = new BlockPos(1, 1, 1);
        ApplianceBlockEntity radio = appliance(context, radioPos, Appliance.RADIO);
        ApplianceBlockEntity lathe = appliance(context, DEVICE, Appliance.LATHE);
        appliance(context, kettlePos, Appliance.KETTLE);
        plug(context, GENERATOR, 2, radioPos, null);
        plug(context, GENERATOR, 1, DEVICE, null);
        plug(context, GENERATOR, 0, kettlePos, null);
        context.runAfterDelay(40, () -> {
            near(context, 0.0, 1.0, lathe.getElectricalDevice().input().reading().watts(), "lathe beside the kettle");
            context.setBlock(kettlePos, Blocks.AIR);
        });
        context.runAfterDelay(90, () -> {
            near(context, 4000.0, 20.0, lathe.getElectricalDevice().input().reading().watts(), "lathe alone");
            near(context, 30.0, 0.5, radio.getElectricalDevice().input().reading().watts(), "radio watts");
            context.succeed();
        });
    }

    /** Five wires from the generator to the socket on the floor; two of them swapped turn the motor backwards. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testWallSocketForThreePhases(GameTestHelper context) {
        generator(context);
        BlockPos socket = BACK.east(3);
        socket(context, socket, VoltcraftBlocks.SOCKET_CEE_32);
        for (int terminal : new int[]{0, 1, 2, 4}) {
            TestWires.lead(context, GENERATOR, terminal, BACK, BACK.east(), BACK.east(2), socket);
        }
        BlockPos place = socket.north(2);
        ApplianceBlockEntity press = appliance(context, place, Appliance.PRESS);
        plug(context, socket, 0, place, null);
        context.runAfterDelay(40, () -> {
            var input = press.getElectricalDevice().input();
            near(context, 5000.0, 25.0, input.reading().watts(), "press watts");
            context.assertTrue(input.phaseOrder() == PhaseOrder.FORWARD, "phase order " + input.phaseOrder());
            context.succeed();
        });
    }

    /** A kettle in the place of a lathe does not inherit its place in the red socket, nor the other way round. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testAnotherDeviceDoesNotKeepAWrongPlug(GameTestHelper context) {
        ThreePhaseGeneratorBlockEntity generator = generator(context);
        BlockPos other = new BlockPos(5, 1, 1);
        appliance(context, DEVICE, Appliance.LATHE);
        appliance(context, other, Appliance.KETTLE);
        plug(context, GENERATOR, 1, DEVICE, null);
        plug(context, GENERATOR, 2, other, null);
        context.runAfterDelay(20, () -> {
            appliance(context, DEVICE, Appliance.KETTLE);
            appliance(context, other, Appliance.LATHE);
        });
        context.runAfterDelay(50, () -> {
            context.assertTrue(generator.outletBank().plug(1) == null && generator.outletBank().plug(2) == null, "both plugs must be out");
            context.succeed();
        });
    }

    /** A flat plug has no earth and its device no metal case: water around it does no harm. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testFlatPlugDeviceIsDoubleInsulated(GameTestHelper context) {
        generator(context);
        BlockPos radioPos = new BlockPos(1, 1, 2);
        BlockPos kettlePos = new BlockPos(5, 1, 2);
        ApplianceBlockEntity radio = appliance(context, radioPos, Appliance.RADIO);
        appliance(context, kettlePos, Appliance.KETTLE);
        plug(context, GENERATOR, 0, radioPos, null);
        plug(context, GENERATOR, 2, kettlePos, null);
        for (BlockPos wet : new BlockPos[]{radioPos.above(), kettlePos.above()}) {
            context.setBlock(wet, Blocks.WATER);
        }
        context.runAfterDelay(40, () -> {
            near(context, 30.0, 0.5, radio.getElectricalDevice().input().reading().watts(), "radio watts");
            context.assertTrue(ShockHazard.caseFault(context.getLevel(), context.absolutePos(radioPos)) == null, "the radio has no live case");
            context.assertTrue(ShockHazard.caseFault(context.getLevel(), context.absolutePos(kettlePos)) != null, "the wet kettle leaks");
            context.setBlock(radioPos.above(), Blocks.AIR);
            context.setBlock(kettlePos.above(), Blocks.AIR);
            context.succeed();
        });
    }
}
