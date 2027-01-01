package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A whole cable across two screws is a short circuit, and every kind of source answers it in its own way. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ShortCircuitGameTests {
    private static final BlockPos DEVICE = new BlockPos(3, 1, 3);
    /** In front of a device that faces south. */
    private static final BlockPos FRONT = new BlockPos(3, 1, 4);

    private static void clear(GameTestHelper context) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void place(GameTestHelper context, BlockPos pos, Block block, Direction facing) {
        context.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    private static void bare(GameTestHelper context, BlockPos... places) {
        for (BlockPos pos : places) {
            context.setBlock(pos, VoltcraftGameTestMod.bareCable);
        }
    }

    private static void fault(GameTestHelper context, BlockPos pos, int port, DeviceFault expected) {
        DeviceFault got = CircuitProbe.device(GridManager.get(context.getLevel()), GridDevices.of(entity(context, pos))).get(port).fault();
        context.assertTrue(got == expected, "expected " + expected + ", got " + got);
    }

    /**
     * {@code device} faces south with its input screws at (3,1,2). The supply at (3,1,0) feeds them by thin wires:
     * plus from (2,1,2), minus from (4,1,2); {@code breaker} puts one into the plus line.
     */
    private static void feed(GameTestHelper context, Block device, double volts, double hertz, boolean breaker) {
        clear(context);
        place(context, DEVICE, device, Direction.SOUTH);
        BlockPos supply = new BlockPos(3, 1, 0);
        place(context, supply, VoltcraftBlocks.CREATIVE_GENERATOR, Direction.EAST);
        CreativeGeneratorBlockEntity source = entity(context, supply);
        source.setVoltage(volts);
        source.setFrequency(hertz);
        source.setInternalResistance(0.05);
        source.setMaxCurrent(2000.0);
        source.setEnabled(true);
        bare(context, new BlockPos(2, 1, 0), new BlockPos(2, 1, 2), new BlockPos(4, 1, 0), new BlockPos(4, 1, 1), new BlockPos(4, 1, 2));
        if (breaker) {
            place(context, new BlockPos(2, 1, 1), VoltcraftBlocks.CIRCUIT_BREAKER, Direction.SOUTH);
        } else {
            bare(context, new BlockPos(2, 1, 1));
        }
        TestWires.lead(context, DEVICE, 0, new BlockPos(3, 1, 2), new BlockPos(2, 1, 2));
        TestWires.lead(context, DEVICE, 1, new BlockPos(3, 1, 2), new BlockPos(4, 1, 2));
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testGeneratorBreakerOpensOnAShort(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, Direction.NORTH);
        PortableGeneratorBlockEntity generator = entity(context, DEVICE);
        generator.addFuel(100000);
        generator.engine().start();
        bare(context, FRONT);
        context.runAfterDelay(15, () -> {
            context.assertTrue(generator.isBreakerOpen() && generator.isShorted(), "the breaker opens");
            context.assertTrue(generator.isRunning(), "the engine keeps running");
            fault(context, DEVICE, 0, DeviceFault.SHORT_CIRCUIT);
            context.assertTrue(CircuitProbe.wire(GridManager.get(context.getLevel()), context.absolutePos(FRONT)).fault()
                == DeviceFault.SHORT_CIRCUIT, "the meter names the short on the cable too");
            generator.closeBreaker();
        });
        context.runAfterDelay(30, () -> {
            context.assertTrue(generator.isBreakerOpen(), "it opens again while the short is there");
            context.setBlock(FRONT, Blocks.AIR);
            generator.closeBreaker();
        });
        context.runAfterDelay(45, () -> {
            context.assertFalse(generator.isBreakerOpen(), "and stays closed without it");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testThreePhaseGeneratorTripsOnAShort(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.GENERATOR_THREE_PHASE, Direction.NORTH);
        ThreePhaseGeneratorBlockEntity generator = entity(context, DEVICE);
        generator.addFuel(100000);
        generator.engine().start();
        bare(context, FRONT);
        context.runAfterDelay(20, () -> {
            var output = generator.getElectricalDevice().output();
            context.assertTrue(output.isLatched() && output.reading().status() == PortStatus.TRIPPED, "it trips, got " + output.reading());
            fault(context, DEVICE, 0, DeviceFault.SHORT_CIRCUIT);
            context.succeed();
        });
    }

    /** An electronic converter shuts off, tries again and works as soon as the short is gone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testConverterRecoversFromAShort(GameTestHelper context) {
        feed(context, VoltcraftBlocks.CONVERTER_DC, 48.0, 0.0, false);
        AbstractPowerConverterBlockEntity buck = entity(context, DEVICE);
        bare(context, FRONT);
        context.runAfterDelay(60, () -> {
            context.assertTrue(buck.isShorted(), "it notices the short");
            context.assertFalse(buck.isTripped(), "it needs no reset");
            context.assertTrue(buck.getTemperatureCelsius() < 60.0, "it stays cool, got " + buck.getTemperatureCelsius());
            context.assertTrue(context.getBlockState(FRONT).is(VoltcraftGameTestMod.bareCable), "the cable survives");
            context.setBlock(FRONT, Blocks.AIR);
        });
        context.runAfterDelay(130, () -> {
            context.assertFalse(buck.isShorted(), "the short is gone");
            context.assertTrue(buck.getOutputVoltage() > 5.0, "the output is back, got " + buck.getOutputVoltage());
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testInverterTripsOnAShort(GameTestHelper context) {
        feed(context, VoltcraftBlocks.INVERTER_PURE_SINE, 48.0, 0.0, false);
        AbstractPowerConverterBlockEntity inverter = entity(context, DEVICE);
        bare(context, new BlockPos(2, 1, 3));
        // Clear of the supply rail beside it.
        context.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
        TestWires.lead(context, DEVICE, 0, new BlockPos(3, 1, 2), new BlockPos(3, 1, 1), new BlockPos(2, 1, 1));
        context.runAfterDelay(20, () -> {
            context.assertTrue(inverter.isShorted() && inverter.isTripped(), "it trips");
            fault(context, DEVICE, 0, DeviceFault.SHORT_CIRCUIT);
            context.succeed();
        });
    }

    /** Copper and iron have no protection of their own: without a breaker the transformer burns. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public void testTransformerBurnsOutWithoutABreaker(GameTestHelper context) {
        feed(context, VoltcraftBlocks.TRANSFORMER_AC, 230.0, 50.0, false);
        // About 500 A flow in the primary. Thin wires would melt first and save the transformer.
        for (int z = 0; z <= 2; z++) {
            context.setBlock(new BlockPos(2, 1, z), VoltcraftBlocks.COPPER_BUSBAR);
            context.setBlock(new BlockPos(4, 1, z), VoltcraftBlocks.COPPER_BUSBAR);
        }
        context.setBlock(new BlockPos(3, 1, 2), Blocks.AIR);
        TestWires.lead(context, ConductorType.HEAVY_COPPER, DEVICE, 0, new BlockPos(3, 1, 2), new BlockPos(2, 1, 2));
        TestWires.lead(context, ConductorType.HEAVY_COPPER, DEVICE, 1, new BlockPos(3, 1, 2), new BlockPos(4, 1, 2));
        // Nearly 4 kA melt the bar too, so it is renewed until the windings give in.
        context.onEachTick(() -> {
            if (context.getBlockState(FRONT).isAir()) {
                context.setBlock(FRONT, VoltcraftBlocks.COPPER_BUSBAR);
            }
        });
        context.succeedWhen(() -> context.assertBlockPresent(Blocks.AIR, DEVICE));
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testBreakerSavesARectifier(GameTestHelper context) {
        feed(context, VoltcraftBlocks.RECTIFIER_BRIDGE, 230.0, 50.0, true);
        context.setBlock(FRONT, VoltcraftBlocks.COPPER_BUSBAR);
        context.runAfterDelay(40, () -> {
            CircuitBreakerBlockEntity breaker = entity(context, new BlockPos(2, 1, 1));
            context.assertTrue(breaker.isTripped(), "the breaker trips");
            context.assertBlockPresent(VoltcraftBlocks.RECTIFIER_BRIDGE, DEVICE);
            context.succeed();
        });
    }

    /** Lithium cuts the short off and tries again; lead gives all it has and the cable glows. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public void testBatteriesOnAShort(GameTestHelper context) {
        clear(context);
        BlockPos lithium = new BlockPos(1, 1, 3);
        BlockPos lead = new BlockPos(5, 1, 3);
        place(context, lithium, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, Direction.NORTH);
        place(context, lead, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, Direction.NORTH);
        for (int x : new int[]{0, 6}) {
            int column = x == 0 ? 1 : 5;
            bare(context, new BlockPos(column, 1, 2), new BlockPos(x, 1, 2), new BlockPos(x, 1, 3), new BlockPos(x, 1, 4), new BlockPos(column, 1, 4));
        }
        context.runAfterDelay(20, () -> {
            context.assertTrue(((BatteryBlockEntity) entity(context, lithium)).isBmsOpen(), "the lithium pack cuts off");
            context.assertFalse(((BatteryBlockEntity) entity(context, lead)).isBmsOpen(), "lead has nothing that would");
        });
        context.runAfterDelay(200, () -> {
            double celsius = GridManager.get(context.getLevel()).readingAt(context.absolutePos(new BlockPos(6, 1, 3))).temperatureC();
            context.assertTrue(celsius > 300.0, "the cable at the lead battery glows, got " + celsius);
            context.succeed();

        });
    }
}
