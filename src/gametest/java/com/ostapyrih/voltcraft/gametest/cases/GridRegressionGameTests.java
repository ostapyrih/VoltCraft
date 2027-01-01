package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.conversion.InverterBlock;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.player.Player;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.TransformerBlockEntity;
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
import net.minecraft.world.level.block.Block;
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
        context.setBlock(new BlockPos(x, 1, z), VoltcraftBlocks.COPPER_BUSBAR);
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
        rails(context, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState());
        cable(context, 0, 0);
        TestWires.lead(context, SOURCE, 0, TestWires.at(1, 1, 2), TestWires.at(0, 1, 2), TestWires.at(0, 1, 1), TestWires.at(0, 1, 0));
        TestWires.lead(context, SOURCE, 1, TestWires.at(1, 1, 2), TestWires.at(2, 1, 2));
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
        context.runAtTickTime(5, () -> {
            gen.addFuel(1000);
            gen.engine().start();
        });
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
        rails(context, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState());
        for (int i = 0; i < 4; i++) {
            ItemStack cell = new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION);
            BatteryCellItem.setCharge(cell, 1.0);
            rack.setItem(i, cell);
        }
        context.runAtTickTime(60, () -> {
            // About 3.2 A for 3 s, 24 times faster than the clock, out of 3 Ah.
            assertNear(context, rack.getStateOfCharge(), 0.979, 0.007, "Displayed charge of four used cells");
            assertNear(context, load.getLastMeasuredVoltage(), 16.4, 0.6, "Voltage of four full cells in series");
            double charge = BatteryCellItem.getCharge(rack.removeItemNoUpdate(0));
            context.assertTrue(charge < 0.987 && charge > 0.965, "A used cell must lose charge, got " + charge);
            context.succeed();
        });
    }

    /** The island must turn AC when its source starts, not only when a block is placed. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testInverterStartedLaterFeedsTheEnergyBridge(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        gen.setEnabled(false);
        supplyRails(context);
        placeInverter(context, VoltcraftBlocks.INVERTER_PURE_SINE);
        context.setBlock(new BlockPos(2, 1, 6), VoltcraftBlocks.CONVERTER_EU.defaultBlockState()
            .setValue(EuConverterBlock.FACING, Direction.SOUTH));

        context.runAtTickTime(20, () -> gen.setEnabled(true));
        context.runAtTickTime(60, () -> {
            EuConverterBlockEntity bridge = entity(context, new BlockPos(2, 1, 6), EuConverterBlockEntity.class);
            assertNear(context, bridge.getInputVoltage(), 230.0, 20.0, "Bridge input voltage");
            assertNear(context, bridge.getInputFrequency(), 50.0, 0.1, "Bridge input frequency");
            context.assertTrue(bridge.getTotalEuGenerated() > 0, "The bridge must convert energy");
            context.succeed();
        });
    }

    /** Source 48 V, {@code inverter} at (2,1,4) and {@code device} at (2,1,6) fed by it; the device output is open. */
    private static void inverterFeeds(GameTestHelper context, Block inverter, Block device) {
        clear(context);
        placeSource(context, SOURCE, 48.0);
        supplyRails(context);
        placeInverter(context, inverter);
        if (device != Blocks.AIR) {
            context.setBlock(new BlockPos(2, 1, 6), device.defaultBlockState()
                .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        }
    }

    /** (+) to (2,1,2) and (-) to (4,1,3), both beside the way to the DC screws of the inverter. */
    private static void supplyRails(GameTestHelper context) {
        for (int[] c : new int[][]{{1, 2}, {2, 2}, {1, 0}, {2, 0}, {3, 0}, {4, 0}, {4, 1}, {4, 2}, {4, 3}}) {
            cable(context, c[0], c[1]);
        }
    }

    /** DC screws at the back; the AC pair on the right leads round the corner to the device at (2,1,6). */
    private static void placeInverter(GameTestHelper context, Block inverter) {
        BlockPos pos = new BlockPos(2, 1, 4);
        context.setBlock(pos, inverter.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        TestWires.lead(context, pos, 0, TestWires.at(2, 1, 3), TestWires.at(2, 1, 2));
        TestWires.lead(context, pos, 1, TestWires.at(2, 1, 3), TestWires.at(3, 1, 3), TestWires.at(4, 1, 3));
        if (inverter instanceof InverterBlock) {
            for (int line = 2; line < 4; line++) {
                TestWires.lead(context, pos, line, TestWires.at(1, 1, 4), TestWires.at(1, 1, 5), TestWires.at(2, 1, 5), TestWires.at(2, 1, 6));
            }
        }
    }

    private static AbstractPowerConverterBlockEntity device(GameTestHelper context) {
        return entity(context, new BlockPos(2, 1, 6), AbstractPowerConverterBlockEntity.class);
    }

    private static double loss(GameTestHelper context) {
        return ((TransformerBlockEntity) device(context)).lossWatts();
    }

    /** The bus behind a rectifier follows the peak of the wave: low on a modified sine, 325 V on a true one. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public void testRectifierSeesTheWaveOfItsInverter(GameTestHelper context) {
        inverterFeeds(context, VoltcraftBlocks.INVERTER_MODIFIED_SINE, VoltcraftBlocks.RECTIFIER_BRIDGE);
        context.runAtTickTime(40, () -> {
            assertNear(context, device(context).getInputVoltage(), 230.0, 1.0, "Input of the rectifier");
            assertNear(context, device(context).getOutputVoltage(), 265.4, 1.5, "Bus on a modified sine");
            placeInverter(context, VoltcraftBlocks.INVERTER_PURE_SINE);
        });
        context.runAtTickTime(100, () -> {
            assertNear(context, device(context).getInputVoltage(), 230.0, 1.0, "Input of the rectifier");
            assertNear(context, device(context).getOutputVoltage(), 323.9, 2.0, "Bus on a sine");
            context.succeed();
        });
    }

    /** A transformer keeps its voltage on a modified sine, but loses more and passes the wave on. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public void testTransformerSuffersFromModifiedSine(GameTestHelper context) {
        inverterFeeds(context, VoltcraftBlocks.INVERTER_MODIFIED_SINE, VoltcraftBlocks.TRANSFORMER_AC);
        context.runAtTickTime(40, () -> {
            assertNear(context, device(context).getOutputVoltage(), 24.0, 0.5, "Secondary voltage");
            assertNear(context, loss(context), 50.0 * 1.168, 1.5, "Core loss on a modified sine");
            assertNear(context, device(context).outputWaveform().crestFactor(), 1.16, 0.001, "Crest passed on");
            placeInverter(context, VoltcraftBlocks.INVERTER_PURE_SINE);
        });
        context.runAtTickTime(100, () -> {
            assertNear(context, loss(context), 50.0, 1.0, "Core loss on a sine");
            context.succeed();
        });
    }

    /** Diodes cannot raise direct current: 48 V in, 48 V less the drop out. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testRectifierDoesNotBoostDirectCurrent(GameTestHelper context) {
        inverterFeeds(context, VoltcraftBlocks.RECTIFIER_BRIDGE, Blocks.AIR);
        context.runAtTickTime(40, () -> {
            var rectifier = entity(context, new BlockPos(2, 1, 4), AbstractPowerConverterBlockEntity.class);
            assertNear(context, rectifier.getOutputVoltage(), 46.6, 0.3, "Rectified 48 V DC");
            context.succeed();
        });
    }

    /** Heating wire at 8 A thaws snow and ice beside it; copper carrying the same current does not. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public void testHeatingWireThawsSnowAndIce(GameTestHelper context) {
        clear(context);
        placeSource(context, SOURCE, 17.7);
        for (int x = 1; x <= 3; x++) {
            cable(context, x, 0);
        }
        cable(context, 3, 1);
        // Three blocks of nichrome, 2.2 ohm, close the loop: about 8 A.
        context.setBlock(new BlockPos(3, 1, 2), VoltcraftBlocks.CABLE_NICHROME_HEATING);
        context.setBlock(new BlockPos(2, 1, 2), VoltcraftBlocks.CABLE_NICHROME_HEATING);
        context.setBlock(new BlockPos(1, 1, 2), VoltcraftBlocks.CABLE_NICHROME_HEATING);
        BlockPos snow = new BlockPos(2, 1, 3);
        BlockPos ice = new BlockPos(3, 1, 3);
        BlockPos farSnow = new BlockPos(6, 1, 0);
        context.setBlock(snow, Blocks.SNOW);
        context.setBlock(ice, Blocks.ICE);
        context.setBlock(farSnow, Blocks.SNOW);
        context.runAtTickTime(5, () -> context.assertBlockPresent(Blocks.SNOW, snow));
        context.succeedWhen(() -> {
            context.assertBlockNotPresent(Blocks.SNOW, snow);
            context.assertBlockNotPresent(Blocks.ICE, ice);
            context.assertBlockPresent(Blocks.SNOW, farSnow);
            context.assertBlockPresent(VoltcraftBlocks.CABLE_NICHROME_HEATING, new BlockPos(2, 1, 2));
        });
    }

    /** A supply at its current limit sags instead of feeding whatever the load asks for. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testCreativeGeneratorHoldsItsCurrentLimit(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, SOURCE, 48.0);
        gen.setMaxCurrent(5.0);
        CreativeLoadBlockEntity load = placeLoad(context, LOAD, 2.0);
        rails(context, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState());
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
     * Transformer at (3,1,3) NORTH: input screws south (3,1,4), output screws north (3,1,2).
     * Direct current induces nothing in the secondary; switching the source to 50 Hz does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testTransformerNeedsAlternatingCurrent(GameTestHelper context) {
        clear(context);
        CreativeGeneratorBlockEntity gen = placeSource(context, new BlockPos(1, 1, 5), 230.0);
        context.setBlock(new BlockPos(3, 1, 3), VoltcraftBlocks.TRANSFORMER_AC.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.NORTH));
        cable(context, 1, 4);
        for (int x = 1; x <= 3; x++) {
            cable(context, x, 6);
        }
        cable(context, 3, 5);
        CreativeLoadBlockEntity load = placeLoad(context, new BlockPos(5, 1, 2), 50.0);
        cable(context, 3, 1);
        cable(context, 4, 1);
        cable(context, 5, 1);
        cable(context, 4, 3);
        cable(context, 5, 3);
        BlockPos transformer = new BlockPos(3, 1, 3);
        TestWires.lead(context, transformer, 0, TestWires.at(3, 1, 4), TestWires.at(3, 1, 5));
        TestWires.lead(context, transformer, 1, TestWires.at(3, 1, 4), TestWires.at(2, 1, 4), TestWires.at(1, 1, 4));
        TestWires.lead(context, transformer, 2, TestWires.at(3, 1, 2), TestWires.at(3, 1, 1));
        TestWires.lead(context, transformer, 3, TestWires.at(3, 1, 2), TestWires.at(4, 1, 2), TestWires.at(4, 1, 3));
        context.runAtTickTime(30, () -> {
            assertNear(context, load.getLastMeasuredVoltage(), 0.0, 0.5, "Secondary voltage on DC");
            gen.setFrequency(50.0);
            gen.setVoltage(230.0);
        });
        context.runAtTickTime(70, () -> {
            // Alternating current has no polarity: the load reads the same either way round.
            assertNear(context, load.getLastMeasuredVoltage(), 24.0, 1.0, "Secondary voltage on AC");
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

    /** A new pack comes at its shipping charge, and mining a pack returns it as full as it was. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testMinedBatteryKeepsItsCharge(GameTestHelper context) {
        clear(context);
        context.setBlock(SOURCE, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
        BatteryBlockEntity pack = entity(context, SOURCE, BatteryBlockEntity.class);
        assertNear(context, pack.getStateOfCharge(), 0.3, 1e-9, "Charge of a new LiFePO4 pack");
        pack.setStateArray(new double[]{0.07, 20.0, 0.9});
        ItemStack drop = Block.getDrops(context.getBlockState(SOURCE), context.getLevel(),
            context.absolutePos(SOURCE), pack).get(0);
        context.setBlock(SOURCE, Blocks.AIR);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, drop);
        BlockPos floor = context.absolutePos(SOURCE.below());
        drop.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
        BatteryBlockEntity placed = entity(context, SOURCE, BatteryBlockEntity.class);
        assertNear(context, placed.getStateOfCharge(), 0.07, 1e-9, "Charge after mining and placing");
        assertNear(context, placed.getStateOfHealth(), 90.0, 1e-6, "Health after mining and placing");
        context.succeed();
    }
}
