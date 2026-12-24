package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeLoadElement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeGeneratorElement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Frozen terminal-layout convention tests.
 *
 * <p>Pure Java + adapter statics, no server, no registries. The same hard
 * environment constraint as the other adapter suites applies:
 * {@code BlockEntity.&lt;clinit&gt;} touches {@code Registries}, so no test may
 * load/initialize an outer {@code BlockEntity} subclass. Only the static nested
 * element classes ({@code BatteryElement}, {@code ConverterElement}) plus the
 * registry-free {@code BlockPos}/{@code Direction} value types are touched here;
 * the outer glue is covered by the GameTests.</p>
 *
 * <p>Convention under test: battery-like blocks expose {@code [front (-), back (+)]}; converters have both screws
 * of a pair on one face, plus before minus.</p>
 */
class TerminalLayoutTest {

    private static BlockPos pos(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    private static int manhattan(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY())
            + Math.abs(a.getZ() - b.getZ());
    }

    /** A cable at {@code c} touches terminal {@code t} when coincident or 6-adjacent. */
    private static boolean touches(BlockPos c, BlockPos t) {
        return c.equals(t) || manhattan(c, t) == 1;
    }

    private static boolean touchesAny(BlockPos c, BlockPos[] terminals) {
        for (BlockPos t : terminals) {
            if (touches(c, t)) {
                return true;
            }
        }
        return false;
    }

    /** The 6 face-adjacent cable candidate cells around a block position. */
    private static BlockPos[] faceNeighbors(BlockPos p) {
        return new BlockPos[]{
            pos(p.getX() + 1, p.getY(), p.getZ()), pos(p.getX() - 1, p.getY(), p.getZ()),
            pos(p.getX(), p.getY() + 1, p.getZ()), pos(p.getX(), p.getY() - 1, p.getZ()),
            pos(p.getX(), p.getY(), p.getZ() + 1), pos(p.getX(), p.getY(), p.getZ() - 1)
        };
    }

    @Test
    void batteryTerminalPositionsAreOppositeHorizontalFaces() {
        assertArrayEquals(new int[]{0, 0, -1}, BatteryElement.TERMINAL_OFFSETS[0]);
        assertArrayEquals(new int[]{0, 0, 1}, BatteryElement.TERMINAL_OFFSETS[1]);
        BlockPos p = pos(10, 64, -3);
        int[] plus = BatteryElement.TERMINAL_OFFSETS[0];
        int[] minus = BatteryElement.TERMINAL_OFFSETS[1];
        BlockPos t0 = p.offset(plus[0], plus[1], plus[2]);
        BlockPos t1 = p.offset(minus[0], minus[1], minus[2]);
        assertEquals(p.north(), t0);
        assertEquals(p.south(), t1);
        assertEquals(1, manhattan(p, t0));
        assertEquals(1, manhattan(p, t1));
        assertEquals(2, manhattan(t0, t1));
    }

    @Test
    void pairsSitSideBySideOnTheirFaces() {
        BlockPos p = pos(10, 64, -3);
        assertArrayEquals(new BlockPos[]{p.south(), p.south(), p.north(), p.north()}, Terminals.pairs(p, Direction.SOUTH, Direction.NORTH));
    }

    /** Two different screws on one face are separate; the neutral of three lines is one screw. */
    @Test
    void screwsOnOneFaceStaySeparate() {
        BlockPos back = pos(0, 0, 1);
        BlockPos[] terminals = {back, back, back, back, back, back};
        TerminalRole[] roles = {TerminalRole.LINE_1, TerminalRole.NEUTRAL, TerminalRole.LINE_2, TerminalRole.NEUTRAL,
            TerminalRole.LINE_3, TerminalRole.NEUTRAL};
        assertEquals(2, Terminals.sameScrew(terminals, roles, 2));
        assertEquals(1, Terminals.sameScrew(terminals, roles, 5));
        assertTrue(Terminals.isShared(terminals, roles, 1));
        assertFalse(Terminals.isShared(new BlockPos[]{back, back.north(2)},
            new TerminalRole[]{TerminalRole.POSITIVE, TerminalRole.NEGATIVE}, 0));
    }

    @Test
    void batteryTerminalsRotateWithFacing() {
        BlockPos p = pos(10, 64, -3);

        // NORTH facing: FRONT (-) = north, BACK (+) = south
        BlockPos[] north = BatteryElement.resolveTerminals(p, Direction.NORTH);
        assertEquals(p.north(), north[0]);
        assertEquals(p.south(), north[1]);

        // SOUTH facing: FRONT (-) = south, BACK (+) = north
        BlockPos[] south = BatteryElement.resolveTerminals(p, Direction.SOUTH);
        assertEquals(p.south(), south[0]);
        assertEquals(p.north(), south[1]);

        // EAST facing: FRONT (-) = east, BACK (+) = west
        BlockPos[] east = BatteryElement.resolveTerminals(p, Direction.EAST);
        assertEquals(p.east(), east[0]);
        assertEquals(p.west(), east[1]);

        // WEST facing: FRONT (-) = west, BACK (+) = east
        BlockPos[] west = BatteryElement.resolveTerminals(p, Direction.WEST);
        assertEquals(p.west(), west[0]);
        assertEquals(p.east(), west[1]);
    }

    @Test
    void allTwoTerminalBlocksShareConsistentLayout() {
        BlockPos p = pos(5, 64, 5);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos[] batt = BatteryElement.resolveTerminals(p, dir);
            BlockPos[] load = CreativeLoadElement.resolveTerminals(p, dir);
            BlockPos[] gen = CreativeGeneratorElement.resolveTerminals(p, dir);

            assertArrayEquals(batt, load, "CreativeLoad must match Battery terminal layout for facing " + dir);
            assertArrayEquals(batt, gen, "CreativeGenerator must match Battery terminal layout for facing " + dir);
        }
    }
}
