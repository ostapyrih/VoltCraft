package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.ElectricalPort;
import com.ostapyrih.voltcraft.api.grid.ElectricalGrid;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.ConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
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

/** Ripple on DC as a device of another mod sees it. The first converter stands at x = 2 and looks east. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class RippleGameTests {
    private static final BlockPos FIRST = new BlockPos(2, 1, 3);

    private static void cables(GameTestHelper context, int[]... places) {
        for (int[] p : places) {
            context.setBlock(new BlockPos(p[0], p[1], p[2]), VoltcraftBlocks.CABLE_COPPER_BARE);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void supply(GameTestHelper context, double volts, double hz, Block converter) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 5, 7)) {
            context.setBlock(pos, Blocks.AIR);
        }
        cables(context, new int[][]{{0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {2, 1, 1}, {2, 1, 2}, {4, 1, 3}});
        BlockPos pos = new BlockPos(1, 1, 1);
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState().setValue(CreativeGeneratorBlock.FACING, Direction.EAST));
        CreativeGeneratorBlockEntity source = entity(context, pos);
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(0.01);
        source.setMaxCurrent(100.0);
        source.setEnabled(true);
        converter(context, FIRST, converter);
        TestWires.lead(context, FIRST, 0, TestWires.at(1, 1, 3), TestWires.at(0, 1, 3));
        TestWires.lead(context, FIRST, 1, TestWires.at(1, 1, 3), TestWires.at(1, 1, 2), TestWires.at(2, 1, 2));
        TestWires.lead(context, FIRST, 2, TestWires.at(3, 1, 3), TestWires.at(4, 1, 3));
    }

    private static void converter(GameTestHelper context, BlockPos pos, Block block) {
        context.setBlock(pos, block.defaultBlockState().setValue(AbstractPowerConverterBlock.FACING, Direction.EAST));
    }

    private static ElectricalPort appliance(GameTestHelper context, BlockPos pos, Appliance kind) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.WEST));
        return RippleGameTests.<ApplianceBlockEntity>entity(context, pos).getElectricalDevice().input();
    }

    private static double ripple(GameTestHelper context, BlockPos cable) {
        return ElectricalGrid.wire(context.getLevel(), context.absolutePos(cable)).orElseThrow().waveform().ripple();
    }

    private static void between(GameTestHelper context, double low, double high, double actual, String what) {
        context.assertTrue(actual >= low && actual <= high, what + ": expected " + low + " to " + high + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testCapacitorsSmoothARectifier(GameTestHelper context) {
        supply(context, 18.2, 50.0, VoltcraftBlocks.RECTIFIER_BRIDGE);
        cables(context, new int[][]{{4, 1, 4}, {4, 1, 5}, {2, 1, 4}, {2, 1, 5}});
        TestWires.lead(context, FIRST, 3, TestWires.at(3, 1, 3), TestWires.at(3, 1, 4), TestWires.at(2, 1, 4));
        ElectricalPort led = appliance(context, new BlockPos(3, 1, 5), Appliance.LED_PANEL);
        context.runAfterDelay(40, () -> {
            context.assertTrue(led.isPowered(), "panel runs, got " + led.reading());
            // 2 A from 10 mF for 10 ms: 2 V of 24 V.
            between(context, 0.07, 0.10, led.reading().waveform().ripple(), "bare rectifier");
            cables(context, new int[][]{{2, 2, 4}, {4, 2, 4}});
            context.setBlock(new BlockPos(3, 2, 4), VoltcraftBlocks.CAPACITOR_BANK.defaultBlockState().setValue(DeviceBlock.FACING, Direction.WEST));
        });
        context.runAfterDelay(80, () -> {
            between(context, 0.004, 0.0099, led.reading().waveform().ripple(), "with a capacitor bank");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testLinearRegulatorCleansUpAfterABuck(GameTestHelper context) {
        supply(context, 24.0, 0.0, VoltcraftBlocks.CONVERTER_DC_BUCK);
        RippleGameTests.<ConverterBlockEntity>entity(context, new BlockPos(2, 1, 3)).setTargetOutputVoltage(10.0);
        BlockPos second = new BlockPos(6, 1, 3);
        converter(context, second, VoltcraftBlocks.REGULATOR_LINEAR_LDO);
        cables(context, new int[][]{{5, 1, 5}, {7, 1, 5}});
        TestWires.lead(context, FIRST, 3, TestWires.at(3, 1, 3), TestWires.at(3, 1, 2), TestWires.at(4, 1, 2), TestWires.at(5, 1, 2), TestWires.at(5, 1, 3), TestWires.at(6, 1, 3));
        TestWires.lead(context, second, 0, TestWires.at(5, 1, 3), TestWires.at(4, 1, 3));
        TestWires.lead(context, second, 2, TestWires.at(7, 1, 3), TestWires.at(7, 1, 4), TestWires.at(7, 1, 5));
        TestWires.lead(context, second, 3, TestWires.at(7, 1, 3), TestWires.at(7, 1, 4), TestWires.at(6, 1, 4), TestWires.at(5, 1, 4), TestWires.at(5, 1, 5));
        ElectricalPort computer = appliance(context, new BlockPos(6, 1, 5), Appliance.MINI_COMPUTER);
        double[] warmth = new double[1];
        context.runAfterDelay(40, () -> warmth[0] = RippleGameTests.<ConverterBlockEntity>entity(context, second)
            .getTemperatureCelsius());
        context.runAfterDelay(80, () -> {
            context.assertTrue(computer.isPowered(), "computer runs, got " + computer.reading());
            between(context, 0.0, 0.0, ripple(context, new BlockPos(0, 1, 3)), "clean source");
            between(context, 0.015, 0.03, ripple(context, new BlockPos(4, 1, 3)), "behind the buck");
            between(context, 1.0e-5, 0.001, computer.reading().waveform().ripple(), "behind the linear regulator");
            ConverterBlockEntity regulator = entity(context, second);
            var ports = CircuitProbe.device(GridManager.get(context.getLevel()), regulator);
            // 10 V down to 5 V: half of the power turns into heat.
            between(context, 1.8, 2.5, ports.getFirst().watts() / -ports.getLast().watts(), "power in against power out");
            context.assertTrue(regulator.getTemperatureCelsius() > warmth[0] + 0.1, "warms up, got " + regulator.getTemperatureCelsius());
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testBatteryHasNoRipple(GameTestHelper context) {
        cables(context, new int[][]{{3, 1, 2}, {3, 1, 4}});
        context.setBlock(new BlockPos(3, 1, 3), VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID.defaultBlockState()
            .setValue(BatteryBlock.FACING, Direction.NORTH));
        context.runAfterDelay(10, () -> {
            between(context, 0.0, 0.0, ripple(context, new BlockPos(3, 1, 2)), "battery");
            context.succeed();
        });
    }
}
