package com.ostapyrih.voltcraft.client;

import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Plays the loops of engines, transformers and fans. An engine blends an idle loop with one under load. */
final class DeviceLoops {
    private static final double HEARD_WITHIN = 32.0;
    private static final Map<BlockEntity, List<Loop>> PLAYING = new WeakHashMap<>();

    private DeviceLoops() {
    }

    static void tick(BlockEntity device) {
        if (!(device instanceof LoopingDevice looping) || looping.loopLevel() == 0 || !isNear(device)) {
            return;
        }
        List<Loop> playing = PLAYING.get(device);
        if (playing != null && (device.getLevel().getGameTime() % 10 != 0
            || playing.stream().allMatch(Minecraft.getInstance().getSoundManager()::isActive))) {
            return;
        }
        if (playing != null) {
            playing.forEach(Loop::end);
        }
        List<Loop> loops = new ArrayList<>();
        switch (looping.loop()) {
            case ENGINE -> engine(loops, device, 1.0F);
            case BIG_ENGINE -> engine(loops, device, 0.8F);
            case TRANSFORMER -> loops.add(new Loop(device, VoltcraftSounds.TRANSFORMER_HUM, 0.5F, 1.0F, 1.0F, 1.0F));
            case FAN -> loops.add(new Loop(device, VoltcraftSounds.INVERTER_FAN, 0.4F, 1.0F, 0.9F, 1.1F));
        }
        PLAYING.put(device, loops);
        loops.forEach(Minecraft.getInstance().getSoundManager()::play);
    }

    private static void engine(List<Loop> loops, BlockEntity device, float pitch) {
        loops.add(new Loop(device, VoltcraftSounds.GENERATOR_IDLE, 1.0F, 0.2F, pitch, 1.08F * pitch));
        loops.add(new Loop(device, VoltcraftSounds.GENERATOR_LOAD, 0.0F, 1.0F, 0.95F * pitch, 1.05F * pitch));
    }

    private static boolean isNear(BlockEntity device) {
        var player = Minecraft.getInstance().player;
        return player != null && player.distanceToSqr(device.getBlockPos().getCenter()) < HEARD_WITHIN * HEARD_WITHIN;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private static final float FADE_PER_TICK = 0.2F;

        private final BlockEntity device;
        private final float idleVolume;
        private final float fullVolume;
        private final float idlePitch;
        private final float fullPitch;

        Loop(BlockEntity device, SoundEvent sound, float idleVolume, float fullVolume, float idlePitch, float fullPitch) {
            super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.device = device;
            this.idleVolume = idleVolume;
            this.fullVolume = fullVolume;
            this.idlePitch = idlePitch;
            this.fullPitch = fullPitch;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = idlePitch;
            this.x = device.getBlockPos().getX() + 0.5;
            this.y = device.getBlockPos().getY() + 0.5;
            this.z = device.getBlockPos().getZ() + 0.5;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        void end() {
            stop();
        }

        @Override
        public void tick() {
            int level = device.isRemoved() || !isNear(device) ? 0 : ((LoopingDevice) device).loopLevel();
            if (level == 0) {
                volume -= FADE_PER_TICK;
                if (volume <= 0.0F) {
                    volume = 0.0F;
                    stop();
                }
                return;
            }
            float load = (level - 1) / (float) (LoopingDevice.MAX_LEVEL - 1);
            volume = Mth.approach(volume, Mth.lerp(load, idleVolume, fullVolume), FADE_PER_TICK);
            pitch = Mth.approach(pitch, Mth.lerp(load, idlePitch, fullPitch), 0.01F);
        }
    }
}
