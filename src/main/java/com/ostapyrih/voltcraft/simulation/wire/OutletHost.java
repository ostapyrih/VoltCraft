package com.ostapyrih.voltcraft.simulation.wire;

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

    /** Where the outlets look. */
    Direction outletSide();

    /** Index of the node that feeds the live (0) or neutral (1) pin: a terminal of a device, a node of a fixture. */
    default int outletNode(int outlet, int pin) {
        return pin;
    }
}
