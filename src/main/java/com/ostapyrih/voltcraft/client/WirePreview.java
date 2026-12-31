package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import com.ostapyrih.voltcraft.block.wiring.WireShapes;
import com.ostapyrih.voltcraft.item.WireItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Outlines the piece of wire a click would lay: green when it goes on from the wire in hand, white when it begins a new one. */
final class WirePreview {
    private WirePreview() {
    }

    static void render(RenderHighlightEvent.Block event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.mayBuild()) {
            return;
        }
        ItemStack stack = player.getMainHandItem().getItem() instanceof WireItem ? player.getMainHandItem() : player.getOffhandItem();
        if (!(stack.getItem() instanceof WireItem)) {
            return;
        }
        WireLeading.Preview preview = WireLeading.preview(player.level(), player, stack, event.getTarget());
        if (preview == null) {
            return;
        }
        PoseStack poses = event.getPoseStack();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        Vec3 camera = event.getCamera().getPosition();
        for (WireLeading.Piece piece : preview.pieces()) {
            Vec3 at = Vec3.atLowerCornerOf(piece.pos()).subtract(camera);
            for (WireShapes.Piece part : WireShapes.pieces(WireShapes.laid(player.level(), piece.pos(), piece.run()))) {
                AABB box = part.box();
                LevelRenderer.renderLineBox(poses, lines, new AABB(box.getMinPosition().scale(1.0 / 16.0), box.getMaxPosition().scale(1.0 / 16.0))
                    .inflate(0.004).move(at), preview.goesOn() ? 0.25F : 1.0F, 1.0F, preview.goesOn() ? 0.35F : 1.0F, 0.9F);
            }
        }
    }
}
