package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.EuConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.HandCrankGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.generation.HandCrankGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryRackBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Circuits built the way a player builds them: blocks are only placed, and discovery is
 * left to the placement hooks (no manual attach or island rebuild).
 *
 * <pre>
 *   SOURCE (1,1,1) NORTH: (-) (1,1,0), (+) (1,1,2)
 *   LOAD   (3,1,1) NORTH: (-) (3,1,0), (+) (3,1,2)
 *   (-) rail z=0, (+) rail z=2; (2,1,2) is the slot for the block under test
 * </pre>
 */
public class GridRegressionGameTests {

    private static final BlockPos SOURCE = new BlockPos(1, 1, 1);
    private static final BlockPos LOAD = new BlockPos(3, 1, 1);
    private static final BlockPos SLOT = new BlockPos(2, 1, 2);

    private static void clear(TestContext context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlockState(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 4; y++) {
                    context.setBlockState(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static void cable(TestContext context, int x, int z) {
        context.setBlockState(new BlockPos(x, 1, z), VoltcraftBlocks.CABLE_COPPER_HEAVY);
    }

    private static <T extends BlockEntity> T entity(TestContext context, BlockPos pos, Class<T> type) {
        return type.cast(context.getWorld().getBlockEntity(context.getAbsolutePos(pos)));
    }

    private static CreativeLoadBlockEntity placeLoad(TestContext context, BlockPos pos, double ohms) {
        context.setBlockState(pos, VoltcraftBlocks.CREATIVE_LOAD.getDefaultState()
            .with(CreativeLoadBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = entity(context, pos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        return load;
    }

    private static CreativeGeneratorBlockEntity placeSource(TestContext context, BlockPos pos, double volts) {
        context.setBlockState(pos, VoltcraftBlocks.CREATIVE_GENERATOR.getDefaultState()
            .with(CreativeGeneratorBlock.FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity gen = entity(context, pos, CreativeGeneratorBlockEntity.class);
        gen.setVoltage(volts);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
        return gen;
    }

    /** Lays both rails and puts {@code slot} in the middle of the (+) rail. */
    private static void rails(TestContext context, BlockState slot) {
        cable(context, 1, 0);
        cable(context, 2, 0);
        cable(context, 3, 0);
        cable(context, 1, 2);
        context.setBlockState(SLOT, slot);
        cable(context, 3, 2);
    }

    private static void assertNear(TestContext context, double actual, double expected, double tolerance, String what) {
        context.assertTrue(Math.abs(actual - expected) <= tolerance,
            what + ": expected " + expected + " +- " + tolerance + ", got " + actual);
    }

    private static void assertConducts(TestContext context, BlockState slot) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        placeLoad(context, LOAD, 10.0);
        rails(context, slot);
        context.runAtTick(20, () -> {
            assertNear(context, entity(context, LOAD, CreativeLoadBlockEntity.class).getLastDeliveredCurrent(),
                4.8, 0.2, "Load current through " + slot.getBlock());
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 60)
    public void testBusbarConducts(TestContext context) {
        assertConducts(context, VoltcraftBlocks.COPPER_BUSBAR.getDefaultState());
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 60)
    public void testJunctionBoxConducts(TestContext context) {
        assertConducts(context, VoltcraftBlocks.JUNCTION_BOX.getDefaultState());
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 100)
    public void testKnifeSwitchOpensAndCloses(TestContext context) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.KNIFE_SWITCH.getDefaultState().with(KnifeSwitchBlock.OPEN, true));
        context.runAtTick(15, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current through an open switch");
            context.useBlock(SLOT);
        });
        context.runAtTick(30, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 4.8, 0.2, "Current through a closed switch");
            context.useBlock(SLOT);
        });
        context.runAtTick(45, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current after reopening the switch");
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 100)
    public void testContactorFollowsRedstone(TestContext context) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.CONTACTOR_RELAY.getDefaultState());
        context.runAtTick(15, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current through an unpowered contactor");
            context.setBlockState(SLOT.up(), Blocks.REDSTONE_BLOCK);
        });
        context.runAtTick(30, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 4.8, 0.2, "Current through a powered contactor");
            context.complete();
        });
    }

    /** Two devices touching end to end share one contact instead of shorting both. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 60)
    public void testDirectlyTouchingDevicesFormASeriesContact(TestContext context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        placeLoad(context, new BlockPos(1, 1, 2), 10.0);
        cable(context, 1, 0);
        for (int z = 0; z <= 3; z++) {
            cable(context, 0, z);
        }
        cable(context, 1, 3);
        context.runAtTick(20, () -> {
            assertNear(context, gen.getLastDeliveredCurrent(), 4.8, 0.2, "Source current into a touching load");
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 60)
    public void testHandCrankDeliversPower(TestContext context) {
        clear(context);
        context.setBlockState(SOURCE, VoltcraftBlocks.GENERATOR_HAND_CRANK.getDefaultState()
            .with(HandCrankGeneratorBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.CABLE_COPPER_HEAVY.getDefaultState());
        context.runAtTick(15, () -> {
            HandCrankGeneratorBlockEntity crank = entity(context, SOURCE, HandCrankGeneratorBlockEntity.class);
            crank.crank();
            crank.crank();
        });
        context.runAtTick(18, () -> {
            context.assertTrue(load.getLastMeasuredVoltage() > 5.0,
                "Cranking must energise the load, got " + load.getLastMeasuredVoltage() + " V");
            context.complete();
        });
    }

    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 60)
    public void testRefuellingARunningGeneratorKeepsTheFuel(TestContext context) {
        clear(context);
        context.setBlockState(SOURCE, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.getDefaultState()
            .with(PortableGeneratorBlock.FACING, Direction.NORTH));
        PortableGeneratorBlockEntity gen = entity(context, SOURCE, PortableGeneratorBlockEntity.class);
        context.runAtTick(5, () -> gen.addFuel(1000));
        context.runAtTick(20, () -> gen.addFuel(1600));
        context.runAtTick(30, () -> {
            context.assertTrue(gen.getRemainingFuelTicks() > 2500.0,
                "Fuel added while running must count, got " + gen.getRemainingFuelTicks());
            context.complete();
        });
    }

    /** Four 18650 cells in series drive a load and lose charge doing so. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 100)
    public void testBatteryRackRunsOnItsCells(TestContext context) {
        clear(context);
        context.setBlockState(SOURCE, VoltcraftBlocks.BATTERY_RACK_MODULAR.getDefaultState()
            .with(BatteryRackBlock.FACING, Direction.NORTH));
        BatteryRackBlockEntity rack = entity(context, SOURCE, BatteryRackBlockEntity.class);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 5.0);
        rails(context, VoltcraftBlocks.CABLE_COPPER_HEAVY.getDefaultState());
        for (int i = 0; i < 4; i++) {
            rack.setStack(i, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        }
        context.runAtTick(60, () -> {
            assertNear(context, rack.getStateOfCharge(), 1.0, 0.01, "Displayed charge of four full cells");
            assertNear(context, load.getLastMeasuredVoltage(), 16.4, 0.6, "Voltage of four full cells in series");
            double charge = BatteryCellItem.getCharge(rack.removeStack(0));
            context.assertTrue(charge < 0.9999 && charge > 0.98, "A used cell must lose charge, got " + charge);
            context.complete();
        });
    }

    /** The island must turn AC when its source starts, not only when a block is placed. */
    @GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 100)
    public void testInverterStartedLaterFeedsTheEnergyBridge(TestContext context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        gen.setEnabled(false);
        // Inverter (2,1,4) SOUTH: in+ (2,1,3), in- (3,1,4), out+ (2,1,5), out- (1,1,4).
        context.setBlockState(new BlockPos(2, 1, 4), VoltcraftBlocks.INVERTER_PURE_SINE.getDefaultState()
            .with(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        // Source (+) to in+.
        cable(context, 1, 2);
        cable(context, 2, 2);
        cable(context, 2, 3);
        // Source (-) to in-.
        for (int x = 1; x <= 4; x++) {
            cable(context, x, 0);
        }
        for (int z = 1; z <= 4; z++) {
            cable(context, 4, z);
        }
        cable(context, 3, 4);
        // Bridge (2,1,6) SOUTH: in+ (2,1,5), in- (3,1,6) needs out- from (1,1,4), looped over z=7.
        context.setBlockState(new BlockPos(2, 1, 6), VoltcraftBlocks.CONVERTER_EU.getDefaultState()
            .with(EuConverterBlock.FACING, Direction.SOUTH));
        cable(context, 2, 5);
        cable(context, 1, 4);
        cable(context, 0, 4);
        for (int z = 5; z <= 7; z++) {
            cable(context, 0, z);
        }
        cable(context, 1, 7);
        cable(context, 2, 7);
        cable(context, 3, 7);
        cable(context, 3, 6);

        context.runAtTick(20, () -> gen.setEnabled(true));
        context.runAtTick(60, () -> {
            EuConverterBlockEntity bridge = entity(context, new BlockPos(2, 1, 6), EuConverterBlockEntity.class);
            assertNear(context, bridge.getInputVoltage(), 230.0, 20.0, "Bridge input voltage");
            assertNear(context, bridge.getInputFrequency(), 50.0, 0.1, "Bridge input frequency");
            context.assertTrue(bridge.getTotalEuGenerated() > 0, "The bridge must convert energy");
            context.complete();
        });
    }
}
