package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.server.level.ServerLevel;

/** A series device that opens by itself. Pairs are counted from 0; pair {@code n} has terminals {@code 2n} and {@code 2n + 1}. */
public interface ProtectiveDevice extends KernelAttachedBlock {
    /** Whether the current of the last tick opens this pair, also right after it has opened in this very tick. */
    boolean wantsToTrip(int pair);

    /** Missing current that opens the pair, in A; 0 when it does not compare the two wires. */
    double leakageLimit(int pair);

    void tripByLeakage(ServerLevel world, int pair);
}
