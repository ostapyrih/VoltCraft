package com.ostapyrih.voltcraft.simulation.wire;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * One wire across one face of a block space.
 *
 * @param color null for a mains cable, which has a live and a neutral core of its own
 * @param face the side of the block space it is fixed to
 * @param a null while this end is loose
 * @param spot where it lies on its face; null for the usual place of its colour
 */
public record WireRun(ConductorType type, @Nullable WireColor color, Direction face, @Nullable WireEnd a, @Nullable WireEnd b,
                      @Nullable Spot spot) {
    /** The point its ends run to, in pixels from the corner of the block space. The axis of the face means nothing. */
    public record Spot(int x, int y, int z) {
        static final Codec<Spot> CODEC = Codec.INT.listOf(3, 3).xmap(list -> new Spot(list.get(0), list.get(1), list.get(2)),
            spot -> List.of(spot.x, spot.y, spot.z));

        public Spot with(Direction.Axis axis, int value) {
            return new Spot(axis == Direction.Axis.X ? value : x, axis == Direction.Axis.Y ? value : y, axis == Direction.Axis.Z ? value : z);
        }
    }

    /** Lane number of a mains cable; single wires use the ordinal of their colour. */
    public static final int MAINS_LANE = WireColor.values().length;
    private static final List<WireColor> MAINS_CORES = List.of(WireColor.BROWN, WireColor.BLUE);

    public static final Codec<WireRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.xmap(ConductorType::valueOf, ConductorType::name).fieldOf("type").forGetter(WireRun::type),
        WireColor.CODEC.optionalFieldOf("color").forGetter(run -> Optional.ofNullable(run.color)),
        Direction.CODEC.fieldOf("face").forGetter(WireRun::face),
        WireEnd.CODEC.optionalFieldOf("a").forGetter(run -> Optional.ofNullable(run.a)),
        WireEnd.CODEC.optionalFieldOf("b").forGetter(run -> Optional.ofNullable(run.b)),
        Spot.CODEC.optionalFieldOf("spot").forGetter(run -> Optional.ofNullable(run.spot))
    ).apply(instance, (type, color, face, a, b, spot) ->
        new WireRun(type, color.orElse(null), face, a.orElse(null), b.orElse(null), spot.orElse(null))));

    public WireRun(ConductorType type, @Nullable WireColor color, Direction face, @Nullable WireEnd a, @Nullable WireEnd b) {
        this(type, color, face, a, b, null);
    }

    /** Where it lies along {@code axis}, in pixels. */
    public int at(Direction.Axis axis) {
        return spot != null ? axis.choose(spot.x, spot.y, spot.z) : color == null ? 8 : color.lane();
    }

    public WireRun moved(Direction.Axis axis, int value) {
        Spot from = spot != null ? spot : new Spot(at(Direction.Axis.X), at(Direction.Axis.Y), at(Direction.Axis.Z));
        return new WireRun(type, color, face, a, b, from.with(axis, value));
    }

    /** Whether it can be moved along {@code axis} without tearing it off what it is joined to. */
    public boolean isFreeAlong(Direction.Axis axis) {
        return ends().stream().allMatch(end -> end.side().getAxis() == axis);
    }

    public boolean isMains() {
        return color == null;
    }

    public int lane() {
        return color == null ? MAINS_LANE : color.ordinal();
    }

    /** The conductors inside, by the colour of their insulation. */
    public List<WireColor> cores() {
        return color == null ? MAINS_CORES : List.of(color);
    }

    public List<WireEnd> ends() {
        return a == null ? b == null ? List.of() : List.of(b) : b == null ? List.of(a) : List.of(a, b);
    }

    public boolean hasLooseEnd() {
        return a == null || b == null;
    }

    public boolean goesTo(WireEnd end) {
        return end.equals(a) || end.equals(b);
    }

    /** Leads the loose end there; unchanged when both ends are taken. */
    public WireRun joined(WireEnd end) {
        return a == null ? new WireRun(type, color, face, end, b, spot) : b == null ? new WireRun(type, color, face, a, end, spot) : this;
    }

    public WireRun loosened(WireEnd end) {
        return end.equals(a) ? new WireRun(type, color, face, null, b, spot)
            : end.equals(b) ? new WireRun(type, color, face, a, null, spot) : this;
    }
}
