package com.ostapyrih.voltcraft.client;

import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlock;
import com.ostapyrih.voltcraft.block.wiring.DcTerminalBlock;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plugs in the outlets and the cords that hang from them. */
final class CordRenderer<T extends BlockEntity & OutletHost> implements BlockEntityRenderer<T> {
    static final RenderType TYPE = RenderType.entitySolid(
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "textures/block/wire.png"));
    private static final int SEGMENTS = 14;
    private static final int SIDES = 12;
    /** From the middle of a side to its corner. */
    private static final double ROUND = 1.0 / Math.cos(Math.PI / SIDES);
    private static final double ABOVE_FLOOR = 0.004;
    private static final int BLACK = 0xFF2A2A2E;
    private static final int DARK = 0xFF1C1C20;
    private static final int RED = 0xFFC22F2A;
    private static final int DARK_RED = 0xFF98221F;
    private static final int WHITE = 0xFFE4E4DE;
    static final int METAL = 0xFFB9BCC0;
    private static final int YELLOW = 0xFFE0B62C;
    private static final int BLUE = 0xFF3B7FC4;
    /** The gap between the halves of a white case. */
    private static final int SEAM = 0xFFB4B4AE;

    /**
     * A ring around the axis of a plug; the skin runs from ring to ring.
     *
     * @param along distance from the socket or device
     * @param wide half the width
     * @param high half the height
     * @param color of the skin up to the next ring
     */
    record Ring(double along, double wide, double high, int color) {
        static Ring round(double along, double radius, int color) {
            return new Ring(along, radius, radius, color);
        }
    }

    /** Half the thickness of the cord, the plug in the socket and the connector on the device, in blocks. */
    private record Look(double cord, Ring[] plug, Ring[] connector) {
        /** The cord has the colour of the sleeve it leaves its plug by. */
        int sheath() {
            return connector[connector.length - 1].color() == WHITE ? WHITE : BLACK;
        }

        /** @param r half the size of the outlet: the plug fills it, whatever the scale of the picture */
        static Look of(PlugType type, double r) {
            double l = Math.clamp(Math.sqrt(r / 0.12), 0.9, 1.4);
            return switch (type) {
                // Flat body that narrows towards the cord; a small flat connector.
                case EURO -> new Look(0.012,
                    new Ring[]{new Ring(0.0, r, 0.4 * r, BLACK), new Ring(0.08 * l, 0.92 * r, 0.4 * r, BLACK),
                        new Ring(0.14 * l, 0.35 * r, 0.3 * r, DARK), Ring.round(0.19 * l, 0.017, DARK)},
                    new Ring[]{new Ring(0.0, 0.034, 0.02, BLACK), new Ring(0.07, 0.03, 0.02, DARK), Ring.round(0.11, 0.015, DARK)});
                // Round face, a neck and a bend protector; a boxy connector as on computers.
                case SCHUKO -> new Look(0.018,
                    new Ring[]{Ring.round(0.0, r, BLACK), Ring.round(0.05 * l, r, BLACK), Ring.round(0.07 * l, 0.75 * r, BLACK),
                        Ring.round(0.13 * l, 0.5 * r, DARK), Ring.round(0.2 * l, 0.024, DARK)},
                    new Ring[]{new Ring(0.0, 0.058, 0.042, BLACK), new Ring(0.09, 0.056, 0.04, BLACK),
                        new Ring(0.12, 0.03, 0.028, DARK), Ring.round(0.17, 0.022, DARK)});
                case USB -> new Look(0.01,
                    new Ring[]{new Ring(0.0, 0.03, 0.013, METAL), new Ring(0.02, 0.036, 0.018, BLACK), new Ring(0.09, 0.034, 0.018, DARK),
                        Ring.round(0.12, 0.013, DARK)},
                    new Ring[]{new Ring(0.0, 0.034, 0.018, BLACK), new Ring(0.06, 0.032, 0.018, DARK), Ring.round(0.09, 0.013, DARK)});
                case USB_C -> new Look(0.014,
                    new Ring[]{new Ring(0.0, 0.024, 0.01, METAL), new Ring(0.02, 0.032, 0.018, WHITE), new Ring(0.09, 0.03, 0.018, WHITE),
                        Ring.round(0.12, 0.016, WHITE)},
                    new Ring[]{new Ring(0.0, 0.032, 0.018, WHITE), new Ring(0.07, 0.03, 0.018, WHITE), Ring.round(0.1, 0.016, WHITE)});
                // Only the ring tells one voltage from the other.
                case DC_12 -> barrel(METAL);
                case DC_24 -> barrel(YELLOW);
                // Flat yellow two-pole connectors on a thick black lead.
                case SOLAR -> new Look(0.017, twoPole(), twoPole());
                case CEE_16 -> cee(0.026, r, l);
                case CEE_32 -> cee(0.036, r, l);
            };
        }

        private static Look barrel(int ring) {
            Ring[] plug = {Ring.round(0.0, 0.02, METAL), Ring.round(0.015, 0.03, ring), Ring.round(0.03, 0.03, BLACK), Ring.round(0.09, 0.026, DARK),
                Ring.round(0.13, 0.014, DARK)};
            return new Look(0.011, plug, plug);
        }

        private static Ring[] twoPole() {
            return new Ring[]{new Ring(0.0, 0.036, 0.02, YELLOW), new Ring(0.06, 0.036, 0.02, BLACK), new Ring(0.085, 0.03, 0.018, DARK),
                Ring.round(0.12, 0.018, DARK)};
        }

        /** A collar over the socket, a red grip and a black gland where the cord leaves. */
        private static Look cee(double cord, double r, double l) {
            return new Look(cord,
                new Ring[]{Ring.round(0.0, r, DARK_RED), Ring.round(0.04 * l, r, DARK_RED), Ring.round(0.04 * l, 0.8 * r, RED),
                    Ring.round(0.17 * l, 0.68 * r, RED), Ring.round(0.19 * l, 0.45 * r, BLACK), Ring.round(0.26 * l, 1.35 * cord, BLACK)},
                new Ring[]{Ring.round(0.0, 2.0 * cord, BLACK), Ring.round(0.05, 2.0 * cord, DARK), Ring.round(0.09, 1.3 * cord, DARK)});
        }

        static double length(Ring[] rings) {
            return rings[rings.length - 1].along();
        }
    }

    /** Case of an adapter in a wall socket: half its width and height, how far it sticks out, and a band that tells the voltage. */
    private record Body(double wide, double high, double depth, int color, int band) {
        /** Share of the outlet it may be wide, so that neighbours on an extension lead do not touch. */
        private static final double FILL = 0.95;

        static Body of(PowerAdapter.Kind kind, double outlet) {
            Body body = switch (kind) {
                case USB_C -> new Body(0.135, 0.165, 0.2, WHITE, SEAM);
                case DC_12 -> new Body(0.125, 0.16, 0.19, BLACK, RED);
                case DC_24 -> new Body(0.125, 0.16, 0.19, BLACK, YELLOW);
                default -> new Body(0.12, 0.15, 0.16, WHITE, SEAM);
            };
            double k = Math.min(1.0, FILL * outlet / body.wide);
            return new Body(k * body.wide, k * body.high, Math.max(0.75, k) * body.depth, body.color, body.band);
        }

        Ring[] rings() {
            double seam = 0.35 * depth;
            return new Ring[]{new Ring(0.0, 0.92 * wide, 0.94 * high, color), new Ring(0.012, wide, high, color),
                new Ring(seam, wide, high, band), new Ring(seam + (band == SEAM ? 0.007 : 0.022), wide, high, color),
                new Ring(depth - 0.02, wide, high, color), new Ring(depth, 0.88 * wide, 0.9 * high, color)};
        }
    }

    /** Opening for the cable in the front of an adapter, in thin layers from the rim to the contacts. */
    private static void opening(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 out, PowerAdapter.Kind kind, int light) {
        Ring[] layers = switch (kind) {
            case USB_C -> new Ring[]{new Ring(0, 0.038, 0.017, METAL), new Ring(0, 0.031, 0.011, DARK), new Ring(0, 0.022, 0.003, METAL)};
            case DC_12, DC_24 -> new Ring[]{Ring.round(0, 0.034, METAL), Ring.round(0, 0.025, DARK), Ring.round(0, 0.008, METAL)};
            default -> new Ring[]{new Ring(0, 0.046, 0.024, METAL), new Ring(0, 0.038, 0.016, DARK), new Ring(0, 0.032, 0.006, BLUE)};
        };
        boolean round = kind == PowerAdapter.Kind.DC_12 || kind == PowerAdapter.Kind.DC_24;
        for (int i = 0; i < layers.length; i++) {
            Ring ring = layers[i];
            Ring[] slab = {new Ring(0.0, ring.wide(), ring.high(), ring.color()), new Ring(0.002 * (i + 1), ring.wide(), ring.high(), ring.color())};
            turned(pose, buffer, at, out, slab, light, !round);
        }
    }

    /** How deep a plug sits in the well of a wall socket. */
    private static final double WELL = 0.05;

    private static void puck(PoseStack.Pose pose, VertexConsumer buffer, Vec3 outlet, Vec3 out, Ring face, int light) {
        turned(pose, buffer, outlet.subtract(out.scale(WELL)), out,
            new Ring[]{new Ring(0.0, face.wide(), face.high(), face.color()), new Ring(WELL + 0.002, face.wide(), face.high(), face.color())}, light);
    }

    CordRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(T socket, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (int i = 0; i < socket.outletBank().size(); i++) {
            Vec3 out = Vec3.atLowerCornerOf(socket.outletSide(i).getNormal());
            BlockPos device = socket.outletBank().plug(i);
            PowerAdapter adapter = socket.outletBank().adapter(i);
            Vec3 outlet = socket.outletPosition(i);
            if (adapter != null && socket.getLevel() != null) {
                Body body = Body.of(adapter.kind(), socket.outletRadius(i));
                BlockPos front = ((BlockEntity) socket).getBlockPos().offset(BlockPos.containing(outlet.add(out.scale(body.depth()))));
                int glow = LevelRenderer.getLightColor(socket.getLevel(), front);
                VertexConsumer skin = buffers.getBuffer(TYPE);
                puck(pose.last(), skin, outlet, out, Ring.round(0.0, 0.94 * socket.outletRadius(i), body.color()), glow);
                turned(pose.last(), skin, outlet, out, body.rings(), glow, true);
                opening(pose.last(), skin, outlet.add(out.scale(body.depth())), out, adapter.kind(), glow);
                outlet = outlet.add(out.scale(body.depth()));
            }
            if (device == null || socket.getLevel() == null) {
                continue;
            }
            PlugType type = socket.outletBank().type(i);
            Look look = Look.of(type != null ? type : OutletBank.openType(socket, i), socket.outletRadius(i));
            Vec3 start = outlet.add(out.scale(Look.length(look.plug())));
            Entry entry = entry(socket, device);
            Vec3 end = entry.point().add(entry.out().scale(entry.connector() ? Look.length(look.connector()) : 0.0));
            BlockPos corner = ((BlockEntity) socket).getBlockPos();
            int near = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(start)));
            int far = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(end)));
            VertexConsumer buffer = buffers.getBuffer(TYPE);
            if (adapter == null) {
                puck(pose.last(), buffer, outlet, out, look.plug()[0], near);
            }
            turned(pose.last(), buffer, outlet, out, look.plug(), near);
            if (entry.connector()) {
                turned(pose.last(), buffer, entry.point(), entry.out(), look.connector(), far);
            }
            double span = start.distanceTo(end);
            double sag = Math.min(0.55, 0.12 + 0.12 * span);
            // The cord leaves both plugs straight before it bends.
            double stiff = Math.min(0.3, 0.3 * span);
            Vec3 bendA = start.add(out.scale(stiff));
            Vec3 bendB = end.add(entry.out().scale(stiff));
            Vec3 origin = Vec3.atLowerCornerOf(corner);
            Vec3 from = start;
            for (int s = 1; s <= SEGMENTS; s++) {
                double t = (double) s / SEGMENTS;
                Vec3 taut = start.scale((1 - t) * (1 - t) * (1 - t)).add(bendA.scale(3 * t * (1 - t) * (1 - t)))
                    .add(bendB.scale(3 * t * t * (1 - t))).add(end.scale(t * t * t));
                Vec3 to = s == SEGMENTS ? end : hang(socket.getLevel(), origin, taut, 4.0 * sag * t * (1.0 - t), look.cord());
                // A little longer, so that no gap opens on the outside of a bend.
                Vec3 more = to.subtract(from).normalize().scale(0.4 * look.cord());
                tube(pose.last(), buffer, from.subtract(more), to.add(more), look.cord(), look.sheath(), mix(near, far, t), mix(near, far, t));
                from = to;
            }
        }
    }

    /** Lets a point of the cord sink by {@code sag}, but no deeper than the floor below it. */
    static Vec3 hang(Level level, Vec3 origin, Vec3 taut, double sag, double cord) {
        Vec3 top = origin.add(taut);
        BlockHitResult floor = level.clip(new ClipContext(top, top.subtract(0.0, sag + cord, 0.0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (floor.getType() == HitResult.Type.MISS) {
            return taut.subtract(0.0, sag, 0.0);
        }
        // Inside a case nobody sees the cord, so it only has to stay above the block's own floor.
        double ground = floor.isInside() ? Math.floor(top.y) : floor.getLocation().y;
        return new Vec3(taut.x, Math.min(taut.y, Math.max(taut.y - sag, ground - origin.y + cord + ABOVE_FLOOR)), taut.z);
    }

    /** Where a cord enters a device, relative to the socket's corner, and the way out of it. */
    private record Entry(Vec3 point, Vec3 out, boolean connector) {
    }

    private static Entry entry(BlockEntity socket, BlockPos device) {
        Vec3 corner = Vec3.atLowerCornerOf(device.subtract(socket.getBlockPos()));
        Vec3 centre = corner.add(0.5, 0.5, 0.5);
        BlockState state = socket.getLevel().getBlockState(device);
        if (state.getBlock() instanceof OutletBlock) {
            Direction facing = state.getValue(FixtureBlock.FACING);
            Vec3 left = Vec3.atLowerCornerOf(FixtureBlock.right(facing).getNormal()).reverse();
            return new Entry(centre.add(Vec3.atLowerCornerOf(facing.getNormal()).scale(-0.4)).add(left.scale(0.43)), left, false);
        }
        if (state.getBlock() instanceof DcTerminalBlock) {
            Vec3 front = Vec3.atLowerCornerOf(state.getValue(FixtureBlock.FACING).getNormal());
            return new Entry(centre.add(front.scale(DcTerminalBlock.DEPTH / 16.0 - 0.5)), front, true);
        }
        KernelAttachedBlock plugged = GridDevices.of(socket.getLevel().getBlockEntity(device));
        KernelAttachedBlock.Inlet inlet = plugged != null ? plugged.inlet() : null;
        if (inlet != null) {
            return new Entry(corner.add(inlet.point()), Vec3.atLowerCornerOf(inlet.side().getNormal()), true);
        }
        Vec3 way = new Vec3(0.5, 0.5, 0.5).subtract(centre);
        Direction side = Math.abs(way.x) < 0.1 && Math.abs(way.z) < 0.1 ? Direction.getNearest(0.0, way.y, 0.0)
            : Direction.getNearest(way.x, 0.0, way.z);
        Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
        return new Entry(centre.add(out.scale(0.49)).add(0.0, side.getAxis().isVertical() ? 0.0 : -0.3, 0.0), out, true);
    }

    private static int mix(int a, int b, double t) {
        return LightTexture.pack((int) Math.round(LightTexture.block(a) * (1 - t) + LightTexture.block(b) * t),
            (int) Math.round(LightTexture.sky(a) * (1 - t) + LightTexture.sky(b) * t));
    }

    static void tube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, double radius, int color, int lightA, int lightB) {
        Vec3 along = b.subtract(a).normalize();
        Vec3 side = Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = along.cross(side).normalize();
        Vec3[] normals = {side, up, side.reverse(), up.reverse()};
        for (int i = 0; i < 4; i++) {
            Vec3 n = normals[i];
            Vec3 next = normals[(i + 1) % 4];
            Vec3 c1 = n.subtract(next).scale(radius);
            Vec3 c2 = n.add(next).scale(radius);
            vertex(pose, buffer, color, a.add(c1), n, 0, 0, lightA);
            vertex(pose, buffer, color, a.add(c2), n, 0, 1, lightA);
            vertex(pose, buffer, color, b.add(c2), n, 1, 1, lightB);
            vertex(pose, buffer, color, b.add(c1), n, 1, 0, lightB);
        }
        for (int cap = 0; cap < 2; cap++) {
            Vec3 at = cap == 0 ? a : b;
            Vec3 n = cap == 0 ? along.reverse() : along;
            for (int k = 0; k < 4; k++) {
                int i = cap == 0 ? 3 - k : k;
                vertex(pose, buffer, color, at.add(normals[i].add(normals[(i + 1) % 4]).scale(radius)), n, i & 1, i >> 1, cap == 0 ? lightA : lightB);
            }
        }
    }

    /** A body of many sides through all rings, closed at both ends. */
    static void turned(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 along, Ring[] rings, int light) {
        turned(pose, buffer, base, along, rings, light, false);
    }

    /** @param boxy a rectangle with round corners instead of an ellipse */
    static void turned(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 along, Ring[] rings, int light, boolean boxy) {
        Vec3 side = Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(along).normalize();
        for (int ring = 0; ring + 1 < rings.length; ring++) {
            Ring a = rings[ring];
            Ring b = rings[ring + 1];
            for (int i = 0; i < SIDES; i++) {
                Vec3 a1 = corner(base, along, side, up, a, i, boxy);
                Vec3 a2 = corner(base, along, side, up, a, i + 1, boxy);
                Vec3 b1 = corner(base, along, side, up, b, i, boxy);
                Vec3 b2 = corner(base, along, side, up, b, i + 1, boxy);
                Vec3 n = b1.subtract(a1).add(b2.subtract(a2)).cross(a2.subtract(a1).add(b2.subtract(b1))).normalize();
                vertex(pose, buffer, a.color(), a1, n, 0.5F, 0.5F, light);
                vertex(pose, buffer, a.color(), b1, n, 0.5F, 0.5F, light);
                vertex(pose, buffer, a.color(), b2, n, 0.5F, 0.5F, light);
                vertex(pose, buffer, a.color(), a2, n, 0.5F, 0.5F, light);
            }
        }
        for (int cap = 0; cap < 2; cap++) {
            Ring ring = rings[cap == 0 ? 0 : rings.length - 1];
            for (int i = 1; i + 2 < SIDES; i += 2) {
                int[] fan = cap == 0 ? new int[]{0, i, i + 1, i + 2} : new int[]{i + 2, i + 1, i, 0};
                for (int k = 0; k < 4; k++) {
                    vertex(pose, buffer, ring.color(), corner(base, along, side, up, ring, fan[k], boxy), cap == 0 ? along.reverse() : along, 0.5F, 0.5F, light);
                }
            }
        }
    }

    private static Vec3 corner(Vec3 base, Vec3 along, Vec3 side, Vec3 up, Ring ring, int i, boolean boxy) {
        double across;
        double high;
        if (boxy) {
            // Three points on each corner.
            int point = Math.floorMod(i, SIDES);
            double turn = 0.5 * Math.PI * (point / 3 + 0.5 * (point % 3));
            double round = 0.35 * Math.min(ring.wide(), ring.high());
            across = (point / 3 % 3 == 0 ? 1 : -1) * (ring.wide() - round) + round * Math.cos(turn);
            high = (point / 3 < 2 ? 1 : -1) * (ring.high() - round) + round * Math.sin(turn);
        } else {
            double angle = 2.0 * Math.PI * (i + 0.5) / SIDES;
            across = ring.wide() * ROUND * Math.cos(angle);
            high = ring.high() * ROUND * Math.sin(angle);
        }
        return base.add(along.scale(ring.along())).add(side.scale(across)).add(up.scale(high));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int color, Vec3 p, Vec3 n, float u, float v, int light) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(0.45F + 0.05F * u, 0.05F + 0.02F * v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public AABB getRenderBoundingBox(T socket) {
        return new AABB(((BlockEntity) socket).getBlockPos()).inflate(11.0);
    }
}
