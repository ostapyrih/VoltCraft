package com.ostapyrih.voltcraft.gametest.cases;

import net.minecraft.world.item.context.DirectionalPlaceContext;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What a player sees of a battery without opening anything. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class BatteryLookGameTests {
    private static final BlockPos AT = new BlockPos(3, 1, 3);

    /** Wires end at the top of the outline, so the posts have to be the highest part, whichever way the battery looks. */
    @GameTest(template = "empty")
    public void testOutlineEndsAtThePosts(GameTestHelper context) {
        for (Block block : List.of(VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, VoltcraftBlocks.BATTERY_BLOCK_LTO,
            VoltcraftBlocks.BATTERY_BLOCK_NICD, VoltcraftBlocks.BATTERY_BLOCK_NIMH)) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = block.defaultBlockState().setValue(BatteryBlock.FACING, facing);
                double top = 16.0 * state.getShape(context.getLevel(), context.absolutePos(AT)).max(Direction.Axis.Y);
                context.assertTrue(Math.abs(top - ((BatteryBlock) block).build().top()) < 1e-6, block + " towards " + facing + " is " + top + " high");
            }
        }
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testLampsFollowTheCharge(GameTestHelper context) {
        context.setBlock(AT, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
        var battery = (BatteryBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(AT));
        double[][] cases = {{1.0, 5}, {0.81, 5}, {0.8, 4}, {0.2, 1}, {0.0, 0}};
        for (double[] c : cases) {
            battery.setStateArray(new double[]{c[0], 20.0, 1.0});
            context.assertTrue(battery.lamps() == (int) c[1], "at " + c[0] + " there are " + battery.lamps() + " lamps");
        }
        context.succeed();
    }

    /** A client gets the cells in their bays, and a bay that was emptied is empty there too. */
    @GameTest(template = "empty")
    public void testClientSeesTheCellsOfARack(GameTestHelper context) {
        context.setBlock(AT, VoltcraftBlocks.BATTERY_RACK_MODULAR);
        var rack = (BatteryRackBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(AT));
        var registries = context.getLevel().registryAccess();
        var seen = new BatteryRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        rack.setItem(2, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        rack.setItem(9, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        seen.handleUpdateTag(rack.getUpdateTag(registries), registries);
        context.assertTrue(seen.getItem(2).is(VoltcraftItems.BATTERY_18650_LI_ION) && seen.getSlottedCellCount() == 2, "two cells, one of them in bay 3");
        rack.removeItemNoUpdate(2);
        seen.handleUpdateTag(rack.getUpdateTag(registries), registries);
        context.assertTrue(seen.getItem(2).isEmpty() && seen.getSlottedCellCount() == 1, "bay 3 is empty again");
        context.succeed();
    }

    /** Whoever places a battery has plus at the left hand and minus at the right, whichever way they look. */
    @GameTest(template = "empty")
    public void testPlusIsOnTheLeft(GameTestHelper context) {
        for (Block block : List.of(VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, VoltcraftBlocks.BATTERY_BLOCK_LTO,
            VoltcraftBlocks.BATTERY_BLOCK_NICD, VoltcraftBlocks.BATTERY_BLOCK_NIMH, VoltcraftBlocks.BATTERY_RACK_MODULAR)) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                BlockPos at = context.absolutePos(AT);
                BlockState state = block.getStateForPlacement(new DirectionalPlaceContext(context.getLevel(), at, look, new ItemStack(block), Direction.UP));
                context.getLevel().setBlockAndUpdate(at, state);
                BlockPos[] screws = GridDevices.of(context.getLevel().getBlockEntity(at)).getTerminalPositions();
                context.assertTrue(screws[1].equals(at.relative(look.getCounterClockWise())), block + " plus, looking " + look);
                context.assertTrue(screws[0].equals(at.relative(look.getClockWise())), block + " minus, looking " + look);
            }
        }
        context.succeed();
    }
}
