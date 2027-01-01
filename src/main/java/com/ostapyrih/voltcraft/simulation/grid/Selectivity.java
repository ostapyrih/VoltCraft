package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.server.level.ServerLevel;

/**
 * Lets the breaker nearest to a fault open first. One closer to the source waits a tick while another that it
 * alone feeds is about to open, and opens after all when the fault stays.
 */
public final class Selectivity {
    /** A breaker that cannot clear the fault must not hold up the next one for long. */
    private static final int MAX_WAIT_TICKS = 2;
    private final int[] waited;

    public Selectivity(int pairs) {
        waited = new int[pairs];
    }

    /** Whether the pair, whose current is enough to open it, stays closed for this tick. */
    public boolean waits(ServerLevel world, ProtectiveDevice device, int pair) {
        if (waited[pair] < MAX_WAIT_TICKS && feedsOneThatTrips(world, device, pair)) {
            waited[pair]++;
            return true;
        }
        waited[pair] = 0;
        return false;
    }

    private static boolean feedsOneThatTrips(ServerLevel world, ProtectiveDevice device, int pair) {
        IslandContext island = GridManager.get(world).getIslandOf(device);
        if (island == null) {
            return false;
        }
        for (int i = 0; i < island.blocks().size(); i++) {
            if (!(island.blocks().get(i) instanceof ProtectiveDevice other)) {
                continue;
            }
            int[] nodes = island.terminalIndices().get(i);
            for (int p = 0; 2 * p + 1 < nodes.length; p++) {
                if ((other != device || p != pair) && other.wantsToTrip(p)
                    && !ShockHazard.isFed(island, nodes[2 * p], device, pair)
                    && !ShockHazard.isFed(island, nodes[2 * p + 1], device, pair)) {
                    return true;
                }
            }
        }
        return false;
    }
}
