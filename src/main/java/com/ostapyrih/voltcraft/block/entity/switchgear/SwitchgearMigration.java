package com.ostapyrih.voltcraft.block.entity.switchgear;

import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * One-time cleanup for worlds saved before protective switchgear had block entities.
 * Back then a closed breaker or fuse box seeded a cable node at its own position, which
 * would now short its two terminals around the series element.
 */
final class SwitchgearMigration {

    private SwitchgearMigration() {
    }

    static void dropLegacyNode(ServerLevel world, BlockPos pos) {
        GridManager grid = GridManager.get(world);
        if (grid.getKnownCablePositions().contains(pos)) {
            grid.removeCable(pos.immutable());
        }
    }
}
