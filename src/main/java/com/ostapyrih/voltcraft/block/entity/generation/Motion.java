package com.ostapyrih.voltcraft.block.entity.generation;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What turns on a device, for its picture only. The server tells of each stroke; the rest is reckoned while drawing. */
public final class Motion {
    /** Block event: the crank was pushed, or the cord pulled. */
    public static final int STROKE = 1;
    private static final double TURNS_PER_SECOND = 2.5;
    private static final double TICKS_PER_SECOND = 20.0;

    private double speed;
    private double angle = 0.5 * Math.PI;
    private double lastTime = Double.NaN;
    private double strokeTime = Double.NEGATIVE_INFINITY;

    /** Shows a stroke to everyone who sees the block. */
    public static void send(Level level, BlockEntity device) {
        level.blockEvent(device.getBlockPos(), device.getBlockState().getBlock(), STROKE, 0);
    }

    public void stroke(double time, double push) {
        speed = Math.min(1.0, speed + push);
        strokeTime = time;
    }

    /** Moves on to {@code time} (in ticks) while the speed nears {@code target}. Returns the angle in radians. */
    public double advance(double time, double target, double ratePerSecond) {
        double seconds = Double.isNaN(lastTime) ? 0.0 : Math.clamp((time - lastTime) / TICKS_PER_SECOND, 0.0, 1.0);
        lastTime = time;
        speed += (target - speed) * (1.0 - Math.exp(-ratePerSecond * seconds));
        angle = (angle + 2.0 * Math.PI * TURNS_PER_SECOND * speed * seconds) % (2.0 * Math.PI);
        return angle;
    }

    public double ticksSinceStroke(double time) {
        return time - strokeTime;
    }

    /** A device with something that turns. */
    public interface Moving {
        Motion motion();
    }
}
