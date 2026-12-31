package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cords of a power bank or station, and what it shows: four lamps, or a display with percent and watts. */
final class PortablePowerRenderer implements BlockEntityRenderer<PortablePowerBlockEntity> {
    private static final int LAMPS = 4;
    private static final int LAMP_ON = 0xFF6FD8FF;
    private static final int LAMP_OFF = 0xFF2B2F36;
    private static final int TEXT = 0xFFBFEFFF;
    private static final int LOW = 0xFFFF7A5C;
    private static final int LOW_PERCENT = 20;

    private final CordRenderer<PortablePowerBlockEntity> cords;
    private final Font font;

    PortablePowerRenderer(BlockEntityRendererProvider.Context context) {
        cords = new CordRenderer<>(context);
        font = context.getFont();
    }

    @Override
    public void render(PortablePowerBlockEntity power, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        cords.render(power, partialTick, pose, buffers, light, overlay);
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - power.getBlockState().getValue(PortablePowerBlock.FACING).toYRot()));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        pose.translate(-8.0F, 0.0F, -8.0F);
        PortablePower model = power.model();
        if (model.isStation()) {
            boolean low = power.shownCharge() < LOW_PERCENT;
            double top = model.to()[1] - 1.6;
            double left = model.to()[0] - 1.0;
            text(pose, buffers, power.shownCharge() + "%", left, top, model.from()[2], 0.17F, low ? LOW : TEXT);
            text(pose, buffers, power.shownIn() + " > " + power.shownOut() + " W", left, top - 1.4, model.from()[2], 0.075F, TEXT);
        } else {
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            for (int i = 0; i < LAMPS; i++) {
                boolean lit = power.shownCharge() > 100 * i / LAMPS;
                double x = 8.9 - 0.6 * i;
                double y = model.to()[1];
                CordRenderer.tube(pose.last(), buffer, new Vec3(x, y - 0.1, model.from()[2] + 1.2), new Vec3(x, y + 0.04, model.from()[2] + 1.2), 0.18,
                    lit ? LAMP_ON : LAMP_OFF, lit ? LightTexture.FULL_BRIGHT : light, lit ? LightTexture.FULL_BRIGHT : light);
            }
        }
        pose.popPose();
    }

    /** Writes from {@code left} on the front, as seen by whoever stands before it. */
    private void text(PoseStack pose, MultiBufferSource buffers, String text, double left, double top, double front, float size, int color) {
        pose.pushPose();
        pose.translate(left, top, front - 0.03);
        pose.scale(-size, -size, size);
        font.drawInBatch(text, 0.0F, 0.0F, color, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(PortablePowerBlockEntity power) {
        return cords.getRenderBoundingBox(power);
    }
}
