package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A cell in a charger or rack: length and radius in pixels, and the colour of its wrap. */
record CellLook(double length, double radius, int color) {
    private static final int BAND = 0xFFE4E6E2;

    static CellLook of(ItemStack stack) {
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        int color = name.contains("nicd") ? 0xFFBF9E33 : name.contains("nimh") ? 0xFF4E9149 : name.contains("21700") ? 0xFF874DA0
            : name.contains("alkaline") ? 0xFFB08A3A : name.contains("zinc") ? 0xFF8A3535 : name.contains("lisocl2") ? 0xFF5B6E8C
            : name.contains("coin") ? CordRenderer.METAL : 0xFF339995;
        return name.contains("21700") ? new CellLook(5.6, 1.05, color) : name.contains("18650") ? new CellLook(5.2, 0.92, color)
            : name.contains("aaa") ? new CellLook(3.7, 0.58, color) : name.contains("coin") ? new CellLook(0.5, 1.1, color)
            : new CellLook(4.2, 0.75, color);
    }

    /** Sixteen cells stand close together in a rack, so there they are drawn larger, with the proportions of real ones. */
    CellLook inRack() {
        return color == CordRenderer.METAL ? new CellLook(1.2, 1.4, color) : length > 5.0 ? new CellLook(10.2, 1.42, color)
            : radius > 0.7 ? new CellLook(9.2, 1.32, color) : new CellLook(8.4, 0.95, color);
    }

    /** Steel can in a wrap with a light band, a white insulating ring and the button of the plus end.
     *  @param minus middle of the flat end
     *  @param towardsPlus along the cell */
    void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 minus, Vec3 towardsPlus, int light) {
        double r = radius;
        double l = length;
        CordRenderer.turned(pose, buffer, minus, towardsPlus, new CordRenderer.Ring[]{
            CordRenderer.Ring.round(0.0, 0.92 * r, CordRenderer.METAL), CordRenderer.Ring.round(0.02 * l, r, color),
            CordRenderer.Ring.round(0.62 * l, r, BAND), CordRenderer.Ring.round(0.67 * l, r, color),
            CordRenderer.Ring.round(0.95 * l, r, color), CordRenderer.Ring.round(0.965 * l, 0.9 * r, BAND),
            CordRenderer.Ring.round(0.965 * l, 0.62 * r, CordRenderer.METAL), CordRenderer.Ring.round(0.965 * l, 0.42 * r, CordRenderer.METAL),
            CordRenderer.Ring.round(l, 0.42 * r, CordRenderer.METAL)}, light);
    }
}
