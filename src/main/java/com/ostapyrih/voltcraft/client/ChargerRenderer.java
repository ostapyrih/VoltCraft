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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The cells in the bays of a charger, and a lamp in front of each. */
final class ChargerRenderer implements BlockEntityRenderer<BatteryChargerBlockEntity> {
    private static final int LAMP_OFF = 0xFF3A2A2A;
    private static final int LAMP_RED = 0xFFFF3B30;
    private static final int LAMP_GREEN = 0xFF3BE36A;

    ChargerRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Size in pixels and colour of the wrap. */
    private record Look(double length, double radius, int color) {
        static Look of(ItemStack stack) {
            String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            int color = name.contains("nicd") ? 0xFFBF9E33 : name.contains("nimh") ? 0xFF4E9149
                : name.contains("21700") ? 0xFF874DA0 : 0xFF339995;
            return name.contains("21700") ? new Look(5.6, 1.05, color) : name.contains("18650") ? new Look(5.2, 0.92, color)
                : name.contains("aaa") ? new Look(3.7, 0.58, color) : new Look(4.2, 0.75, color);
        }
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
            CordRenderer.tube(pose.last(), buffer, new Vec3(x, 2.1, 4.35), new Vec3(x, 2.45, 4.35), 0.4, color, glow, glow);
            ItemStack cell = charger.getItem(bay);
            if (cell.isEmpty()) {
                continue;
            }
            Look look = Look.of(cell);
            double r = look.radius();
            double l = look.length();
            // Plus towards the lamps, minus on the spring at the back.
            CordRenderer.turned(pose.last(), buffer, new Vec3(x, 1.0 + r, 11.2), new Vec3(0.0, 0.0, -1.0), new CordRenderer.Ring[]{
                CordRenderer.Ring.round(0.0, 0.9 * r, CordRenderer.METAL), CordRenderer.Ring.round(0.1, r, look.color()),
                CordRenderer.Ring.round(0.86 * l, r, CordRenderer.METAL), CordRenderer.Ring.round(0.94 * l, 0.9 * r, CordRenderer.METAL),
                CordRenderer.Ring.round(0.94 * l, 0.4 * r, CordRenderer.METAL), CordRenderer.Ring.round(l, 0.4 * r, CordRenderer.METAL)}, light);
        }
        pose.popPose();
    }
}
