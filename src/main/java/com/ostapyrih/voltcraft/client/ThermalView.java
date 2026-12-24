package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.item.tool.ThermalCameraItem;
import com.ostapyrih.voltcraft.item.tool.ThermalImage;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** What the player sees through a thermal camera: blocks in the colour of their temperature, and the scale. */
final class ThermalView {
    private static final float MARGIN = 0.004F;
    private static final int SCALE_HEIGHT = 90;

    private ThermalView() {
    }

    private static boolean isOpen(Minecraft minecraft) {
        return minecraft.player != null && minecraft.level != null && minecraft.player.isUsingItem()
            && minecraft.player.getUseItem().getItem() instanceof ThermalCameraItem;
    }

    static void renderBlocks(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !isOpen(minecraft)) {
            return;
        }
        ThermalImage image = ThermalImage.shown();
        Vec3 eye = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        // The camera's rotation is already in the render system at this stage.
        PoseStack pose = new PoseStack();
        VertexConsumer vertices = buffers.getBuffer(RenderType.debugFilledBox());
        for (ThermalImage.Spot spot : image.spots()) {
            int color = image.color(spot.celsius());
            for (AABB part : minecraft.level.getBlockState(spot.pos()).getShape(minecraft.level, spot.pos()).toAabbs()) {
                AABB box = part.move(spot.pos()).move(eye.reverse()).inflate(MARGIN);
                LevelRenderer.addChainedFilledBoxVertices(pose, vertices, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                    (color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, 0.85F);
            }
        }
        buffers.endBatch(RenderType.debugFilledBox());
    }

    static void renderScale(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isOpen(minecraft)) {
            return;
        }
        ThermalImage image = ThermalImage.shown();
        int x = graphics.guiWidth() - 22;
        int y = (graphics.guiHeight() - SCALE_HEIGHT) / 2;
        graphics.fill(x - 1, y - 1, x + 11, y + SCALE_HEIGHT + 1, 0xFF000000);
        for (int row = 0; row < SCALE_HEIGHT; row++) {
            float celsius = image.scaleTop() + (image.airC() - image.scaleTop()) * row / (SCALE_HEIGHT - 1);
            graphics.fill(x, y + row, x + 10, y + row + 1, 0xFF000000 | image.color(celsius));
        }
        label(graphics, image.scaleTop(), x + 10, y - 11);
        label(graphics, image.airC(), x + 10, y + SCALE_HEIGHT + 3);
        float aimed = image.airC();
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == BlockHitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            aimed = image.spots().stream().filter(spot -> spot.pos().equals(pos)).map(ThermalImage.Spot::celsius).findFirst().orElse(aimed);
        }
        String text = degrees(aimed);
        graphics.drawString(minecraft.font, text, (graphics.guiWidth() - minecraft.font.width(text)) / 2, graphics.guiHeight() / 2 + 28, 0xFFFFFFFF);
    }

    private static void label(GuiGraphics graphics, float celsius, int right, int y) {
        Minecraft minecraft = Minecraft.getInstance();
        String text = degrees(celsius);
        graphics.drawString(minecraft.font, text, right - minecraft.font.width(text), y, 0xFFFFFFFF);
    }

    private static String degrees(float celsius) {
        return String.format(Locale.ROOT, "%.0f \u00b0C", celsius);
    }
}
