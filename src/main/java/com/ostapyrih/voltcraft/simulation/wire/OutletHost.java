package com.ostapyrih.voltcraft.simulation.wire;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Something with outlets for plugs: a wall socket, an extension lead, or a generator or inverter with sockets in its front. */
public interface OutletHost {
    BlockPos getBlockPos();

    OutletBank outletBank();

    /** Middle of an outlet, in blocks from the corner of the block space. */
    Vec3 outletPosition(int outlet);

    /** Half the size of the outlet in the block's picture, in blocks, for clicks. Plugs have a size of their own. */
    default double outletRadius(int outlet) {
        return 0.125;
    }

    /** Where the outlets look. */
    Direction outletSide();

    /** Where one outlet looks; most hosts have all of them on one side. */
    default Direction outletSide(int outlet) {
        return outletSide();
    }

    /** Whether a click on any face near an outlet means it: for things too flat to be hit in front. */
    default boolean isClickedFromAnySide() {
        return false;
    }

    /** Devices inside this block that feed its outlets or are fed by them, beside the block itself. */
    default List<? extends KernelAttachedBlock> parts() {
        return List.of();
    }

    /** Grid node of a pin of an outlet that belongs to one of {@link #parts}; null for the usual ones. */
    @Nullable
    default BlockPos partPin(int outlet, int pin) {
        return null;
    }

    /** What the outlet is made for. */
    default PlugType outletType(int outlet) {
        return PlugType.SCHUKO;
    }

    /** Index of the node that feeds the live or L1 (0), neutral (1), L2 (2) or L3 (3) pin: a terminal of a device, a node of a fixture. */
    default int outletNode(int outlet, int pin) {
        return pin;
    }
}
