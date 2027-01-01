package com.ostapyrih.voltcraft.client;

import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plugs in the outlets and the cords that hang from them. */
final class CordRenderer<T extends BlockEntity & OutletHost> implements BlockEntityRenderer<T> {
    static final RenderType TYPE = RenderType.entitySolid(
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "textures/block/wire.png"));
    private static final int SEGMENTS = 28;
    private static final int CORD_SIDES = 8;
    /** A path is worked out again after so many ticks, in case the floor has changed. */
    private static final int KEEP_TICKS = 20;
    private static final int SIDES = 12;
    /** From the middle of a side to its corner. */
    private static final double ROUND = 1.0 / Math.cos(Math.PI / SIDES);
    private static final double ABOVE_FLOOR = 0.004;
    private static final int LABEL = 0xFF9A9CA2;
    private static final int BLACK = 0xFF2A2A2E;
    private static final int DARK = 0xFF1C1C20;
    private static final int RED = 0xFFC22F2A;
    private static final int DARK_RED = 0xFF98221F;
    private static final int WHITE = 0xFFE4E4DE;
    static final int METAL = 0xFFB9BCC0;
    private static final int YELLOW = 0xFFE0B62C;
    private static final int BLUE = 0xFF3B7FC4;
    private static final int GREEN = 0xFF58B043;
    private static final int ORANGE = 0xFFE07B24;
    private static final int PURPLE = 0xFF9650C8;
    /** How far the label of an adapter stands out. */
    private static final double LABEL_LIFT = 0.003;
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
        Ring at(double along) {
            return new Ring(along, wide, high, color);
        }

        static Ring round(double along, double radius, int color) {
            return new Ring(along, radius, radius, color);
        }
    }

    /** Half the thickness of the cord, the plug in the socket and the connector on the device, in blocks. */
    private record Look(double cord, Ring[] plug, Ring[] connector, boolean boxy) {
        private static final double SCHUKO = 1.4 / 16.0;
        private static final double CEE = 2.1 / 16.0;

        /** The cord has the colour of the sleeve it leaves its plug by. */
        int sheath() {
            return connector[connector.length - 1].color() == WHITE ? WHITE : BLACK;
        }

        /**
         * A plug has the size of a real one, 1 cm being about 0.047 blocks, and it is the same in every outlet.
         * Bodies narrow evenly towards the cord.
         */
        static Look of(PlugType type) {
            return switch (type) {
                // Flat, with sides that run together; a small flat connector.
                case EURO -> new Look(0.013,
                    sleeve(0.013, new Ring(0.0, 0.072, 0.03, BLACK), new Ring(0.005, 0.075, 0.033, BLACK), new Ring(0.055, 0.07, 0.033, BLACK), new Ring(0.1, 0.034, 0.028, BLACK)),
                    sleeve(0.013, new Ring(0.0, 0.034, 0.02, BLACK), new Ring(0.05, 0.034, 0.021, BLACK), new Ring(0.062, 0.026, 0.0201, BLACK)), true);
                // A short cylinder and an even cone; a boxy connector as on computers.
                case SCHUKO -> new Look(0.019,
                    sleeve(0.019, Ring.round(0.0, 0.084, BLACK), Ring.round(0.005, SCHUKO, BLACK), Ring.round(0.05, SCHUKO, BLACK), Ring.round(0.056, 0.082, BLACK),
                        Ring.round(0.135, 0.056, BLACK), Ring.round(0.143, 0.047, BLACK)),
                    sleeve(0.019, new Ring(0.0, 0.058, 0.042, BLACK), new Ring(0.075, 0.058, 0.042, BLACK), new Ring(0.092, 0.043, 0.035, BLACK)), false);
                case USB -> new Look(0.011,
                    sleeve(0.011, new Ring(0.0, 0.029, 0.012, METAL), new Ring(0.014, 0.029, 0.012, METAL), new Ring(0.014, 0.036, 0.019, BLACK), new Ring(0.075, 0.036, 0.019, BLACK),
                        new Ring(0.083, 0.029, 0.0165, BLACK)),
                    sleeve(0.011, new Ring(0.0, 0.032, 0.018, BLACK), new Ring(0.05, 0.032, 0.018, BLACK), new Ring(0.058, 0.025, 0.016, BLACK)), true);
                case USB_C -> new Look(0.012,
                    sleeve(0.012, new Ring(0.0, 0.022, 0.009, METAL), new Ring(0.012, 0.022, 0.009, METAL), new Ring(0.012, 0.031, 0.0175, WHITE), new Ring(0.07, 0.031, 0.0175, WHITE),
                        new Ring(0.077, 0.025, 0.0155, WHITE)),
                    sleeve(0.012, new Ring(0.0, 0.031, 0.0175, WHITE), new Ring(0.055, 0.031, 0.0175, WHITE), new Ring(0.062, 0.025, 0.0155, WHITE)), true);
                // The cable grows out of the adapter; its round plug is the same for every voltage.
                case DC -> barrel();
                // Flat yellow two-pole connectors on a thick black lead.
                case SOLAR -> new Look(0.017, twoPole(), twoPole(), true);
                case CEE_16 -> cee(0.026, 1.0);
                case CEE_32 -> cee(0.036, 1.25);
            };
        }

        /** A body and the smooth sleeve that keeps the cord from breaking where it leaves. */
        private static Ring[] sleeve(double cord, Ring... body) {
            Ring[] all = java.util.Arrays.copyOf(body, body.length + 3);
            Ring end = body[body.length - 1];
            int color = end.color() == WHITE ? WHITE : DARK;
            all[body.length] = Ring.round(end.along(), 1.6 * cord, color);
            all[body.length + 1] = Ring.round(end.along() + 3.0 * cord, 1.2 * cord, color);
            all[body.length + 2] = Ring.round(end.along() + 3.1 * cord, cord, color);
            return all;
        }

        private static Look barrel() {
            Ring[] end = sleeve(0.012, Ring.round(0.0, 0.018, METAL), Ring.round(0.012, 0.018, METAL), Ring.round(0.012, 0.026, BLACK), Ring.round(0.07, 0.025, BLACK), Ring.round(0.077, 0.021, BLACK));
            return new Look(0.012, sleeve(0.012, Ring.round(0.0, 0.022, BLACK), Ring.round(0.008, 0.022, BLACK)), end, false);
        }

        private static Ring[] twoPole() {
            return sleeve(0.017, new Ring(0.0, 0.036, 0.02, YELLOW), new Ring(0.06, 0.036, 0.02, YELLOW), new Ring(0.06, 0.036, 0.02, BLACK), new Ring(0.085, 0.032, 0.02, BLACK));
        }

        /** A dark collar, a red grip that narrows evenly, and a black gland where the cord leaves. */
        private static Look cee(double cord, double size) {
            double r = CEE * size;
            return new Look(cord,
                sleeve(cord, Ring.round(0.0, r, DARK_RED), Ring.round(0.045, r, DARK_RED), Ring.round(0.045, 0.93 * r, RED), Ring.round(0.17 * size, 0.7 * r, RED),
                    Ring.round(0.17 * size, 0.56 * r, BLACK), Ring.round(0.215 * size, 0.5 * r, BLACK)),
                sleeve(cord, Ring.round(0.0, 2.0 * cord, BLACK), Ring.round(0.05, 2.0 * cord, BLACK)), false);
        }

        /** All but the round ones: those of three phases and of DC. */
        boolean isConnectorBoxy() {
            return connector[0].wide() != connector[0].high();
        }

        static double length(Ring[] rings) {
            return rings[rings.length - 1].along();
        }
    }

    /** Case of an adapter in a wall socket: half its width and height, how far it sticks out, and a band that tells the voltage. */
    private record Body(double wide, double high, double depth, int color, int band) {
        /** Always the same, and narrow enough for neighbours on an extension lead. */
        static Body of(PowerAdapter.Kind kind) {
            return switch (kind) {
                case USB_C -> new Body(0.0885, 0.115, 0.155, WHITE, 0);
                case DC_9 -> brick(BLUE);
                case DC_12 -> brick(RED);
                case DC_16 -> brick(GREEN);
                case DC_18 -> brick(ORANGE);
                case DC_21 -> brick(PURPLE);
                case DC_24 -> brick(YELLOW);
                default -> new Body(0.0875, 0.1, 0.125, WHITE, 0);
            };
        }

        private static Body brick(int band) {
            return new Body(0.0875, 0.14, 0.125, BLACK, band);
        }

        /** One with a cable from below and a label in front, as those with a round plug are. */
        boolean isBrick() {
            return band != 0;
        }

        /** Where the cable begins, from the outlet. */
        Vec3 mouth(Vec3 out) {
            return isBrick() ? out.scale(0.55 * depth).add(up(out).scale(-high)) : out.scale(depth);
        }

        Vec3 way(Vec3 out) {
            return isBrick() ? up(out).reverse() : out;
        }

        Ring[] rings() {
            double seam = isBrick() ? 0.3 * depth : 0.35 * depth;
            int line = isBrick() ? DARK : SEAM;
            return new Ring[]{new Ring(0.0, 0.92 * wide, 0.94 * high, color), new Ring(0.012, wide, high, color),
                new Ring(seam, wide, high, line), new Ring(seam + 0.007, wide, high, color),
                new Ring(depth - 0.025, 0.97 * wide, 0.98 * high, color), new Ring(depth, 0.84 * wide, 0.9 * high, color)};
        }

        /** A grey label with a coloured stripe above it, for {@link #print}. */
        void label(PoseStack.Pose pose, VertexConsumer buffer, Vec3 outlet, Vec3 out, int light) {
            Vec3 front = outlet.add(out.scale(depth));
            Vec3 up = up(out);
            double[][] plates = {{0.1, 0.72, 0.34}, {0.62, 0.72, 0.07}};
            for (int i = 0; i < plates.length; i++) {
                double[] p = plates[i];
                int paint = i == 0 ? LABEL : band;
                turned(pose, buffer, front.add(up.scale(p[0] * high)), out, new Ring[]{new Ring(0.0, p[1] * wide, p[2] * high, paint),
                    new Ring(LABEL_LIFT, p[1] * wide, p[2] * high, paint)}, light, true);
            }
        }

        /** The voltage on the label. */
        void print(PoseStack pose, MultiBufferSource buffers, Vec3 outlet, Vec3 out, String text, int light) {
            Font font = Minecraft.getInstance().font;
            int width = font.width(text) - 1;
            float scale = (float) (1.3 * wide / (font.width("24V") - 1));
            Vec3 up = up(out);
            Vec3 right = up.cross(out);
            Vec3 at = outlet.add(out.scale(depth + LABEL_LIFT + 0.001)).add(up.scale(0.1 * high));
            pose.pushPose();
            pose.mulPose(new Matrix4f((float) right.x, (float) right.y, (float) right.z, 0, (float) up.x, (float) up.y, (float) up.z, 0,
                (float) out.x, (float) out.y, (float) out.z, 0, (float) at.x, (float) at.y, (float) at.z, 1));
            pose.scale(scale, -scale, scale);
            font.drawInBatch(text, -0.5F * width, -3.5F, DARK, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }

    /** What is up on the front of an outlet that looks {@code out}. */
    private static Vec3 up(Vec3 out) {
        return side(out).cross(out).normalize();
    }

    private static Vec3 side(Vec3 along) {
        return Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
    }

    /** Opening for the cable in the front of an adapter, in thin layers from the rim to the contacts. */
    private static void opening(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 out, PowerAdapter.Kind kind, int light) {
        Ring[] layers = switch (kind) {
            case USB_C -> new Ring[]{new Ring(0, 0.038, 0.017, METAL), new Ring(0, 0.031, 0.011, DARK), new Ring(0, 0.022, 0.003, METAL)};
            case DC_9, DC_12, DC_16, DC_18, DC_21, DC_24 -> new Ring[]{Ring.round(0, 0.034, METAL), Ring.round(0, 0.025, DARK), Ring.round(0, 0.008, METAL)};
            default -> new Ring[]{new Ring(0, 0.046, 0.024, METAL), new Ring(0, 0.038, 0.016, DARK), new Ring(0, 0.032, 0.006, BLUE)};
        };
        boolean round = kind.plug() == PlugType.DC;
        for (int i = 0; i < layers.length; i++) {
            Ring ring = layers[i];
            Ring[] slab = {new Ring(0.0, ring.wide(), ring.high(), ring.color()), new Ring(0.002 * (i + 1), ring.wide(), ring.high(), ring.color())};
            turned(pose, buffer, at, out, slab, light, !round);
        }
    }

    /** How deep a plug sits in the well of a wall socket. */
    private static final double WELL = 0.05;

    /** The part of a plug or adapter that fills the well of a wall socket; other outlets have none. */
    private static void inWell(PoseStack.Pose pose, VertexConsumer buffer, OutletHost socket, int i, Vec3 outlet, Vec3 out, int color, int light) {
        if (((BlockEntity) socket).getBlockState().getBlock() instanceof OutletBlock wall && !wall.isLead()) {
            double r = 0.93 * wall.wellRadius();
            turned(pose, buffer, outlet.subtract(out.scale(WELL)), out, new Ring[]{Ring.round(0.0, r, color), Ring.round(WELL - 0.004, r, color)}, light);
        }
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
                Body body = Body.of(adapter.kind());
                BlockPos front = ((BlockEntity) socket).getBlockPos().offset(BlockPos.containing(outlet.add(out.scale(body.depth()))));
                int glow = LevelRenderer.getLightColor(socket.getLevel(), front);
                VertexConsumer skin = buffers.getBuffer(TYPE);
                inWell(pose.last(), skin, socket, i, outlet, out, body.color(), glow);
                turned(pose.last(), skin, outlet, out, body.rings(), glow, true);
                if (body.isBrick()) {
                    body.label(pose.last(), skin, outlet, out, glow);
                }
                opening(pose.last(), skin, outlet.add(body.mouth(out)), body.way(out), adapter.kind(), glow);
                if (body.isBrick()) {
                    body.print(pose, buffers, outlet, out, Math.round(adapter.kind().volts()) + "V", glow);
                }
                outlet = outlet.add(body.mouth(out));
                out = body.way(out);
            }
            if (device == null || socket.getLevel() == null) {
                continue;
            }
            PlugType plugged = socket.outletBank().type(i);
            PlugType type = plugged != null ? plugged : OutletBank.openType(socket, i);
            Look look = Look.of(type);
            Vec3 start = outlet.add(out.scale(Look.length(look.plug())));
            Entry entry = entry(socket, device);
            Vec3 end = entry.point().add(entry.out().scale(entry.connector() ? Look.length(look.connector()) : 0.0));
            BlockPos corner = ((BlockEntity) socket).getBlockPos();
            int near = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(start)));
            int far = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(end)));
            VertexConsumer buffer = buffers.getBuffer(TYPE);
            // The flat plug leaves most of the well open, as a real one does.
            if (adapter == null && type != PlugType.EURO && !type.isDc()) {
                inWell(pose.last(), buffer, socket, i, outlet, out, look.plug()[0].color(), near);
            } else if (adapter == null) {
                turned(pose.last(), buffer, outlet.subtract(out.scale(WELL)), out, new Ring[]{look.plug()[0].at(0.0), look.plug()[0].at(WELL)}, near, look.boxy());
            }
            turned(pose.last(), buffer, outlet, out, look.plug(), near, look.boxy());
            if (entry.connector()) {
                turned(pose.last(), buffer, entry.point(), entry.out(), entry.side(), look.connector(), far, look.isConnectorBoxy());
            }
            Path path = paths.get(socket);
            long now = socket.getLevel().getGameTime();
            Vec3[] ends = {start, out, end, entry.out()};
            if (path == null || path.points().length <= i || path.points()[i] == null || now >= path.until() || now + KEEP_TICKS < path.until()
                || !java.util.Arrays.equals(ends, path.ends()[i])) {
                path = path == null || path.points().length <= i || now >= path.until() || now + KEEP_TICKS < path.until()
                    ? new Path(new Vec3[socket.outletBank().size()][], new Vec3[socket.outletBank().size()][], now + KEEP_TICKS) : path;
                path.ends()[i] = ends;
                path.points()[i] = lead(socket.getLevel(), Vec3.atLowerCornerOf(corner), start, out, end, entry.out(), look.cord());
                paths.put(socket, path);
            }
            cord(pose.last(), buffer, path.points()[i], look.cord(), look.sheath(), near, far);
        }
    }

    /** Where the cords of one socket hang, so that the floor is not felt for in every frame. */
    private record Path(Vec3[][] points, Vec3[][] ends, long until) {
    }

    private final java.util.Map<BlockEntity, Path> paths = new java.util.WeakHashMap<>();

    /** The line of a slack cord: it leaves both plugs straight, hangs down, and lies in a gentle bow where it meets the floor. */
    private static Vec3[] lead(Level level, Vec3 origin, Vec3 start, Vec3 out, Vec3 end, Vec3 outEnd, double radius) {
        double span = start.distanceTo(end);
        double sag = Math.min(1.2, 0.16 + 0.3 * span);
        double stiff = Math.min(0.3, 0.35 * span);
        // A plug that points at the floor has no room for a long straight piece.
        Vec3 bendA = start.add(out.scale(out.y < -0.5 ? Math.min(0.12, stiff) : stiff));
        Vec3 bendB = end.add(outEnd.scale(outEnd.y < -0.5 ? Math.min(0.12, stiff) : stiff));
        Vec3 flat = new Vec3(end.x - start.x, 0.0, end.z - start.z);
        Vec3 aside = flat.lengthSqr() < 0.04 ? Vec3.ZERO : flat.normalize().cross(new Vec3(0, 1, 0)).scale(Math.min(0.16, 0.07 * span));
        Vec3[] points = new Vec3[SEGMENTS + 1];
        for (int s = 0; s <= SEGMENTS; s++) {
            double t = (double) s / SEGMENTS;
            double u = 1 - t;
            Vec3 taut = start.scale(u * u * u).add(bendA.scale(3 * t * u * u)).add(bendB.scale(3 * t * t * u)).add(end.scale(t * t * t));
            Vec3 bowed = taut.add(aside.scale(Math.sin(2.0 * Math.PI * t) * Math.sin(Math.PI * t)));
            if (level.clip(new ClipContext(origin.add(taut), origin.add(bowed), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() == HitResult.Type.MISS) {
                taut = bowed;
            }
            points[s] = s == 0 || s == SEGMENTS ? taut : hang(level, origin, taut, 4.0 * sag * t * u, radius);
        }
        // Rounds the corners where it meets the floor and leaves the plugs; the floor holds from below.
        for (int pass = 0; pass < 3; pass++) {
            Vec3 before = points[0];
            for (int s = 1; s < SEGMENTS; s++) {
                Vec3 now = points[s];
                points[s] = now.scale(0.5).add(before.add(points[s + 1]).scale(0.25));
                before = now;
            }
        }
        return points;
    }

    /** One round skin along the whole line. */
    private static void cord(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, double radius, int color, int near, int far) {
        Vec3 side = null;
        Vec3[] last = null;
        for (int s = 0; s < points.length; s++) {
            Vec3 along = points[Math.min(s + 1, points.length - 1)].subtract(points[Math.max(s - 1, 0)]).normalize();
            // Carried on from ring to ring, so that the skin does not twist.
            side = side == null ? side(along) : side.subtract(along.scale(side.dot(along))).normalize();
            Vec3 up = side.cross(along);
            Vec3[] ring = new Vec3[CORD_SIDES];
            for (int k = 0; k < CORD_SIDES; k++) {
                double angle = 2.0 * Math.PI * k / CORD_SIDES;
                ring[k] = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            }
            if (last != null) {
                int lightA = mix(near, far, (s - 1.0) / (points.length - 1));
                int lightB = mix(near, far, (double) s / (points.length - 1));
                for (int k = 0; k < CORD_SIDES; k++) {
                    int next = (k + 1) % CORD_SIDES;
                    vertex(pose, buffer, color, points[s - 1].add(last[k].scale(radius)), last[k], lightA);
                    vertex(pose, buffer, color, points[s].add(ring[k].scale(radius)), ring[k], lightB);
                    vertex(pose, buffer, color, points[s].add(ring[next].scale(radius)), ring[next], lightB);
                    vertex(pose, buffer, color, points[s - 1].add(last[next].scale(radius)), last[next], lightA);
                }
            }
            last = ring;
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
    private record Entry(Vec3 point, Vec3 out, boolean connector, Vec3 side) {
        Entry(Vec3 point, Vec3 out, boolean connector) {
            this(point, out, connector, CordRenderer.side(out));
        }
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
            Vec3 out = Vec3.atLowerCornerOf(inlet.side().getNormal());
            // A flat connector on top lies along the front of the device.
            boolean turned = inlet.side().getAxis().isVertical() && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                && state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X;
            return new Entry(corner.add(inlet.point()), out, true, turned ? new Vec3(0, 0, 1) : side(out));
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
            vertex(pose, buffer, color, a.add(c1), n, lightA);
            vertex(pose, buffer, color, a.add(c2), n, lightA);
            vertex(pose, buffer, color, b.add(c2), n, lightB);
            vertex(pose, buffer, color, b.add(c1), n, lightB);
        }
        for (int cap = 0; cap < 2; cap++) {
            Vec3 at = cap == 0 ? a : b;
            Vec3 n = cap == 0 ? along.reverse() : along;
            for (int k = 0; k < 4; k++) {
                int i = cap == 0 ? 3 - k : k;
                vertex(pose, buffer, color, at.add(normals[i].add(normals[(i + 1) % 4]).scale(radius)), n, cap == 0 ? lightA : lightB);
            }
        }
    }

    /** A body of many sides through all rings, closed at both ends. */
    static void turned(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 along, Ring[] rings, int light) {
        turned(pose, buffer, base, along, rings, light, false);
    }

    /** @param boxy a rectangle with round corners instead of an ellipse; a ring as high as wide stays round */
    static void turned(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 along, Ring[] rings, int light, boolean boxy) {
        turned(pose, buffer, base, along, side(along), rings, light, boxy);
    }

    private static void turned(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 along, Vec3 side, Ring[] rings, int light, boolean boxy) {
        Vec3 up = side.cross(along).normalize();
        for (int ring = 0; ring + 1 < rings.length; ring++) {
            Ring a = rings[ring];
            Ring b = rings[ring + 1];
            for (int i = 0; i < SIDES; i++) {
                Vec3 a1 = corner(base, along, side, up, a, i, boxy);
                Vec3 a2 = corner(base, along, side, up, a, i + 1, boxy);
                Vec3 b1 = corner(base, along, side, up, b, i, boxy);
                Vec3 b2 = corner(base, along, side, up, b, i + 1, boxy);
                double longer = b.along() - a.along();
                double wider = 0.5 * (b.wide() - a.wide() + b.high() - a.high());
                Vec3 n1 = normal(along, side, up, a, i, boxy).scale(longer).subtract(along.scale(wider)).normalize();
                Vec3 n2 = normal(along, side, up, a, i + 1, boxy).scale(longer).subtract(along.scale(wider)).normalize();
                vertex(pose, buffer, a.color(), a1, n1, light);
                vertex(pose, buffer, a.color(), b1, n1, light);
                vertex(pose, buffer, a.color(), b2, n2, light);
                vertex(pose, buffer, a.color(), a2, n2, light);
            }
        }
        for (int cap = 0; cap < 2; cap++) {
            Ring ring = rings[cap == 0 ? 0 : rings.length - 1];
            for (int i = 1; i + 2 < SIDES; i += 2) {
                int[] fan = cap == 0 ? new int[]{0, i, i + 1, i + 2} : new int[]{i + 2, i + 1, i, 0};
                for (int k = 0; k < 4; k++) {
                    vertex(pose, buffer, ring.color(), corner(base, along, side, up, ring, fan[k], boxy), cap == 0 ? along.reverse() : along, light);
                }
            }
        }
    }

    /** Straight away from the axis at a corner, before the slope along the body. */
    private static Vec3 normal(Vec3 along, Vec3 side, Vec3 up, Ring ring, int i, boolean boxy) {
        double angle = boxy ? 0.5 * Math.PI * (Math.floorMod(i, SIDES) / 3 + 0.5 * (Math.floorMod(i, SIDES) % 3)) : 2.0 * Math.PI * (i + 0.5) / SIDES;
        double flat = boxy ? 1.0 : ring.wide() / Math.max(1.0e-6, ring.high());
        return side.scale(Math.cos(angle)).add(up.scale(flat * Math.sin(angle))).normalize();
    }

    private static Vec3 corner(Vec3 base, Vec3 along, Vec3 side, Vec3 up, Ring ring, int i, boolean boxy) {
        double across;
        double high;
        if (boxy) {
            // Three points on each corner.
            int point = Math.floorMod(i, SIDES);
            double turn = 0.5 * Math.PI * (point / 3 + 0.5 * (point % 3));
            double round = ring.wide() == ring.high() ? ring.wide() : 0.4 * Math.min(ring.wide(), ring.high());
            across = (point / 3 % 3 == 0 ? 1 : -1) * (ring.wide() - round) + round * Math.cos(turn);
            high = (point / 3 < 2 ? 1 : -1) * (ring.high() - round) + round * Math.sin(turn);
        } else {
            double angle = 2.0 * Math.PI * (i + 0.5) / SIDES;
            across = ring.wide() * ROUND * Math.cos(angle);
            high = ring.high() * ROUND * Math.sin(angle);
        }
        return base.add(along.scale(ring.along())).add(side.scale(across)).add(up.scale(high));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int color, Vec3 p, Vec3 n, int light) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(0.47F, 0.094F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public AABB getRenderBoundingBox(T socket) {
        return new AABB(((BlockEntity) socket).getBlockPos()).inflate(11.0);
    }
}
