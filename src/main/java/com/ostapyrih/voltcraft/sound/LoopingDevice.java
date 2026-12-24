package com.ostapyrih.voltcraft.sound;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.function.Consumer;

/** A block entity that sounds for as long as it works. The client plays the loop, the server only sends its level. */
public interface LoopingDevice {
    int MAX_LEVEL = 8;

    enum Loop { ENGINE, BIG_ENGINE, TRANSFORMER, FAN }

    Loop loop();

    /** 0 is silent, 1 runs without load, {@link #MAX_LEVEL} is full load. */
    int loopLevel();

    static int level(double loadShare) {
        return 1 + (int) Math.round((MAX_LEVEL - 1) * Math.clamp(loadShare, 0.0, 1.0));
    }

    /** Server side: whether a changed level may be sent now, at most twice a second. */
    static boolean isDue(BlockEntity device) {
        return device.getLevel() != null && !device.getLevel().isClientSide() && device.getLevel().getGameTime() % 10 == 0;
    }

    static void send(BlockEntity device) {
        device.getLevel().sendBlockUpdated(device.getBlockPos(), device.getBlockState(), device.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Set by the client; a dedicated server never loads sound classes. */
    final class Client {
        public static Consumer<BlockEntity> ticker = device -> { };

        private Client() {
        }
    }
}
