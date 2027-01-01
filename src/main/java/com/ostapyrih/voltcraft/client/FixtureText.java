package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.MeterSocketBlock;
import com.ostapyrih.voltcraft.block.wiring.MeterSocketBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.TimerSwitchBlockEntity;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Numbers in the windows of devices on the wall. */
final class FixtureText {
    private static final int TEXT = 0xFFBFEFFF;

    private FixtureText() {
    }

    /** Centred on a point in pixels of a model that looks north, no wider than {@code width}. */
    static void draw(Font font, PoseStack pose, MultiBufferSource buffers, String text, double x, double y, double z, float size, float width, int color) {
        float scale = Math.min(size, width / Math.max(1, font.width(text)));
        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        pose.translate(x, y, z - 0.03);
        pose.scale(-scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2.0F, -font.lineHeight / 2.0F + 0.5F, color, false, pose.last().pose(), buffers,
            Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** Turns the pose as the model of a fixture is turned. */
    private static void enter(PoseStack pose, BlockState state) {
        Direction facing = state.getValue(FixtureBlock.FACING);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        if (facing.getAxis().isVertical()) {
            pose.mulPose(Axis.XP.rotationDegrees(facing == Direction.UP ? 90.0F : -90.0F));
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        }
        pose.translate(-0.5F, -0.5F, -0.5F);
    }

    static final class Timer implements BlockEntityRenderer<TimerSwitchBlockEntity> {
        private final Font font;

        Timer(BlockEntityRendererProvider.Context context) {
            font = context.getFont();
        }

        @Override
        public void render(TimerSwitchBlockEntity timer, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            enter(pose, timer.getBlockState());
            draw(font, pose, buffers, timer.display(), 8.0, 9.7, 14.3, 0.22F, 5.6F, TEXT);
            pose.popPose();
        }
    }

    static final class Meter implements BlockEntityRenderer<MeterSocketBlockEntity> {
        private final CordRenderer<MeterSocketBlockEntity> cords;
        private final Font font;

        Meter(BlockEntityRendererProvider.Context context) {
            cords = new CordRenderer<>(context);
            font = context.getFont();
        }

        @Override
        public void render(MeterSocketBlockEntity socket, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            cords.render(socket, partialTick, pose, buffers, light, overlay);
            enter(pose, socket.getBlockState());
            double middle = 8.0 + MeterSocketBlock.WINDOW;
            draw(font, pose, buffers, Math.round(socket.watts()) + " W", 8.0, middle + 0.65, 14.3, 0.14F, 6.6F, TEXT);
            draw(font, pose, buffers, String.format(Locale.ROOT, "%.3f kWh", socket.wattHours() / 1000.0), 8.0, middle - 0.65, 14.3, 0.14F, 6.6F, TEXT);
            pose.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(MeterSocketBlockEntity socket) {
            return cords.getRenderBoundingBox(socket);
        }
    }
}
