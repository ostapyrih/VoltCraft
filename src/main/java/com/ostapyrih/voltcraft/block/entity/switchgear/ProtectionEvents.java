package com.ostapyrih.voltcraft.block.entity.switchgear;

import com.ostapyrih.voltcraft.api.grid.ProtectionEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/** Tells other mods about trips and resets. */
public final class ProtectionEvents {
    private ProtectionEvents() {
    }

    /** Queued, so that a listener may change blocks without disturbing the calculation of the grid. */
    public static void post(@Nullable Level level, BlockPos pos, boolean tripped) {
        if (level instanceof ServerLevel world) {
            ProtectionEvent event = new ProtectionEvent(world, pos.immutable(),
                tripped ? ProtectionEvent.Kind.TRIPPED : ProtectionEvent.Kind.RESET);
            world.getServer().tell(new TickTask(world.getServer().getTickCount(), () -> NeoForge.EVENT_BUS.post(event)));
        }
    }
}
