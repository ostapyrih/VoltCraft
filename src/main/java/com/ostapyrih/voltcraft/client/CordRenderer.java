package com.ostapyrih.voltcraft.client;

import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.api.device.PlugType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlock;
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
    private static final RenderType TYPE = RenderType.entitySolid(
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "textures/block/wire.png"));
    private static final int SEGMENTS = 14;
    private static final double ABOVE_FLOOR = 0.004;
    /** The connector on the device is smaller than the plug in the wall. */
    private static final double CONNECTOR = 0.045;
    private static final double CONNECTOR_LENGTH = 0.1;
    private static final int BLACK = 0xFF2A2A2E;
    private static final int RED = 0xFFC22F2A;

    /** Half the thickness of cord and plug, in blocks. */
    private record Look(double cord, double plug, int color) {
        static Look of(PlugType type) {
            return switch (type) {
                case EURO -> new Look(0.012, 0.05, BLACK);
                case SCHUKO -> new Look(0.018, 0.075, BLACK);
                case CEE_16 -> new Look(0.026, 0.1, RED);
                case CEE_32 -> new Look(0.036, 0.13, RED);
            };
        }
    }

    CordRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(T socket, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Vec3 out = Vec3.atLowerCornerOf(socket.outletSide().getNormal());
        for (int i = 0; i < socket.outletBank().size(); i++) {
            BlockPos device = socket.outletBank().plug(i);
            if (device == null || socket.getLevel() == null) {
                continue;
            }
            PlugType type = OutletBank.plugType(socket.getLevel(), device);
            Look look = Look.of(type != null ? type : socket.outletType(i));
            Vec3 outlet = socket.outletPosition(i);
            Vec3 start = outlet.add(out.scale(0.12));
            Entry entry = entry(socket, device);
            Vec3 end = entry.point().add(entry.out().scale(entry.connector() ? CONNECTOR_LENGTH : 0.0));
            BlockPos corner = ((BlockEntity) socket).getBlockPos();
            int near = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(start)));
            int far = LevelRenderer.getLightColor(socket.getLevel(), corner.offset(BlockPos.containing(end)));
            VertexConsumer buffer = buffers.getBuffer(TYPE);
            tube(pose.last(), buffer, outlet, start, look.plug(), look.color(), near, near);
            if (entry.connector()) {
                tube(pose.last(), buffer, entry.point(), end, Math.max(CONNECTOR, look.cord() * 1.6), look.color(), far, far);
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
                tube(pose.last(), buffer, from, to, look.cord(), BLACK, mix(near, far, t), mix(near, far, t));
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
        if (GridDevices.of(socket.getLevel().getBlockEntity(device)) instanceof DeviceAdapter adapter && adapter.inlet() != null) {
            DeviceAdapter.Inlet inlet = adapter.inlet();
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

    private static void tube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, double radius, int color, int lightA, int lightB) {
        Vec3 along = b.subtract(a).normalize();
        Vec3 side = Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(along).normalize();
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

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int color, Vec3 p, Vec3 n, float u, float v, int light) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(u * 0.9F, v * 0.12F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public AABB getRenderBoundingBox(T socket) {
        return new AABB(((BlockEntity) socket).getBlockPos()).inflate(11.0);
    }
}
