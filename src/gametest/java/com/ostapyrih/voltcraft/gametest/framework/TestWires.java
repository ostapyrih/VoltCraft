package com.ostapyrih.voltcraft.gametest.framework;

import net.minecraft.server.level.ServerLevel;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;

/** Thin wires for test circuits: two devices with both screws on one face cannot be reached with whole blocks. */
public final class TestWires {
    private TestWires() {
    }

    public static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    /**
     * A wire of the right colour from a screw through all places of {@code path} but the last, which is a cable or
     * another device. Laying it again mends it.
     */
    public static void lead(GameTestHelper context, BlockPos device, int terminal, BlockPos... path) {
        lead(context, ConductorType.INSULATED_COPPER, device, terminal, path);
    }

    public static void lead(GameTestHelper context, ConductorType type, BlockPos device, int terminal, BlockPos... path) {
        lead(context.getLevel(), type, context.absolutePos(device), terminal,
            Arrays.stream(path).map(context::absolutePos).toArray(BlockPos[]::new));
    }

    public static void lead(ServerLevel level, ConductorType type, BlockPos device, int terminal, BlockPos... path) {
        TerminalRole role = GridDevices.of(level.getBlockEntity(device)).getTerminalRoles()[terminal];
        WireColor color = Arrays.stream(WireColor.values()).filter(c -> c.fits(role)).findFirst().orElseThrow();
        for (int i = 0; i + 1 < path.length; i++) {
            if (level.getBlockState(path[i].below()).isAir()) {
                level.setBlockAndUpdate(path[i].below(), Blocks.SMOOTH_STONE.defaultBlockState());
            }
            if (!level.getBlockState(path[i]).is(VoltcraftBlocks.WIRING)) {
                level.setBlockAndUpdate(path[i], VoltcraftBlocks.WIRING.defaultBlockState());
            }
        }
        for (int i = 0; i + 1 < path.length; i++) {
            WireEnd from = end(path[i], i == 0 ? device : path[i - 1], i == 0);
            WireEnd to = end(path[i], path[i + 1], i + 2 == path.length);
            ((WiringBlockEntity) level.getBlockEntity(path[i])).put(new WireRun(type, color, Direction.DOWN, from, to));
        }
    }

    private static WireEnd end(BlockPos pos, BlockPos next, boolean block) {
        BlockPos d = next.subtract(pos);
        Direction side = Direction.fromDelta(d.getX(), d.getY(), d.getZ());
        if (side == null || side.getAxis().isVertical()) {
            throw new IllegalArgumentException("No step from " + pos + " to " + next);
        }
        return new WireEnd(side, block ? WireEnd.Reach.BLOCK : WireEnd.Reach.FLAT);
    }
}
