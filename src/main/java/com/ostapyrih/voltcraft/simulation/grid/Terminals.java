package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Terminals that share a face of a device. Each is a screw of its own: a thin wire takes the one it was led to,
 * and a whole-block conductor touches all of them at once, which is a short circuit.
 */
public final class Terminals {
    /** Columns of the screw middles, in pixels from the viewer's left, by the number of screws on the face. */
    private static final double[][] COLUMNS = {{8.0}, {5.0, 11.0}, {3.0, 8.0, 13.0}, {2.0, 6.0, 10.0, 14.0}};
    private static final double SCREW_HEIGHT = 4.0;
    /** From the edge of the lid to a screw on it. */
    private static final double ON_LID = 3.0;

    private Terminals() {
    }

    /** Both terminals of a pair side by side on {@code first}, those of the second pair on {@code second}. */
    public static BlockPos[] pairs(BlockPos pos, Direction first, Direction second) {
        return new BlockPos[]{pos.relative(first), pos.relative(first), pos.relative(second), pos.relative(second)};
    }

    /** Whether another screw sits on the same face as terminal {@code index}. The neutral of three lines is one screw. */
    static boolean isShared(BlockPos[] terminals, TerminalRole[] roles, int index) {
        for (int i = 0; i < terminals.length; i++) {
            if (i != index && terminals[index].equals(terminals[i]) && roles[i] != roles[index]) {
                return true;
            }
        }
        return false;
    }

    /** First terminal that is the same screw as {@code index}. */
    static int sameScrew(BlockPos[] terminals, TerminalRole[] roles, int index) {
        for (int i = 0; i < index; i++) {
            if (terminals[index].equals(terminals[i]) && roles[i] == roles[index]) {
                return i;
            }
        }
        return index;
    }

    /** Screws towards the block space {@code outside}, one entry each, from the viewer's left. */
    private static List<Integer> screws(KernelAttachedBlock device, BlockPos outside) {
        BlockPos[] terminals = device.getTerminalPositions();
        TerminalRole[] roles = device.getTerminalRoles();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < terminals.length; i++) {
            if (outside.equals(terminals[i]) && sameScrew(terminals, roles, i) == i) {
                out.add(i);
            }
        }
        out.sort(Comparator.comparing(i -> roles[i].isReturn()));
        return out;
    }

    /**
     * Terminal that takes a single wire of {@code color} coming from {@code outside}; -1 when there is none.
     * A lone screw takes any colour, for the player may lead the wire onto it.
     */
    public static int forWire(KernelAttachedBlock device, BlockPos outside, WireColor color) {
        List<Integer> screws = screws(device, outside);
        for (int i : screws) {
            if (color.fits(device.getTerminalRoles()[i])) {
                return i;
            }
        }
        return screws.size() == 1 ? screws.getFirst() : -1;
    }

    /** Terminal a single wire at {@code outside} is on: the one it was led to, or else the one of its colour; -1 for none. */
    public static int forRun(KernelAttachedBlock device, BlockPos outside, WireRun run) {
        for (WireEnd end : run.ends()) {
            if (end.reach() == WireEnd.Reach.BLOCK && end.to() >= 0 && outside.relative(end.side()).equals(device.getBlockPos())) {
                BlockPos[] terminals = device.getTerminalPositions();
                return end.to() < terminals.length && outside.equals(terminals[end.to()]) ? end.to() : -1;
            }
        }
        return forWire(device, outside, run.color());
    }

    /** The terminal nearest to {@code hit} on {@code side}; -1 when that side has none. */
    public static int nearest(KernelAttachedBlock device, Direction side, Vec3 hit) {
        List<Integer> screws = screws(device, device.getBlockPos().relative(side));
        double best = Double.MAX_VALUE;
        int found = -1;
        for (int k = 0; k < screws.size(); k++) {
            double distance = Math.abs(column(k, screws.size()) - 8.0 - across(device.getBlockPos(), side, hit));
            if (distance < best) {
                best = distance;
                found = screws.get(k);
            }
        }
        return found;
    }

    private static double column(int k, int count) {
        return count <= COLUMNS.length ? COLUMNS[count - 1][k] : 16.0 * (k + 0.5) / count;
    }

    /** Direction to the right for someone who looks at {@code side} of a block. */
    public static Direction right(Direction side) {
        return side.getAxis().isVertical() ? Direction.EAST : side.getCounterClockWise();
    }

    private static double across(BlockPos pos, Direction side, Vec3 hit) {
        Direction right = right(side);
        Vec3 offset = hit.subtract(Vec3.atCenterOf(pos)).scale(16.0);
        return offset.x * right.getStepX() + offset.z * right.getStepZ();
    }

    /** A screw a wire is led to, in pixels from the corner of the block space the wire comes from. */
    public record Screw(WireColor core, Vec3 at) {
    }

    /** Screws for the cores of {@code run}, which lies in {@code outside} and leads to the device over {@code side}. */
    public static List<Screw> screwsFor(BlockGetter level, KernelAttachedBlock device, BlockPos outside, Direction side, WireRun run) {
        List<Integer> all = screws(device, outside);
        List<Screw> out = new ArrayList<>();
        for (WireColor core : run.cores()) {
            int terminal = WireGraph.terminalFor(device, outside, run, core);
            int k = terminal < 0 ? -1 : all.indexOf(sameScrew(device.getTerminalPositions(), device.getTerminalRoles(), terminal));
            if (k >= 0) {
                out.add(new Screw(core, position(level, device, side, column(k, all.size()))));
            }
        }
        return out;
    }

    /** @param side towards the device */
    private static Vec3 position(BlockGetter level, KernelAttachedBlock device, Direction side, double column) {
        BlockPos pos = device.getBlockPos();
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        double top = shape.isEmpty() ? 16.0 : Math.min(16.0, 16.0 * shape.max(Direction.Axis.Y));
        Direction face = side.getOpposite();
        Direction right = right(face);
        double inwards = device.hasScrewsOnLid() && side.getAxis().isHorizontal() ? ON_LID : 0.0;
        double height = side.getAxis().isVertical() ? 8.0 : inwards > 0.0 ? top : Math.min(SCREW_HEIGHT, top - 1.0);
        // The plane between the two blocks, then along the face, then up.
        Vec3 plane = new Vec3(8.0, height, 8.0).add(Vec3.atLowerCornerOf(side.getNormal()).scale(8.0 + inwards));
        return plane.add(Vec3.atLowerCornerOf(right.getNormal()).scale(column - 8.0));
    }
}
