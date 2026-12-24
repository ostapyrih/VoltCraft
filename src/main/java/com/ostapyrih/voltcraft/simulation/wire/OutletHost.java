package com.ostapyrih.voltcraft.simulation.wire;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Something with outlets for plugs: a wall socket, an extension lead, or a generator or inverter with sockets in its front. */
public interface OutletHost {
    BlockPos getBlockPos();

    OutletBank outletBank();

    /** Middle of an outlet, in blocks from the corner of the block space. */
    Vec3 outletPosition(int outlet);

    /** Half the size of the outlet in the block's picture, in blocks; a plug is drawn to fill it. */
    default double outletRadius(int outlet) {
        return 0.125;
    }

    /** Where the outlets look. */
    Direction outletSide();

    /** What the outlet is made for. */
    default PlugType outletType(int outlet) {
        return PlugType.SCHUKO;
    }

    /** Index of the node that feeds the live or L1 (0), neutral (1), L2 (2) or L3 (3) pin: a terminal of a device, a node of a fixture. */
    default int outletNode(int outlet, int pin) {
        return pin;
    }
}
