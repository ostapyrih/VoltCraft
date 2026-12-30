package com.ostapyrih.voltcraft.api.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A breaker or fuse has opened by itself, or was made ready again. Posted once for each on
 * {@code NeoForge.EVENT_BUS}, on the server, after the tick in which it happened. It only informs. Since 1.6.
 */
public final class ProtectionEvent extends Event {
    public enum Kind {
        TRIPPED,
        /** Switched on again, or fitted with a new cartridge. */
        RESET
    }

    private final ServerLevel level;
    private final BlockPos pos;
    private final Kind kind;

    public ProtectionEvent(ServerLevel level, BlockPos pos, Kind kind) {
        this.level = level;
        this.pos = pos;
        this.kind = kind;
    }

    public ServerLevel level() {
        return level;
    }

    /** The breaker, fuse box or distribution panel. */
    public BlockPos pos() {
        return pos;
    }

    public Kind kind() {
        return kind;
    }
}
