package com.ostapyrih.voltcraft.simulation.grid;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** One pair of contacts of a protective device. */
record Protection(ProtectiveDevice device, int pair) {
    double limit() {
        return device.leakageLimit(pair);
    }

    void trip(ServerLevel world) {
        device.tripByLeakage(world, pair);
    }

    /** The most sensitive ones: a 100 mA device for the whole house waits for the 30 mA one of the group. */
    static List<Protection> mostSensitive(List<Protection> all) {
        double lowest = all.stream().mapToDouble(Protection::limit).min().orElse(0.0);
        return all.stream().filter(one -> one.limit() == lowest).toList();
    }

    /** Residual-current devices that every way from a source to {@code node} goes through. */
    static List<Protection> residualFeeding(IslandContext island, int node) {
        List<Protection> out = new ArrayList<>();
        for (KernelAttachedBlock block : island.blocks()) {
            if (!(block instanceof ProtectiveDevice device)) {
                continue;
            }
            for (int pair = 0; 2 * pair + 1 < block.getTerminalRoles().length; pair++) {
                if (device.leakageLimit(pair) > 0.0 && !block.isPairOpen(2 * pair) && !ShockHazard.isFed(island, node, block, pair)) {
                    out.add(new Protection(device, pair));
                }
            }
        }
        return out;
    }
}
