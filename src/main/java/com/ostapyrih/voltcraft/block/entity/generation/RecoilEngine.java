package com.ostapyrih.voltcraft.block.entity.generation;

import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * An engine started by pulling a cord. A cold one takes two to five pulls, one that ran within the last
 * half an hour (25 s of play) one or two; how many is drawn anew every time.
 */
public final class RecoilEngine {
    public static final int COLD_PULLS_MIN = 2;
    public static final int COLD_PULLS_MAX = 5;
    public static final int WARM_PULLS_MAX = 2;
    /** The cord has to wind back before the next pull. */
    public static final int PULL_TICKS = 12;
    /** From the first ignition to full speed; the output stays dead until then. */
    public static final int RUN_UP_TICKS = 30;
    /** Share of its full speed that a pull gives the flywheel. */
    static final double PULL_SPEED = 0.45;
    private static final int WARM_TICKS = 500;
    private static final float PULL_EXHAUSTION = 0.4F;

    private boolean on;
    private int runUp;
    /** Pulls left until it catches; 0 when not drawn yet. */
    private int pullsLeft;
    private long lastRun = Long.MIN_VALUE;
    private long lastPull = Long.MIN_VALUE;

    public boolean isOn() {
        return on;
    }

    public boolean isUpToSpeed() {
        return on && runUp == 0;
    }

    /** Runs at full speed at once, without the cord. */
    public void start() {
        on = true;
        runUp = 0;
        pullsLeft = 0;
    }

    /** One pull of the cord; does nothing while the cord winds back. */
    public void pull(ServerLevel level, BlockPos pos, boolean fuelled) {
        long now = level.getGameTime();
        if (on || (lastPull <= now && lastPull > now - PULL_TICKS)) {
            return;
        }
        lastPull = now;
        BlockEntity device = level.getBlockEntity(pos);
        if (device != null) {
            Motion.send(level, device);
        }
        if (pullsLeft <= 0) {
            boolean warm = lastRun <= now && lastRun > now - WARM_TICKS;
            pullsLeft = warm ? level.random.nextIntBetweenInclusive(1, WARM_PULLS_MAX)
                : level.random.nextIntBetweenInclusive(COLD_PULLS_MIN, COLD_PULLS_MAX);
        }
        if (!fuelled || --pullsLeft > 0) {
            VoltcraftSounds.play(level, pos, VoltcraftSounds.GENERATOR_PULL);
            return;
        }
        on = true;
        runUp = RUN_UP_TICKS;
        VoltcraftSounds.play(level, pos, VoltcraftSounds.GENERATOR_START);
    }

    public void stop(ServerLevel level, BlockPos pos) {
        if (on) {
            shutDown(level);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.GENERATOR_STOP);
        }
    }

    public void tick(ServerLevel level, BlockPos pos, boolean fuelled) {
        if (!on) {
            return;
        }
        if (runUp > 0) {
            runUp--;
        }
        if (!fuelled) {
            shutDown(level);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.GENERATOR_STALL);
        }
    }

    private void shutDown(ServerLevel level) {
        on = false;
        runUp = 0;
        pullsLeft = 0;
        lastRun = level.getGameTime();
    }

    /** An empty hand: pulls the cord of a still engine, sneaking stops a running one. False asks for the readings. */
    public boolean use(ServerLevel level, BlockPos pos, Player player, boolean fuelled) {
        if (on == player.isSecondaryUseActive()) {
            if (on) {
                stop(level, pos);
            } else {
                player.causeFoodExhaustion(PULL_EXHAUSTION);
                pull(level, pos, fuelled);
                if (!fuelled) {
                    player.displayClientMessage(Component.translatable("block.voltcraft.generator.no_fuel").withStyle(ChatFormatting.GOLD), true);
                }
            }
            return true;
        }
        return false;
    }

    public void save(CompoundTag tag) {
        tag.putBoolean("engine_on", on);
        tag.putInt("engine_run_up", runUp);
        tag.putInt("engine_pulls_left", pullsLeft);
        tag.putLong("engine_last_run", lastRun);
    }

    public void load(CompoundTag tag) {
        on = tag.getBoolean("engine_on");
        runUp = tag.getInt("engine_run_up");
        pullsLeft = tag.getInt("engine_pulls_left");
        lastRun = tag.contains("engine_last_run") ? tag.getLong("engine_last_run") : Long.MIN_VALUE;
    }
}
