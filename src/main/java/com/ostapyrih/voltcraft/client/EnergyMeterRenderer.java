package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.block.wiring.EnergyMeterBlock;
import com.ostapyrih.voltcraft.block.wiring.EnergyMeterBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** The number in the window of an energy meter. */
final class EnergyMeterRenderer implements BlockEntityRenderer<EnergyMeterBlockEntity> {
    private static final float WIDTH = 7.0F / 16.0F;
    /** Middle of the window above the middle of the block. */
    private static final float HEIGHT = 3.0F / 16.0F;
    private final Font font;

    EnergyMeterRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(EnergyMeterBlockEntity meter, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        String text = String.format(Locale.ROOT, "%07.1f", Math.floor(meter.wattHours() / 100.0) / 10.0 % 100000.0);
        float scale = WIDTH / font.width(text);
        pose.pushPose();
        pose.translate(0.5F, 0.5F + HEIGHT, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-meter.getBlockState().getValue(FixtureBlock.FACING).toYRot()));
        pose.translate(0.0F, 0.0F, EnergyMeterBlock.DEPTH / 16.0F - 0.5F + 0.002F);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2.0F, -font.lineHeight / 2.0F + 0.5F, 0xFFF2F2EA, false, pose.last().pose(), buffers,
            Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
