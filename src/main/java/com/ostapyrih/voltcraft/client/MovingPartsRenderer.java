package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.conversion.InverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.Motion;
import com.ostapyrih.voltcraft.block.generation.HandCrankGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.simulation.electrical.CrankElement;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The turning parts of generators: the crank of the dynamo, the flywheel and the pull cord of an engine. */
final class MovingPartsRenderer {
    private static final int STEEL = 0xFF9AA0A6;
    private static final int GRIP = 0xFF26282C;
    private static final int CORD = 0xFFD8D2C0;
    /** Ticks a pull of the cord takes, there and back. */
    private static final double PULL_TICKS = 12.0;
    private static final double PULL_LENGTH = 6.0;
    private static final double RUN_UP_RATE = 2.5;

    private MovingPartsRenderer() {
    }

    /** From here on in pixels of the block model that looks north. */
    static void enter(PoseStack pose, BlockEntity device) {
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - device.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        pose.translate(-8.0F, 0.0F, -8.0F);
    }

    private static double time(BlockEntity device, float partialTick) {
        return device.getLevel() == null ? 0.0 : device.getLevel().getGameTime() + (double) partialTick;
    }

    /** {@code length} away from the middle of a wheel whose axle lies along x. */
    private static Vec3 rim(Vec3 middle, double angle, double length) {
        return middle.add(0.0, Math.sin(angle) * length, Math.cos(angle) * length);
    }

    /** An inverter with cords in its sockets and a fan in its front. */
    static final class Fan implements BlockEntityRenderer<InverterBlockEntity> {
        private static final int BLADES = 5;
        private static final double RADIUS = 1.75;
        private static final double RATE = 1.5;
        private final CordRenderer<InverterBlockEntity> cords;

        Fan(BlockEntityRendererProvider.Context context) {
            this.cords = new CordRenderer<>(context);
        }

        @Override
        public void render(InverterBlockEntity inverter, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            cords.render(inverter, partialTick, pose, buffers, light, overlay);
            double angle = inverter.motion().advance(time(inverter, partialTick), inverter.isRunning() ? 1.0 : 0.0, RATE);
            enter(pose, inverter);
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            Vec3 hub = new Vec3(5.1, 9.8, DeviceOutlines.INVERTER_FRONT - 0.2);
            for (int i = 0; i < BLADES; i++) {
                double at = angle + 2.0 * Math.PI * i / BLADES;
                CordRenderer.tube(pose.last(), buffer, hub, hub.add(RADIUS * Math.cos(at), RADIUS * Math.sin(at), 0.0), 0.3, STEEL, light, light);
            }
            pose.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(InverterBlockEntity inverter) {
            return cords.getRenderBoundingBox(inverter);
        }
    }

    static final class Crank<T extends BlockEntity & Motion.Moving> implements BlockEntityRenderer<T> {
        Crank(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(T dynamo, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            double angle = dynamo.motion().advance(time(dynamo, partialTick), 0.0, CrankElement.FRICTION_K_PER_S);
            enter(pose, dynamo);
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            Vec3 axle = HandCrankGeneratorBlock.AXLE.subtract(1.1, 0.0, 0.0);
            Vec3 end = rim(axle, angle, HandCrankGeneratorBlock.ARM);
            CordRenderer.tube(pose.last(), buffer, HandCrankGeneratorBlock.AXLE.add(1.2, 0.0, 0.0), axle.subtract(0.3, 0.0, 0.0), 0.5, STEEL, light, light);
            CordRenderer.tube(pose.last(), buffer, rim(axle, angle + Math.PI, 0.6), end, 0.35, STEEL, light, light);
            CordRenderer.tube(pose.last(), buffer, end.add(0.3, 0.0, 0.0), end.subtract(1.7, 0.0, 0.0), 0.5, GRIP, light, light);
            pose.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(T dynamo) {
            return new AABB(dynamo.getBlockPos()).inflate(0.1);
        }
    }

    /**
     * An engine with cords in its sockets.
     */
    static final class Engine<T extends BlockEntity & OutletHost & Motion.Moving> implements BlockEntityRenderer<T> {
        private static final int BLADES = 6;
        private final CordRenderer<T> cords;
        private final Vec3 wheel;
        private final double radius;
        private final Vec3 grip;
        /** 1 when the cord is pulled towards higher x, else -1. */
        private final int out;

        Engine(BlockEntityRendererProvider.Context context, Vec3 wheel, double radius, Vec3 grip, int out) {
            this.cords = new CordRenderer<>(context);
            this.wheel = wheel;
            this.radius = radius;
            this.grip = grip;
            this.out = out;
        }

        @Override
        public void render(T engine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            cords.render(engine, partialTick, pose, buffers, light, overlay);
            double time = time(engine, partialTick);
            boolean running = engine.getBlockState().getValue(PortableGeneratorBlock.RUNNING);
            double angle = engine.motion().advance(time, running ? 1.0 : 0.0, RUN_UP_RATE);
            enter(pose, engine);
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            for (int i = 0; i < BLADES; i++) {
                double at = angle + 2.0 * Math.PI * i / BLADES;
                CordRenderer.tube(pose.last(), buffer, rim(wheel, at, 0.3), rim(wheel, at, radius), 0.22, STEEL, light, light);
            }
            double pull = engine.motion().ticksSinceStroke(time);
            double drawn = pull >= 0.0 && pull < PULL_TICKS ? PULL_LENGTH * Math.sin(Math.PI * pull / PULL_TICKS) : 0.0;
            Vec3 hand = grip.add(out * drawn, 0.35 * drawn, 0.0);
            if (drawn > 0.0) {
                CordRenderer.tube(pose.last(), buffer, grip, hand, 0.12, CORD, light, light);
            }
            CordRenderer.tube(pose.last(), buffer, hand.add(0.0, 0.0, -1.1), hand.add(0.0, 0.0, 1.1), 0.35, GRIP, light, light);
            pose.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(T engine) {
            return cords.getRenderBoundingBox(engine);
        }
    }
}
