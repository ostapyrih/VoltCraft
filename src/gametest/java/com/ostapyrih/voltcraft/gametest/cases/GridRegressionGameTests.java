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
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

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
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class GridRegressionGameTests {

    private static final BlockPos SOURCE = new BlockPos(1, 1, 1);
    private static final BlockPos LOAD = new BlockPos(3, 1, 1);
    private static final BlockPos SLOT = new BlockPos(2, 1, 2);

    private static void clear(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 4; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static void cable(GameTestHelper context, int x, int z) {
        context.setBlock(new BlockPos(x, 1, z), VoltcraftBlocks.CABLE_COPPER_HEAVY);
    }

    private static <T extends BlockEntity> T entity(GameTestHelper context, BlockPos pos, Class<T> type) {
        return type.cast(context.getLevel().getBlockEntity(context.absolutePos(pos)));
    }

    private static CreativeLoadBlockEntity placeLoad(GameTestHelper context, BlockPos pos, double ohms) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = entity(context, pos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        return load;
    }

    private static CreativeGeneratorBlockEntity placeSource(GameTestHelper context, BlockPos pos, double volts) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity gen = entity(context, pos, CreativeGeneratorBlockEntity.class);
        gen.setVoltage(volts);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
        return gen;
    }

    /** Lays both rails and puts {@code slot} in the middle of the (+) rail. */
    private static void rails(GameTestHelper context, BlockState slot) {
        cable(context, 1, 0);
        cable(context, 2, 0);
        cable(context, 3, 0);
        cable(context, 1, 2);
        context.setBlock(SLOT, slot);
        cable(context, 3, 2);
    }

    private static void assertNear(GameTestHelper context, double actual, double expected, double tolerance, String what) {
        context.assertTrue(Math.abs(actual - expected) <= tolerance,
            what + ": expected " + expected + " +- " + tolerance + ", got " + actual);
    }

    private static void assertConducts(GameTestHelper context, BlockState slot) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        placeLoad(context, LOAD, 10.0);
        rails(context, slot);
        context.runAtTickTime(20, () -> {
            assertNear(context, entity(context, LOAD, CreativeLoadBlockEntity.class).getLastDeliveredCurrent(),
                4.8, 0.2, "Load current through " + slot.getBlock());
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testBusbarConducts(GameTestHelper context) {
        assertConducts(context, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState());
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testJunctionBoxConducts(GameTestHelper context) {
        assertConducts(context, VoltcraftBlocks.JUNCTION_BOX.defaultBlockState());
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testKnifeSwitchOpensAndCloses(GameTestHelper context) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.KNIFE_SWITCH.defaultBlockState().setValue(KnifeSwitchBlock.OPEN, true));
        context.runAtTickTime(15, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current through an open switch");
            context.useBlock(SLOT);
        });
        context.runAtTickTime(30, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 4.8, 0.2, "Current through a closed switch");
            context.useBlock(SLOT);
        });
        context.runAtTickTime(45, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current after reopening the switch");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testContactorFollowsRedstone(GameTestHelper context) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.CONTACTOR_RELAY.defaultBlockState());
        context.runAtTickTime(15, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 0.0, 0.01, "Current through an unpowered contactor");
            context.setBlock(SLOT.above(), Blocks.REDSTONE_BLOCK);
        });
        context.runAtTickTime(30, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 4.8, 0.2, "Current through a powered contactor");
            context.succeed();
        });
    }

    /** Two devices touching end to end share one contact instead of shorting both. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testDirectlyTouchingDevicesFormASeriesContact(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        placeLoad(context, new BlockPos(1, 1, 2), 10.0);
        cable(context, 1, 0);
        for (int z = 0; z <= 3; z++) {
            cable(context, 0, z);
        }
        cable(context, 1, 3);
        context.runAtTickTime(20, () -> {
            assertNear(context, gen.getLastDeliveredCurrent(), 4.8, 0.2, "Source current into a touching load");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testHandCrankDeliversPower(GameTestHelper context) {
        clear(context);
        context.setBlock(SOURCE, VoltcraftBlocks.GENERATOR_HAND_CRANK.defaultBlockState()
            .setValue(HandCrankGeneratorBlock.FACING, Direction.NORTH));
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 10.0);
        rails(context, VoltcraftBlocks.CABLE_COPPER_HEAVY.defaultBlockState());
        context.runAtTickTime(15, () -> {
            HandCrankGeneratorBlockEntity crank = entity(context, SOURCE, HandCrankGeneratorBlockEntity.class);
            crank.crank();
            crank.crank();
        });
        context.runAtTickTime(18, () -> {
            context.assertTrue(load.getLastMeasuredVoltage() > 5.0,
                "Cranking must energise the load, got " + load.getLastMeasuredVoltage() + " V");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testRefuellingARunningGeneratorKeepsTheFuel(GameTestHelper context) {
        clear(context);
        context.setBlock(SOURCE, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.defaultBlockState()
            .setValue(PortableGeneratorBlock.FACING, Direction.NORTH));
        PortableGeneratorBlockEntity gen = entity(context, SOURCE, PortableGeneratorBlockEntity.class);
        context.runAtTickTime(5, () -> gen.addFuel(1000));
        context.runAtTickTime(20, () -> gen.addFuel(1600));
        context.runAtTickTime(30, () -> {
            context.assertTrue(gen.getRemainingFuelTicks() > 2500.0,
                "Fuel added while running must count, got " + gen.getRemainingFuelTicks());
            context.succeed();
        });
    }

    /** Four 18650 cells in series drive a load and lose charge doing so. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testBatteryRackRunsOnItsCells(GameTestHelper context) {
        clear(context);
        context.setBlock(SOURCE, VoltcraftBlocks.BATTERY_RACK_MODULAR.defaultBlockState()
            .setValue(BatteryRackBlock.FACING, Direction.NORTH));
        BatteryRackBlockEntity rack = entity(context, SOURCE, BatteryRackBlockEntity.class);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 5.0);
        rails(context, VoltcraftBlocks.CABLE_COPPER_HEAVY.defaultBlockState());
        for (int i = 0; i < 4; i++) {
            rack.setItem(i, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        }
        context.runAtTickTime(60, () -> {
            assertNear(context, rack.getStateOfCharge(), 1.0, 0.01, "Displayed charge of four full cells");
            assertNear(context, load.getLastMeasuredVoltage(), 16.4, 0.6, "Voltage of four full cells in series");
            double charge = BatteryCellItem.getCharge(rack.removeItemNoUpdate(0));
            context.assertTrue(charge < 0.9999 && charge > 0.98, "A used cell must lose charge, got " + charge);
            context.succeed();
        });
    }

    /** The island must turn AC when its source starts, not only when a block is placed. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testInverterStartedLaterFeedsTheEnergyBridge(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        gen.setEnabled(false);
        // Inverter (2,1,4) SOUTH: in+ (2,1,3), in- (3,1,4), out+ (2,1,5), out- (1,1,4).
        context.setBlock(new BlockPos(2, 1, 4), VoltcraftBlocks.INVERTER_PURE_SINE.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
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
        context.setBlock(new BlockPos(2, 1, 6), VoltcraftBlocks.CONVERTER_EU.defaultBlockState()
            .setValue(EuConverterBlock.FACING, Direction.SOUTH));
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

        context.runAtTickTime(20, () -> gen.setEnabled(true));
        context.runAtTickTime(60, () -> {
            EuConverterBlockEntity bridge = entity(context, new BlockPos(2, 1, 6), EuConverterBlockEntity.class);
            assertNear(context, bridge.getInputVoltage(), 230.0, 20.0, "Bridge input voltage");
            assertNear(context, bridge.getInputFrequency(), 50.0, 0.1, "Bridge input frequency");
            context.assertTrue(bridge.getTotalEuGenerated() > 0, "The bridge must convert energy");
            context.succeed();
        });
    }

    /** A supply at its current limit sags instead of feeding whatever the load asks for. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testCreativeGeneratorHoldsItsCurrentLimit(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        gen.setMaxCurrent(5.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 2.0);
        rails(context, VoltcraftBlocks.CABLE_COPPER_HEAVY.defaultBlockState());
        context.runAtTickTime(20, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 5.0, 0.1, "Current at the limit");
            assertNear(context, load.getLastMeasuredVoltage(), 10.0, 0.3, "Sagged load voltage");
            gen.setMaxCurrent(100.0);
        });
        context.runAtTickTime(35, () -> {
            assertNear(context, load.getLastDeliveredCurrent(), 24.0, 0.5, "Current below the limit");
            context.succeed();
        });
    }

    /**
     * Transformer at (3,1,3) NORTH: input south (3,1,4) / west (2,1,3), output north (3,1,2) / east (4,1,3).
     * Direct current induces nothing in the secondary; switching the source to 50 Hz does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testTransformerNeedsAlternatingCurrent(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, new BlockPos(1, 1, 5), 230.0);
        context.setBlock(new BlockPos(3, 1, 3), VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.NORTH));
        cable(context, 1, 4);
        cable(context, 1, 3);
        cable(context, 2, 3);
        cable(context, 1, 6);
        cable(context, 2, 6);
        cable(context, 3, 6);
        cable(context, 3, 5);
        cable(context, 3, 4);
        CreativeLoadBlockEntity load = placeLoad(context, new BlockPos(5, 1, 2), 50.0);
        cable(context, 3, 2);
        cable(context, 3, 1);
        cable(context, 4, 1);
        cable(context, 5, 1);
        cable(context, 4, 3);
        cable(context, 5, 3);
        context.runAtTickTime(30, () -> {
            assertNear(context, load.getLastMeasuredVoltage(), 0.0, 0.5, "Secondary voltage on DC");
            gen.setFrequency(50.0);
            gen.setVoltage(230.0);
        });
        context.runAtTickTime(70, () -> {
            // The load faces the other way round, so its reading is negative.
            assertNear(context, -load.getLastMeasuredVoltage(), 24.0, 1.0, "Secondary voltage on AC");
            context.succeed();
        });
    }

    /** Cable index and rack contents come back from NBT exactly as saved. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testGridAndRackSurviveSaveAndLoad(GameTestHelper context) {
        clear(context);
        cable(context, 1, 0);
        context.setBlock(LOAD, VoltcraftBlocks.BATTERY_RACK_MODULAR.defaultBlockState());
        BatteryRackBlockEntity rack = entity(context, LOAD, BatteryRackBlockEntity.class);
        ItemStack cell = new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION);
        BatteryCellItem.setCharge(cell, 0.37);
        rack.setItem(3, cell);
        rack.setWiringMode(BatteryRackBlockEntity.RackWiringMode.PARALLEL);
        context.runAtTickTime(5, () -> {
            var registries = context.getLevel().registryAccess();
            BatteryRackBlockEntity loaded = (BatteryRackBlockEntity) BlockEntity.loadStatic(
                rack.getBlockPos(), rack.getBlockState(), rack.saveWithFullMetadata(registries), registries);
            assertNear(context, BatteryCellItem.getCharge(loaded.getItem(3)), 0.37, 0.001, "Restored cell charge");
            context.assertTrue(loaded.getWiringMode() == BatteryRackBlockEntity.RackWiringMode.PARALLEL,
                "Wiring mode must survive a reload");

            GridManager grid = GridManager.get(context.getLevel());
            CompoundTag saved = grid.save(new CompoundTag(), registries);
            GridManager reread = GridManager.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            context.assertTrue(!grid.toSaveData().cables().isEmpty()
                && reread.toSaveData().equals(grid.toSaveData()), "Cable index must survive a reload");
            context.succeed();
        });
    }

    /** Breaking a rack drops every cell once, with its charge. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testBrokenRackDropsItsCellsOnce(GameTestHelper context) {
        clear(context);
        context.setBlock(LOAD, VoltcraftBlocks.BATTERY_RACK_MODULAR.defaultBlockState());
        BatteryRackBlockEntity rack = entity(context, LOAD, BatteryRackBlockEntity.class);
        for (int i = 0; i < 3; i++) {
            rack.setItem(i, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        }
        context.runAtTickTime(5, () -> context.setBlock(LOAD, Blocks.AIR));
        context.runAtTickTime(10, () -> {
            context.assertItemEntityCountIs(VoltcraftItems.BATTERY_18650_LI_ION, LOAD, 3.0, 3);
            context.succeed();
        });
    }
}
