package com.ostapyrih.voltcraft.simulation.generation;

import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * How much of a panel the sun reaches past walls, trees and other panels. Rays go from points of the panel to the
 * sun, which moves in the plane of east and west, so each stays in its own row of blocks. Looked at anew only when
 * the sun has moved or some time has passed.
 */
public final class PanelShade {
    /** Points along east and west, where shadows move, and along north and south. */
    private static final int POINTS_X = 8;
    private static final int POINTS_Z = 2;
    private static final int REACH = 32;
    private static final int LOOK_EVERY_TICKS = 40;
    private static final double SUN_MOVED = Math.toRadians(0.5);
    private static final double PIXEL = 1.0 / 16.0;

    /**
     * A flat rectangle in its block.
     *
     * @param facing where it leans to
     * @param middle height of its middle, in pixels
     * @param half half its size along north and south and along east and west, in pixels
     */
    public record Surface(Direction facing, double tiltDegrees, double middle, double half) {
        public static Surface of(BlockState panel) {
            return new Surface(panel.getValue(BlockStateProperties.HORIZONTAL_FACING), SolarPanelBlock.degrees(panel),
                SolarPanelBlock.middle(panel.getValue(SolarPanelBlock.TILT)), 8.0);
        }

        Vec3 centre() {
            return new Vec3(0.5, middle * PIXEL, 0.5);
        }

        Vec3 normal() {
            double tilt = Math.toRadians(tiltDegrees);
            return new Vec3(facing.getStepX() * Math.sin(tilt), Math.cos(tilt), facing.getStepZ() * Math.sin(tilt));
        }

        /** Point of the surface, {@code x} and {@code z} from -1 to 1 along its sides. */
        Vec3 point(double x, double z) {
            double tilt = Math.toRadians(tiltDegrees);
            double along = (facing.getStepX() * x + facing.getStepZ() * z) * half * PIXEL;
            Vec3 across = new Vec3(facing.getStepX() == 0 ? x : 0.0, 0.0, facing.getStepZ() == 0 ? z : 0.0).scale(half * PIXEL);
            return centre().add(across).add(facing.getStepX() * along * Math.cos(tilt), -along * Math.sin(tilt), facing.getStepZ() * along * Math.cos(tilt));
        }

        /** Whether a ray from {@code from} towards {@code way} meets it; both from the corner of its block. */
        boolean stops(Vec3 from, Vec3 way) {
            Vec3 normal = normal();
            double slope = normal.dot(way);
            if (Math.abs(slope) < 1.0e-6) {
                return false;
            }
            double distance = normal.dot(centre().subtract(from)) / slope;
            if (distance < 1.0e-4) {
                return false;
            }
            Vec3 off = from.add(way.scale(distance)).subtract(centre());
            double side = facing.getStepX() == 0 ? off.x : off.z;
            double along = off.subtract(facing.getStepX() == 0 ? off.x : 0.0, 0.0, facing.getStepZ() == 0 ? off.z : 0.0).length();
            double limit = half * PIXEL + 1.0e-6;
            return Math.abs(side) <= limit && along <= limit;
        }
    }

    private double lit = 1.0;
    private double lookedAtAngle = Double.NaN;
    private long lookAgain;
    private Surface looked;

    /** Share of the panel in the sun, 0 to 1. */
    public double lit(ServerLevel level, BlockPos pos, Surface surface, double hourAngle) {
        long now = level.getGameTime();
        if (now >= lookAgain || !surface.equals(looked) || !(Math.abs(hourAngle - lookedAtAngle) < SUN_MOVED)) {
            lit = look(level, pos, surface, hourAngle);
            looked = surface;
            lookedAtAngle = hourAngle;
            lookAgain = now + LOOK_EVERY_TICKS;
        }
        return lit;
    }

    private static double look(ServerLevel level, BlockPos pos, Surface surface, double hourAngle) {
        Vec3 way = new Vec3(-Math.sin(hourAngle), Math.cos(hourAngle), 0.0);
        if (way.y <= 0.0 || Math.abs(way.x) < 1.0e-3) {
            return 1.0;
        }
        int free = 0;
        for (int i = 0; i < POINTS_X; i++) {
            for (int j = 0; j < POINTS_Z; j++) {
                Vec3 from = surface.point((2.0 * i + 1.0) / POINTS_X - 1.0, (2.0 * j + 1.0) / POINTS_Z - 1.0);
                free += reachesSun(level, pos, from, way) ? 1 : 0;
            }
        }
        return free / (double) (POINTS_X * POINTS_Z);
    }

    private static boolean reachesSun(ServerLevel level, BlockPos pos, Vec3 from, Vec3 way) {
        int step = way.x > 0.0 ? 1 : -1;
        int x = 0;
        int y = 0;
        BlockPos.MutableBlockPos cursor = pos.mutable();
        while (Math.abs(x) <= REACH && pos.getY() + y < level.getMaxBuildHeight()) {
            double toSide = ((step > 0 ? x + 1 : x) - from.x) / way.x;
            double toTop = (y + 1 - from.y) / way.y;
            if (toSide < toTop) {
                x += step;
            } else {
                y++;
            }
            cursor.set(pos.getX() + x, pos.getY() + y, pos.getZ());
            if (!level.isLoaded(cursor)) {
                return true;
            }
            BlockState state = level.getBlockState(cursor);
            if (state.getBlock() instanceof SolarPanelBlock ? Surface.of(state).stops(from.subtract(x, y, 0.0), way)
                : state.getLightBlock(level, cursor) > 0) {
                return false;
            }
        }
        return true;
    }
}
