package com.ostapyrih.voltcraft.client;

import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.WireShapes;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd.Reach;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

/** Thin wires, baked into the chunk like any block, so they cost nothing per frame. */
final class WiringModel extends BakedModelWrapper<BakedModel> {
    /** Share of the thickness that is cut off at each edge, so that all eight sides are equal. */
    private static final double OCTAGON = 0.293;
    /** Pieces closer than this touch. */
    private static final double NEAR = 1.0e-3;
    private static final double TOUCH = 1.0e-7;
    /** Room that a wire on the next face takes up in a corner. */
    private static final double CORNER = 2.5;
    private static final double FAR = 64.0;
    private static final ModelProperty<List<WireShapes.Laid>> LAID = new ModelProperty<>();
    private final Map<WireShapes.Laid, List<BakedQuad>> baked = new ConcurrentHashMap<>();

    WiringModel(BakedModel original) {
        super(original);
    }

    /** Asked while the chunk is built, when the devices the wires lead to can be looked up. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        List<WireRun> runs = data.get(WiringBlockEntity.RUNS);
        return runs == null ? data : ModelData.of(LAID, runs.stream().map(run -> WireShapes.laid(level, pos, run)).toList());
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                    @Nullable RenderType renderType) {
        List<WireShapes.Laid> runs = data.get(LAID);
        if (side != null || runs == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        runs.forEach(run -> quads.addAll(baked.computeIfAbsent(run, WiringModel::bake)));
        return quads;
    }

    private static List<BakedQuad> bake(WireShapes.Laid laid) {
        List<WireShapes.Piece> pieces = joined(WireShapes.pieces(laid));
        List<BakedQuad> quads = new ArrayList<>();
        for (WireShapes.Piece piece : pieces) {
            WireColor color = piece.core() != null ? piece.core() : laid.run().color();
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.fromNamespaceAndPath(
                Voltcraft.MOD_ID, color != null ? "block/wire" : "block/" + laid.run().type().getId()));
            round(quads, laid.run(), piece, pieces, color, sprite);
        }
        return quads;
    }

    /** Pieces that go on in one line become one. */
    private static List<WireShapes.Piece> joined(List<WireShapes.Piece> pieces) {
        List<WireShapes.Piece> out = new ArrayList<>(pieces);
        for (int i = 0; i < out.size(); i++) {
            for (int j = i + 1; j < out.size(); j++) {
                AABB a = out.get(i).box();
                AABB b = out.get(j).box();
                if (out.get(i).core() == out.get(j).core() && isInLine(a, b)) {
                    out.set(i, new WireShapes.Piece(a.minmax(b), out.get(i).core()));
                    out.remove(j);
                    // The longer piece may now reach one that was looked at before.
                    i = -1;
                    break;
                }
            }
        }
        return out;
    }

    private static boolean isInLine(AABB a, AABB b) {
        int same = 0;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (Math.abs(a.min(axis) - b.min(axis)) < NEAR && Math.abs(a.max(axis) - b.max(axis)) < NEAR) {
                same++;
            } else if (a.min(axis) > b.max(axis) + NEAR || b.min(axis) > a.max(axis) + NEAR) {
                return false;
            }
        }
        return same >= 2;
    }

    /** The box with its long edges cut to an octagon, and those of an end that meets nothing as well. */
    private static void round(List<BakedQuad> quads, WireRun run, WireShapes.Piece piece, List<WireShapes.Piece> all, @Nullable WireColor color,
                              TextureAtlasSprite sprite) {
        AABB box = piece.box();
        double[] size = {box.getXsize(), box.getYsize(), box.getZsize()};
        int along = size[0] >= size[1] && size[0] >= size[2] ? 0 : size[1] >= size[2] ? 1 : 2;
        double thin = Math.min(size[(along + 1) % 3], size[(along + 2) % 3]);
        List<Direction> flat = new ArrayList<>();
        AABB grown = box;
        for (Direction side : Direction.values()) {
            if (side.getAxis().ordinal() != along) {
                continue;
            }
            if (goesOn(run, box, side)) {
                flat.add(side);
            } else if (all.stream().anyMatch(other -> other != piece && isMet(box, side, other.box()))) {
                // Up to the middle of the piece it meets, whose edges are cut too.
                flat.add(side);
                Vec3 on = Vec3.atLowerCornerOf(side.getNormal()).scale(0.5 * thin);
                grown = grown.expandTowards(on);
            }
        }
        List<Plane> planes = new ArrayList<>();
        Direction[] sides = Direction.values();
        for (Direction side : sides) {
            planes.add(new Plane(Vec3.atLowerCornerOf(side.getNormal()), reach(grown, side)));
        }
        for (int i = 0; i < sides.length; i++) {
            for (int j = i + 1; j < sides.length; j++) {
                if (sides[i].getAxis() != sides[j].getAxis() && !flat.contains(sides[i]) && !flat.contains(sides[j])) {
                    double cut = OCTAGON * Math.min(size[sides[i].getAxis().ordinal()], size[sides[j].getAxis().ordinal()]);
                    Vec3 normal = Vec3.atLowerCornerOf(sides[i].getNormal()).add(Vec3.atLowerCornerOf(sides[j].getNormal()));
                    double root = normal.length();
                    planes.add(new Plane(normal.scale(1.0 / root), (reach(grown, sides[i]) + reach(grown, sides[j]) - cut) / root));
                }
            }
        }
        for (Plane plane : planes) {
            List<Vec3> corners = face(plane, planes);
            for (int k = 1; k + 1 < corners.size(); k += 2) {
                Vec3[] four = {corners.getFirst(), corners.get(k), corners.get(k + 1), corners.get(Math.min(k + 2, corners.size() - 1))};
                quads.add(quad(four, plane.normal(), grown, along, color, sprite));
            }
        }
    }

    /** Whether the wire goes on in the next block space, or in the corner, behind this end. */
    private static boolean goesOn(WireRun run, AABB box, Direction side) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double past = positive ? box.max(side.getAxis()) - 16.0 : -box.min(side.getAxis());
        return run.ends().stream().anyMatch(end -> end.side() == side && past > -CORNER && (end.reach() != Reach.OUTER || past < NEAR));
    }

    /** Whether {@code other} goes on behind the {@code side} of the box. */
    private static boolean isMet(AABB box, Direction side, AABB other) {
        double plane = reach(box, side);
        return reach(other, side) > plane + NEAR && -reach(other, side.getOpposite()) < plane + NEAR && box.inflate(NEAR).intersects(other);
    }

    private static double reach(AABB box, Direction side) {
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(side.getAxis()) : -box.min(side.getAxis());
    }

    /** Everything on one side of a plane belongs to the body. */
    private record Plane(Vec3 normal, double at) {
        double over(Vec3 point) {
            return normal.dot(point) - at;
        }
    }

    /** What the other planes leave of this one, counter-clockwise from outside. */
    private static List<Vec3> face(Plane plane, List<Plane> planes) {
        Vec3 n = plane.normal();
        Vec3 u = (Math.abs(n.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).cross(n).normalize();
        Vec3 v = n.cross(u);
        Vec3 middle = n.scale(plane.at());
        List<Vec3> corners = List.of(middle.add(u.scale(-FAR)).add(v.scale(-FAR)), middle.add(u.scale(FAR)).add(v.scale(-FAR)),
            middle.add(u.scale(FAR)).add(v.scale(FAR)), middle.add(u.scale(-FAR)).add(v.scale(FAR)));
        for (Plane other : planes) {
            if (other == plane) {
                continue;
            }
            List<Vec3> left = new ArrayList<>();
            for (int i = 0; i < corners.size(); i++) {
                Vec3 a = corners.get(i);
                Vec3 b = corners.get((i + 1) % corners.size());
                double overA = other.over(a);
                double overB = other.over(b);
                if (overA <= TOUCH) {
                    left.add(a);
                }
                if (overA < -TOUCH && overB > TOUCH || overA > TOUCH && overB < -TOUCH) {
                    left.add(a.lerp(b, overA / (overA - overB)));
                }
            }
            corners = left;
        }
        return corners;
    }

    private static BakedQuad quad(Vec3[] corners, Vec3 normal, AABB box, int along, @Nullable WireColor color, TextureAtlasSprite sprite) {
        QuadBakingVertexConsumer buffer = new QuadBakingVertexConsumer();
        buffer.setSprite(sprite);
        buffer.setDirection(Direction.getNearest(normal.x, normal.y, normal.z));
        buffer.setTintIndex(color == null ? -1 : color.ordinal());
        // The game only knows the shades of six directions, so the slanted faces bring their own.
        buffer.setShade(false);
        double shade = Math.min(1.0, 0.6 * normal.x * normal.x + 0.25 * normal.y * normal.y * (3.0 + normal.y) + 0.8 * normal.z * normal.z);
        int grey = (int) Math.round(255.0 * shade);
        Direction.Axis length = Direction.Axis.values()[along];
        Direction.Axis a = Direction.Axis.values()[(along + 1) % 3];
        Direction.Axis b = Direction.Axis.values()[(along + 2) % 3];
        // A flat cable shows its cores side by side, so the wide way counts.
        Direction.Axis across = box.max(a) - box.min(a) > box.max(b) - box.min(b) ? a : b;
        for (Vec3 p : corners) {
            // The texture runs along the wire.
            // Never quite at the edge of the picture: there the colour of the next one in the atlas shows.
            double u = color != null ? 0.5 : Math.clamp(p.get(length) - box.min(length), 0.1, 15.9) / 16.0;
            double v = color != null ? 1.5 : 0.1 + 1.8 * (p.get(across) - box.min(across)) / (box.max(across) - box.min(across));
            buffer.addVertex((float) (p.x / 16.0), (float) (p.y / 16.0), (float) (p.z / 16.0)).setColor(grey, grey, grey, 255)
                .setUv(sprite.getU((float) u), sprite.getV((float) (v / 16.0)))
                .setNormal((float) normal.x, (float) normal.y, (float) normal.z);
        }
        return buffer.bakeQuad();
    }
}
