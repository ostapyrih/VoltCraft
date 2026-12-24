package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Terminals on separate sides, so a test can join them with whole-block cables. */
final class SpreadTerminals {
    private SpreadTerminals() {
    }

    static BlockPos[] pair(BlockPos pos, Direction facing) {
        return new BlockPos[]{pos.relative(facing), pos.relative(facing.getOpposite())};
    }

    static BlockPos[] twoPairs(BlockPos pos, Direction facing) {
        return new BlockPos[]{pos.relative(facing.getOpposite()), pos.relative(facing.getCounterClockWise()),
            pos.relative(facing), pos.relative(facing.getClockWise())};
    }
}
