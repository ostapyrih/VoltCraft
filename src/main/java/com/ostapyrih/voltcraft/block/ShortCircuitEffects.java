package com.ostapyrih.voltcraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** What a short circuit looks like in the world. */
public final class ShortCircuitEffects {
    private ShortCircuitEffects() {
    }

    public static void spark(@Nullable ServerLevel level, BlockPos pos) {
        if (level != null) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 30, 0.4, 0.2, 0.4, 0.3);
            level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.7F, 1.6F);
        }
    }

    /** Destroys a burnt-out device without a drop, after the grid has finished its tick. */
    public static void burnOut(@Nullable ServerLevel level, BlockEntity device) {
        if (level == null) {
            return;
        }
        BlockPos pos = device.getBlockPos();
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            if (level.getBlockEntity(pos) == device) {
                spark(level, pos);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.02);
                level.destroyBlock(pos, false);
            }
        }));
    }
}
