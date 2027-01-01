package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryChargerBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The cells in the bays of a charger, and a lamp behind each. */
final class ChargerRenderer implements BlockEntityRenderer<BatteryChargerBlockEntity> {
    private static final int LAMP_OFF = 0xFF3A2A2A;
    private static final int LAMP_RED = 0xFFFF3B30;
    private static final int LAMP_GREEN = 0xFF3BE36A;

    ChargerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BatteryChargerBlockEntity charger, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - charger.getBlockState().getValue(BatteryChargerBlock.FACING).toYRot()));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        pose.translate(-8.0F, 0.0F, -8.0F);
        VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
        for (int bay = 0; bay < BatteryChargerBlockEntity.BAYS; bay++) {
            // Bay 1 is on the left of whoever stands in front.
            double x = 12.05 - 2.7 * bay;
            BatteryChargerBlockEntity.Lamp lamp = charger.getLamp(bay);
            int color = switch (lamp) {
                case OFF -> LAMP_OFF;
                case CHARGING -> LAMP_RED;
                case FULL -> LAMP_GREEN;
            };
            int glow = lamp == BatteryChargerBlockEntity.Lamp.OFF ? light : LightTexture.FULL_BRIGHT;
            CordRenderer.tube(pose.last(), buffer, new Vec3(x, 3.1, 11.65), new Vec3(x, 3.45, 11.65), 0.4, color, glow, glow);
            ItemStack cell = charger.getItem(bay);
            if (cell.isEmpty()) {
                continue;
            }
            // Plus towards the lamps and the port, minus on the spring in front.
            CellLook look = CellLook.of(cell);
            look.draw(pose.last(), buffer, new Vec3(x, 1.0 + look.radius(), 4.8), new Vec3(0.0, 0.0, 1.0), light);
        }
        pose.popPose();
    }
}
