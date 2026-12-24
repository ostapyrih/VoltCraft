package com.ostapyrih.voltcraft.simulation.wire;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * Where one end of a wire goes: over {@code side} of its block, and what it meets there.
 *
 * @param to what exactly the player joined it to: the terminal of a device, the ordinal of the core a clamp of a
 *           fixture is meant for, or the lane of the next wire; {@link #BY_COLOR} where the colour decides
 */
public record WireEnd(Direction side, Reach reach, int to) {
    public static final int BY_COLOR = -1;

    public WireEnd(Direction side, Reach reach) {
        this(side, reach, BY_COLOR);
    }

    public WireEnd to(int target) {
        return new WireEnd(side, reach, target);
    }

    /** Whether both leave their block the same way. */
    public boolean sameWay(WireEnd other) {
        return side == other.side && reach == other.reach;
    }

    public enum Reach implements StringRepresentable {
        /** Straight on, to the same face of the next block space. */
        FLAT,
        /** Up the wall that stands in the way, within the same block space. */
        INNER,
        /** Round the edge of the block it lies on. */
        OUTER,
        /** To the block on that side: a terminal, a fixture or a bare cable. */
        BLOCK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<WireEnd> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Direction.CODEC.fieldOf("side").forGetter(WireEnd::side),
        StringRepresentable.fromEnum(Reach::values).fieldOf("reach").forGetter(WireEnd::reach),
        Codec.INT.optionalFieldOf("to", BY_COLOR).forGetter(WireEnd::to)
    ).apply(instance, WireEnd::new));

    /** Place of the wire this end meets, and the end that must point back. */
    public record Partner(BlockPos pos, Direction face, WireEnd end) {
    }

    /** Meaningless for {@link Reach#BLOCK}. */
    public Partner partner(BlockPos pos, Direction face) {
        return switch (reach) {
            case FLAT -> new Partner(pos.relative(side), face, new WireEnd(side.getOpposite(), Reach.FLAT));
            case INNER -> new Partner(pos, side, new WireEnd(face, Reach.INNER));
            case OUTER -> new Partner(pos.relative(side).relative(face), side.getOpposite(),
                new WireEnd(face.getOpposite(), Reach.OUTER));
            case BLOCK -> throw new IllegalStateException("A block is not a wire");
        };
    }
}
