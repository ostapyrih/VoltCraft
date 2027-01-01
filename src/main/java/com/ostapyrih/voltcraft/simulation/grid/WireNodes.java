package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Keys of grid nodes that are not a whole block: several of them share one position. The number of the
 * node is hidden in a height far above the world.
 */
public final class WireNodes {
    static final int STEP = 10_000;
    static final int RUN_SLOT = 100;
    private static final int RUNS_PER_FACE = WireRun.LANES;
    static final int HOST_SLOT = 200;
    /** Nodes a fixture can have. */
    static final int HOST_NODES = 30;
    public static final int CORD_SLOT = 230;
    private static final int ADAPTER_SLOT = 300;
    private static final int ADAPTER_PINS = 4;
    private static final int NEUTRAL_SLOT = 250;
    private static final int CASE_SLOT = 251;
    private static final int SOIL_SLOT = 252;

    private WireNodes() {
    }

    static boolean isVirtual(BlockPos node) {
        return node.getY() >= STEP / 2;
    }

    private static BlockPos key(BlockPos pos, int slot) {
        return pos.above(STEP * slot);
    }

    public static int slot(BlockPos node) {
        return Math.floorDiv(node.getY() + STEP / 2, STEP);
    }

    /** Position in the world. */
    public static BlockPos real(BlockPos node) {
        return isVirtual(node) ? node.below(STEP * slot(node)) : node;
    }

    public static BlockPos run(BlockPos pos, WireRun run, WireColor core) {
        int lane = run.isCable() ? WireRun.MAINS_LANE + (run.isReturn(core) ? 1 : core == WireColor.EARTH ? 2 : 0) : run.lane();
        return key(pos, RUN_SLOT + run.face().get3DDataValue() * RUNS_PER_FACE + lane);
    }

    /** Face of the wire whose key has this slot. */
    public static Direction runFace(int slot) {
        return Direction.from3DDataValue((slot - RUN_SLOT) / RUNS_PER_FACE);
    }

    /** Lane of the wire whose key has this slot. */
    public static int runLane(int slot) {
        int lane = (slot - RUN_SLOT) % RUNS_PER_FACE;
        return lane > WireRun.MAINS_LANE && lane < WireRun.FIRST_SPARE_LANE ? WireRun.MAINS_LANE : lane;
    }

    /** Node of a fixture. Nodes 0 and 1 of a device with a plug are the live and neutral pin. */
    public static BlockPos host(BlockPos pos, int index) {
        return key(pos, HOST_SLOT + index);
    }

    /** Names the cord of an outlet when it burns through; not a node. */
    static BlockPos cord(BlockPos pos, int outlet) {
        return key(pos, CORD_SLOT + outlet);
    }

    /** Where the grid keeps an adapter that sits in an outlet; its pins are {@link #host} nodes of this place. */
    public static BlockPos adapter(BlockPos pos, int outlet) {
        return key(pos, ADAPTER_SLOT + ADAPTER_PINS * outlet);
    }

    /** The metal case of a device or fixture, or the head of a ground rod: what a protective earth wire ends on. */
    public static BlockPos enclosure(BlockPos pos) {
        return key(pos, CASE_SLOT);
    }

    /** The mass of earth, as the network with this rod in it sees it. */
    static BlockPos soil(BlockPos rod) {
        return key(rod, SOIL_SLOT);
    }

    /** Joins the neutral cores of mains cables at a block that only breaks the live. */
    static BlockPos neutral(BlockPos pos) {
        return key(pos, NEUTRAL_SLOT);
    }
}
