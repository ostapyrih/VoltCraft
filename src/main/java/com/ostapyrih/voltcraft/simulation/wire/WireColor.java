package com.ostapyrih.voltcraft.simulation.wire;


import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import net.minecraft.util.StringRepresentable;

/**
 * Colour of a wire's insulation. It only helps the player to tell wires apart: a wire goes where it was led. The one
 * exception is {@link #EARTH}, which goes to cases and ground rods. Wires laid without a player still go by colour.
 * The ordinal is the number of the colour's node in a junction box.
 */
public enum WireColor implements StringRepresentable {
    BROWN("brown", 8, 0x8A4A1F),
    BLUE("blue", 12, 0x2F62C9),
    RED("red", 4, 0xC8322B),
    BLACK("black", 6, 0x2A2A30),
    GREY("grey", 10, 0x8B949E),
    /** Protective earth, yellow-green. No part of the circuit, see {@code Earthing}. */
    EARTH("earth", 14, 0x9BC31C);

    @SuppressWarnings("deprecation")
    public static final StringRepresentable.EnumCodec<WireColor> CODEC = StringRepresentable.fromEnum(WireColor::values);

    private final String name;
    private final int lane;
    private final int rgb;

    WireColor(String name, int lane, int rgb) {
        this.name = name;
        this.lane = lane;
        this.rgb = rgb;
    }

    /** Distance from the block's edge in pixels; the same on every face, so that wires meet at corners. */
    public int lane() {
        return lane;
    }

    public int rgb() {
        return rgb;
    }

    /** Whether an electrician would put this colour on such a terminal. */
    public boolean fits(TerminalRole role) {
        return switch (role) {
            case POSITIVE -> this == RED;
            case NEGATIVE -> this == BLACK;
            case LIVE, LINE_1 -> this == BROWN;
            case LINE_2 -> this == BLACK;
            case LINE_3 -> this == GREY;
            case NEUTRAL -> this == BLUE;
            case POSITIVE_OR_LIVE -> this == RED || this == BROWN;
            case NEGATIVE_OR_NEUTRAL -> this == BLACK || this == BLUE;
            case CONTACT -> this != BLUE && this != EARTH;
            case ENERGY -> false;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
