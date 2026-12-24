package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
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
final class CordRenderer implements BlockEntityRenderer<OutletBlockEntity> {
    private static final RenderType TYPE = RenderType.entitySolid(
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "textures/block/wire.png"));
    private static final int SEGMENTS = 14;
    private static final double CORD = 0.028;
    private static final double PLUG = 0.075;
    private static final int COLOR = 0xFF2A2A2E;

    CordRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(OutletBlockEntity socket, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        OutletBlock block = socket.outletBlock();
        for (int i = 0; i < block.outlets(); i++) {
            BlockPos device = socket.plug(i);
            if (device == null || socket.getLevel() == null) {
                continue;
            }
            BlockState state = socket.getBlockState();
            Direction facing = state.getValue(FixtureBlock.FACING);
            Vec3 out = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 outlet = new Vec3(0.5, 0.5, 0.5).add(out.scale(block.isLead() ? -0.31 : -0.375))
                .add(Vec3.atLowerCornerOf(FixtureBlock.right(facing).getNormal()).scale(block.offset(i)));
            Vec3 start = outlet.add(out.scale(0.12));
            Vec3 end = entry(socket, device);
            VertexConsumer buffer = buffers.getBuffer(TYPE);
            tube(pose.last(), buffer, outlet, start, PLUG, light, light);
            int far = LevelRenderer.getLightColor(socket.getLevel(), socket.getBlockPos().offset(BlockPos.containing(end)));
            double span = start.distanceTo(end);
            double sag = Math.min(0.55, 0.12 + 0.12 * span);
            Vec3 from = start;
            for (int s = 1; s <= SEGMENTS; s++) {
                double t = (double) s / SEGMENTS;
                Vec3 to = start.lerp(end, t).subtract(0.0, 4.0 * sag * t * (1.0 - t), 0.0);
                tube(pose.last(), buffer, from, to, CORD, mix(light, far, t), mix(light, far, t));
                from = to;
            }
        }
    }

    /** Where the cord enters the device, relative to the socket's corner. */
    private static Vec3 entry(OutletBlockEntity socket, BlockPos device) {
        Vec3 centre = Vec3.atLowerCornerOf(device.subtract(socket.getBlockPos())).add(0.5, 0.5, 0.5);
        BlockState state = socket.getLevel().getBlockState(device);
        if (state.getBlock() instanceof OutletBlock) {
            Direction facing = state.getValue(FixtureBlock.FACING);
            return centre.add(Vec3.atLowerCornerOf(facing.getNormal()).scale(-0.4))
                .add(Vec3.atLowerCornerOf(FixtureBlock.right(facing).getNormal()).scale(-0.43));
        }
        Vec3 way = new Vec3(0.5, 0.5, 0.5).subtract(centre);
        Direction side = Math.abs(way.x) < 0.1 && Math.abs(way.z) < 0.1 ? Direction.getNearest(0.0, way.y, 0.0)
            : Direction.getNearest(way.x, 0.0, way.z);
        return centre.add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.49)).add(0.0, side.getAxis().isVertical() ? 0.0 : -0.3, 0.0);
    }

    private static int mix(int a, int b, double t) {
        return LightTexture.pack((int) Math.round(LightTexture.block(a) * (1 - t) + LightTexture.block(b) * t),
            (int) Math.round(LightTexture.sky(a) * (1 - t) + LightTexture.sky(b) * t));
    }

    private static void tube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, double radius, int lightA, int lightB) {
        Vec3 along = b.subtract(a).normalize();
        Vec3 side = Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(along).normalize();
        Vec3[] normals = {side, up, side.reverse(), up.reverse()};
        for (int i = 0; i < 4; i++) {
            Vec3 n = normals[i];
            Vec3 next = normals[(i + 1) % 4];
            Vec3 c1 = n.subtract(next).scale(radius);
            Vec3 c2 = n.add(next).scale(radius);
            vertex(pose, buffer, a.add(c1), n, 0, 0, lightA);
            vertex(pose, buffer, a.add(c2), n, 0, 1, lightA);
            vertex(pose, buffer, b.add(c2), n, 1, 1, lightB);
            vertex(pose, buffer, b.add(c1), n, 1, 0, lightB);
        }
        for (int cap = 0; cap < 2; cap++) {
            Vec3 at = cap == 0 ? a : b;
            Vec3 n = cap == 0 ? along.reverse() : along;
            for (int k = 0; k < 4; k++) {
                int i = cap == 0 ? 3 - k : k;
                vertex(pose, buffer, at.add(normals[i].add(normals[(i + 1) % 4]).scale(radius)), n, i & 1, i >> 1, cap == 0 ? lightA : lightB);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 p, Vec3 n, float u, float v, int light) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(COLOR).setUv(u * 0.9F, v * 0.12F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public AABB getRenderBoundingBox(OutletBlockEntity socket) {
        return new AABB(socket.getBlockPos()).inflate(11.0);
    }
}
