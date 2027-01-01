package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.ostapyrih.voltcraft.simulation.generation.PanelShade;
import com.ostapyrih.voltcraft.simulation.generation.SolarIrradianceSimulation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Devices with a shape of their own: sockets can be hit, screws are reached, panels lean. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class DeviceShapeGameTests {
    private static final BlockPos PLACE = new BlockPos(3, 1, 3);

    private static BlockState place(GameTestHelper context, Block block, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        context.setBlock(PLACE, state);
        return state;
    }

    /** Whoever aims at a socket from the front hits it, whichever way the block looks. */
    @GameTest(template = "empty")
    public void testSocketsOfGeneratorsCanBeHit(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos pos = context.absolutePos(PLACE);
        for (Block block : new Block[]{VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, VoltcraftBlocks.GENERATOR_THREE_PHASE,
            VoltcraftBlocks.INVERTER_SQUARE_WAVE, VoltcraftBlocks.INVERTER_PURE_SINE, VoltcraftBlocks.INVERTER_HYBRID_ESS, VoltcraftBlocks.CONVERTER_FE}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = place(context, block, facing);
                OutletHost host = (OutletHost) context.getLevel().getBlockEntity(pos);
                VoxelShape shape = state.getShape(context.getLevel(), pos);
                for (int i = 0; i < host.outletBank().size(); i++) {
                    Vec3 socket = Vec3.atLowerCornerOf(pos).add(host.outletPosition(i));
                    Vec3 front = Vec3.atLowerCornerOf(facing.getNormal());
                    BlockHitResult hit = shape.clip(socket.add(front.scale(2.0)), socket.subtract(front.scale(0.3)), pos);
                    context.assertTrue(hit != null, block + " " + facing + ": nothing at socket " + i);
                    int found = OutletBank.outletAt(context.getLevel(), pos, hit.getDirection(), hit.getLocation());
                    context.assertTrue(found == i, block + " " + facing + ": socket " + found + " instead of " + i);
                }
                context.setBlock(PLACE, net.minecraft.world.level.block.Blocks.AIR);
            }
        }
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testNoSourceIsAFullCube(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        for (Block block : new Block[]{VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, VoltcraftBlocks.GENERATOR_THREE_PHASE,
            VoltcraftBlocks.GENERATOR_HAND_CRANK, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE, VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = place(context, block, facing);
                BlockPos pos = context.absolutePos(PLACE);
                context.assertFalse(state.isCollisionShapeFullBlock(context.getLevel(), pos), block + " is a cube");
                // A wire ends at a screw 4 pixels above the ground in the plane of the block.
                double top = state.getShape(context.getLevel(), pos).max(Direction.Axis.Y);
                context.assertTrue(top >= 5.0 / 16.0 && top <= 1.0, block + " " + facing + " is " + top + " high");
            }
        }
        context.succeed();
    }

    /** Every converter and switch: no cube, and the outline reaches the edge where its screws are. */
    @GameTest(template = "empty")
    public void testScrewsOfConvertersAndSwitchgearAreAtTheEdge(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos pos = context.absolutePos(PLACE);
        for (Block block : new Block[]{VoltcraftBlocks.INVERTER_SQUARE_WAVE, VoltcraftBlocks.INVERTER_MODIFIED_SINE, VoltcraftBlocks.INVERTER_PURE_SINE,
            VoltcraftBlocks.INVERTER_GRID_TIE, VoltcraftBlocks.INVERTER_HYBRID_ESS, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT, VoltcraftBlocks.BATTERY_CHARGER_MAINS,
            VoltcraftBlocks.CONVERTER_DC_BUCK, VoltcraftBlocks.CONVERTER_DC_BOOST, VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST, VoltcraftBlocks.REGULATOR_LINEAR_LDO,
            VoltcraftBlocks.RECTIFIER_BRIDGE, VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS, VoltcraftBlocks.RECTIFIER_THREE_PHASE,
            VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN, VoltcraftBlocks.TRANSFORMER_AC_STEP_UP, VoltcraftBlocks.CAPACITOR_BANK, VoltcraftBlocks.CONVERTER_FE,
            VoltcraftBlocks.CONVERTER_EU, VoltcraftBlocks.CIRCUIT_BREAKER, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER, VoltcraftBlocks.FUSE_BOX}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = place(context, block, facing);
                VoxelShape shape = state.getShape(context.getLevel(), pos);
                context.assertFalse(state.isCollisionShapeFullBlock(context.getLevel(), pos), block + " is a cube");
                for (BlockPos outside : GridDevices.of(context.getLevel().getBlockEntity(pos)).getTerminalPositions()) {
                    Direction side = Direction.fromDelta(outside.getX() - pos.getX(), outside.getY() - pos.getY(), outside.getZ() - pos.getZ());
                    if (side == null || side.getAxis().isVertical()) {
                        continue; // The pins of a cord have no screws.
                    }
                    Vec3 from = Vec3.atLowerCornerOf(pos).add(0.5, 0.18, 0.5).add(Vec3.atLowerCornerOf(side.getNormal()));
                    BlockHitResult hit = shape.clip(from, from.subtract(Vec3.atLowerCornerOf(side.getNormal()).scale(0.6)), pos);
                    context.assertTrue(hit != null && hit.getDirection() == side, block + " " + facing + ": nothing at the screws of " + side);
                }
                context.setBlock(PLACE, Blocks.AIR);
            }
        }
        context.succeed();
    }

    /** The client learns from the block entity whether the fan turns. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testFanTurnsWhileTheInverterRuns(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos battery = new BlockPos(3, 1, 6);
        place(context, VoltcraftBlocks.INVERTER_PURE_SINE, Direction.NORTH);
        var inverter = (InverterBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(PLACE));
        context.assertFalse(inverter.isRunning(), "runs without a battery");
        context.setBlock(battery, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        TestWires.lead(context, ConductorType.HEAVY_COPPER, PLACE, 1, new BlockPos(3, 1, 4), new BlockPos(3, 1, 5), battery);
        TestWires.lead(context, ConductorType.HEAVY_COPPER, PLACE, 0, new BlockPos(3, 1, 4), new BlockPos(2, 1, 4), new BlockPos(2, 1, 5),
            new BlockPos(2, 1, 6), new BlockPos(2, 1, 7), new BlockPos(3, 1, 7), battery);
        context.runAfterDelay(40, () -> {
            context.assertTrue(inverter.isRunning(), "stands still with a battery");
            context.assertTrue(inverter.getUpdateTag(context.getLevel().registryAccess()).getBoolean("running"), "the client is not told");
            context.succeed();
        });
    }

    /** In the morning a panel that leans to the east beats a flat one, and leaning keeps it on its wires. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testPanelLeansToTheMorningSun(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos other = new BlockPos(5, 1, 3);
        BlockState flat = place(context, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE, Direction.EAST);
        context.setBlock(other, flat);
        BlockPos pos = context.absolutePos(PLACE);
        SolarPanelBlockEntity panel = (SolarPanelBlockEntity) context.getLevel().getBlockEntity(pos);
        for (int i = 0; i < 2; i++) {
            context.useBlock(PLACE);
        }
        context.assertTrue(context.getBlockState(PLACE).getValue(SolarPanelBlock.TILT) == 2, "not tilted");
        context.assertTrue(context.getLevel().getBlockEntity(pos) == panel, "the panel lost its state");
        SolarPanelBlockEntity level = (SolarPanelBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(other));
        // All tests share one clock and others set it to noon, so the morning lasts only as long as this call.
        BatteryChargerGameTests.between(context, 1.6, 2.0, light(context, panel, 2000L) / light(context, level, 2000L), "morning light at 45 degrees to that of a flat panel");
        BatteryChargerGameTests.between(context, 0.69, 0.76, light(context, panel, 6000L) / light(context, level, 6000L), "the same at noon");
        context.runAfterDelay(20, () -> {
            long now = context.getLevel().getDayTime();
            double expected = light(context, panel, now) / light(context, level, now);
            BatteryChargerGameTests.between(context, expected - 0.01, expected + 0.01, panel.getCurrentIrradiance() / level.getCurrentIrradiance(), "the running panels see the same");
            context.succeed();
        });
    }

    private static SolarPanelBlockEntity panel(GameTestHelper context, BlockPos at, Direction facing, int tilt) {
        context.setBlock(at, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(SolarPanelBlock.TILT, tilt));
        return (SolarPanelBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(at));
    }

    /** Light on {@code panel} at a time of day; the clock of the world is put back. */
    private static double light(GameTestHelper context, SolarPanelBlockEntity panel, long time) {
        long before = context.getLevel().getDayTime();
        context.getLevel().setDayTime(time);
        double light = SolarIrradianceSimulation.calculateIrradiance(context.getLevel(), panel.getBlockPos(), panel.getPanelType(),
            PanelShade.Surface.of(panel.getBlockState()), new PanelShade());
        context.getLevel().setDayTime(before);
        return light;
    }

    /** With the sun at 45 degrees, panels that lean 45 degrees block after block hide 29% of each other. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testLeaningPanelsShadeTheRowBehind(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        SolarPanelBlockEntity behind = panel(context, new BlockPos(2, 1, 3), Direction.EAST, 2);
        SolarPanelBlockEntity front = panel(context, new BlockPos(3, 1, 3), Direction.EAST, 2);
        SolarPanelBlockEntity aside = panel(context, new BlockPos(2, 1, 5), Direction.EAST, 2);
        context.runAfterDelay(20, () -> {
            double full = light(context, front, 3000L);
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, aside, 3000L) / full, "a panel in another row");
            // 12% of the light comes from the sky and has no shadow.
            BatteryChargerGameTests.between(context, 0.62, 0.82, light(context, behind, 3000L) / full, "the panel behind");
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, behind, 6000L) / light(context, front, 6000L), "at noon");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testFlatPanelsDoNotShadeEachOtherButAWallDoes(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        SolarPanelBlockEntity one = panel(context, new BlockPos(2, 1, 3), Direction.NORTH, 0);
        SolarPanelBlockEntity two = panel(context, new BlockPos(3, 1, 3), Direction.NORTH, 0);
        SolarPanelBlockEntity glass = panel(context, new BlockPos(2, 1, 5), Direction.NORTH, 0);
        for (int y = 1; y <= 3; y++) {
            context.setBlock(new BlockPos(4, y, 3), Blocks.STONE);
            context.setBlock(new BlockPos(3, y, 5), Blocks.GLASS);
        }
        context.runAfterDelay(20, () -> {
            double evening = light(context, one, 9000L);
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, two, 9000L) / evening, "beside a flat panel");
            BatteryChargerGameTests.between(context, 0.10, 0.14, light(context, two, 3000L) / evening, "behind a wall in the morning");
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, glass, 3000L) / evening, "behind glass");
            context.succeed();
        });
    }
}
