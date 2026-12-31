package com.ostapyrih.voltcraft.simulation.wire;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * One wire across one face of a block space.
 *
 * @param color null for a cable, which has two cores of its own
 * @param face the side of the block space it is fixed to
 * @param a null while this end is loose
 * @param more branches of a single wire beyond its two ends
 * @param lane number that tells it from the other wires on the same face, see {@link #laneOf(WireColor)}
 * @param spot where it lies on its face; null for the usual place of its colour
 */
public record WireRun(ConductorType type, @Nullable WireColor color, Direction face, @Nullable WireEnd a, @Nullable WireEnd b,
                      List<WireEnd> more, int lane, @Nullable Spot spot) {
    /** The point its ends run to, in pixels from the corner of the block space. The axis of the face means nothing. */
    public record Spot(int x, int y, int z) {
        static final Codec<Spot> CODEC = Codec.INT.listOf(3, 3).xmap(list -> new Spot(list.get(0), list.get(1), list.get(2)),
            spot -> List.of(spot.x, spot.y, spot.z));

        public Spot with(Direction.Axis axis, int value) {
            return new Spot(axis == Direction.Axis.X ? value : x, axis == Direction.Axis.Y ? value : y, axis == Direction.Axis.Z ? value : z);
        }
    }

    /** Lane number of a mains cable; the first single wire of a colour uses the ordinal of the colour. */
    public static final int MAINS_LANE = WireColor.values().length;
    /** Lanes for more wires of a colour that is already there. */
    public static final int FIRST_SPARE_LANE = MAINS_LANE + 3;
    public static final int LANES = 16;
    private static final List<WireColor> MAINS_CORES = List.of(WireColor.BROWN, WireColor.BLUE);
    private static final List<WireColor> LOW_VOLTAGE_CORES = List.of(WireColor.RED, WireColor.BLACK);

    public static final Codec<WireRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.xmap(ConductorType::valueOf, ConductorType::name).fieldOf("type").forGetter(WireRun::type),
        WireColor.CODEC.optionalFieldOf("color").forGetter(run -> Optional.ofNullable(run.color)),
        Direction.CODEC.fieldOf("face").forGetter(WireRun::face),
        WireEnd.CODEC.optionalFieldOf("a").forGetter(run -> Optional.ofNullable(run.a)),
        WireEnd.CODEC.optionalFieldOf("b").forGetter(run -> Optional.ofNullable(run.b)),
        WireEnd.CODEC.listOf().optionalFieldOf("more", List.of()).forGetter(WireRun::more),
        Codec.INT.optionalFieldOf("lane").forGetter(run -> run.lane == laneOf(run.color) ? Optional.empty() : Optional.of(run.lane)),
        Spot.CODEC.optionalFieldOf("spot").forGetter(run -> Optional.ofNullable(run.spot))
    ).apply(instance, (type, color, face, a, b, more, lane, spot) ->
        new WireRun(type, color.orElse(null), face, a.orElse(null), b.orElse(null), List.copyOf(more),
            lane.orElseGet(() -> laneOf(color.orElse(null))), spot.orElse(null))));

    public WireRun(ConductorType type, @Nullable WireColor color, Direction face, @Nullable WireEnd a, @Nullable WireEnd b) {
        this(type, color, face, a, b, List.of(), laneOf(color), null);
    }

    /** Where it lies along {@code axis}, in pixels. */
    public int at(Direction.Axis axis) {
        return spot != null ? axis.choose(spot.x, spot.y, spot.z) : color == null ? 8 : color.lane();
    }

    public WireRun moved(Direction.Axis axis, int value) {
        Spot from = spot != null ? spot : new Spot(at(Direction.Axis.X), at(Direction.Axis.Y), at(Direction.Axis.Z));
        return new WireRun(type, color, face, a, b, more, lane, from.with(axis, value));
    }

    /** Whether it can be moved along {@code axis} without tearing it off what it is joined to. */
    public boolean isFreeAlong(Direction.Axis axis) {
        return ends().stream().allMatch(end -> end.side().getAxis() == axis);
    }

    /** Two cores in one sheath, for the mains or for low voltage. */
    public boolean isCable() {
        return color == null;
    }

    /** Whether it is the cable with live, neutral and earth. */
    public boolean isMains() {
        return type == ConductorType.MAINS_CABLE;
    }

    /** Whether {@code core} is the neutral or minus of a cable. */
    public boolean isReturn(WireColor core) {
        return color == null && core == cores().getLast();
    }

    /** Usual lane of a colour. */
    public static int laneOf(@Nullable WireColor color) {
        return color == null ? MAINS_LANE : color.ordinal();
    }

    /** Lane of the wire that {@code end} leads to. */
    public int laneAt(WireEnd end) {
        return end.to() >= 0 ? end.to() : lane;
    }

    /** Its end onto the block over {@code side}; null when it does not lead there. */
    @Nullable
    public WireEnd endOnBlock(Direction side) {
        for (WireEnd end : ends()) {
            if (end.side() == side && end.reach() == WireEnd.Reach.BLOCK) {
                return end;
            }
        }
        return null;
    }

    /** The conductors inside, by the colour of their insulation. */
    public List<WireColor> cores() {
        return color != null ? List.of(color) : isMains() ? MAINS_CORES : LOW_VOLTAGE_CORES;
    }

    public List<WireEnd> ends() {
        List<WireEnd> out = new ArrayList<>(more);
        if (b != null) {
            out.addFirst(b);
        }
        if (a != null) {
            out.addFirst(a);
        }
        return List.copyOf(out);
    }

    public boolean hasLooseEnd() {
        return a == null || b == null;
    }

    public boolean goesTo(WireEnd end) {
        return ends().stream().anyMatch(end::sameWay);
    }

    /** With one more end: a loose one if there is any, or else a branch. */
    public WireRun joined(WireEnd end) {
        if (goesTo(end)) {
            return this;
        }
        List<WireEnd> all = new ArrayList<>(ends());
        all.add(end);
        return withEnds(all);
    }

    public WireRun loosened(WireEnd end) {
        List<WireEnd> all = new ArrayList<>(ends());
        return all.removeIf(end::sameWay) ? withEnds(all) : this;
    }

    private WireRun withEnds(List<WireEnd> all) {
        return new WireRun(type, color, face, all.isEmpty() ? null : all.getFirst(), all.size() < 2 ? null : all.get(1),
            all.size() < 3 ? List.of() : List.copyOf(all.subList(2, all.size())), lane, spot);
    }
}
