package com.ostapyrih.voltcraft.gametest.framework;

import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.block.wiring.OutletBlock;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Plugs devices in with the cord made for them, without a player. */
public final class TestCords {
    private TestCords() {
    }

    public static String plugIn(ServerLevel level, OutletHost socket, int outlet, BlockPos device) {
        boolean lead = level.getBlockState(device).getBlock() instanceof OutletBlock;
        return Plugs.plugIn(level, socket, outlet, device, lead ? null : OutletBank.plugType(level, device));
    }
}
