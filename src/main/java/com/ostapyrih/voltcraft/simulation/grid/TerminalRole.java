package com.ostapyrih.voltcraft.simulation.grid;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import com.ostapyrih.voltcraft.api.device.CurrentType;

/** What a terminal of a device is for. */
public enum TerminalRole {
    POSITIVE, NEGATIVE, LIVE, NEUTRAL,
    /** Lines of a three-phase supply. */
    LINE_1, LINE_2, LINE_3,
    /** Plus on DC, live on AC. */
    POSITIVE_OR_LIVE,
    NEGATIVE_OR_NEUTRAL,
    /** One end of a breaker or fuse; either way round. */
    CONTACT,
    /** Forge Energy port. */
    ENERGY;

    /** Minus or neutral. */
    public boolean isReturn() {
        return this == NEGATIVE || this == NEUTRAL || this == NEGATIVE_OR_NEUTRAL;
    }

    /** Whether a mains cable may end here. */
    public boolean isAc() {
        return this != POSITIVE && this != NEGATIVE && this != ENERGY;
    }

    /** Whether a low-voltage cable may end here. */
    public boolean isDc() {
        return this == POSITIVE || this == NEGATIVE || this == POSITIVE_OR_LIVE || this == NEGATIVE_OR_NEUTRAL || this == CONTACT;
    }

    public static TerminalRole plus(CurrentType current) {
        return switch (current) {
            case DC -> POSITIVE;
            case AC -> LIVE;
            case ANY -> POSITIVE_OR_LIVE;
        };
    }

    public static TerminalRole minus(CurrentType current) {
        return switch (current) {
            case DC -> NEGATIVE;
            case AC -> NEUTRAL;
            case ANY -> NEGATIVE_OR_NEUTRAL;
        };
    }

    /** Name for players. */
    public Component text() {
        return Component.translatable("voltcraft.terminal." + name().toLowerCase(Locale.ROOT));
    }
}
