package com.ostapyrih.voltcraft.simulation.wire;


import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * A block space with thin wires in it, or a fixture on a wall that wires lead to. Its block entity only
 * holds data and never ticks.
 */
public interface WireHost {
    /** Two nodes of a fixture that are connected inside it. */
    record Joint(int a, int b, double ohms) {
    }

    /**
     * A cord from an outlet to a device with a plug.
     *
     * @param length in blocks
     */
    record Cord(int outlet, BlockPos device, double length) {
    }

    BlockPos getBlockPos();

    default List<WireRun> runs() {
        return List.of();
    }

    @Nullable
    default WireRun run(Direction face, int lane) {
        for (WireRun run : runs()) {
            if (run.face() == face && run.lane() == lane) {
                return run;
            }
        }
        return null;
    }

    /** Face of the block space a fixture is fixed to; null for plain wiring. */
    @Nullable
    default Direction fixtureFace() {
        return null;
    }

    /**
     * Node of a fixture that takes a core of a wire coming in over {@code side}; -1 when there is no place for it.
     *
     * @param sides all sides wires come in over
     */
    default int contact(Direction side, Set<Direction> sides, WireColor core) {
        return -1;
    }

    default List<Joint> joints() {
        return List.of();
    }

    default List<Cord> cords() {
        return List.of();
    }

    /** Pulls out plugs whose device is gone. */
    default void checkCords(ServerLevel world) {
    }

    /** Something here burned through; {@code slot} is the {@link WireNodes#slot} of its key. */
    default void burn(ServerLevel world, int slot) {
    }

    /** Nodes a meter touches here: one of a single wire, live and neutral of a mains cable; null when there is none. */
    @Nullable
    BlockPos[] probeNodes(@Nullable net.minecraft.world.phys.Vec3 hit);
}
