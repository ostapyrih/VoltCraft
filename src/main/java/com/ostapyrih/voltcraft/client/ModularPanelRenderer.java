package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlockEntity;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/** The devices on the rails of a modular panel: lever up while on, and the number in the window of a relay. */
final class ModularPanelRenderer implements BlockEntityRenderer<ModularPanelBlockEntity> {
    /** From the middle of the model of a device to its place before the back of the panel, in pixels. */
    private static final double OUT = 5.5;
    private static final int GREEN = 0xFF7CFF8A;
    private static final int RED = 0xFFFF7A5C;
    private static final int INK = 0xFF2B2F33;
    /** Each group by its number, with an arrow to the side where its cable leaves. */
    private static final String[] GROUP_SIGNS = {"\u2190 1", "2 \u2193", "3 \u2192"};
    /** Middle of the strip between the rails, and its front. */
    private static final double SIGN_Y = 8.0;
    private static final double SIGN_Z = 12.6;
    private final BlockRenderDispatcher blocks;
    private final Font font;

    ModularPanelRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
        font = context.getFont();
    }

    private static ModelResourceLocation model(PanelModule module, boolean on) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID,
            "block/panel_module_" + module.getSerializedName() + (on ? "" : "_off")));
    }

    static void registerModels(Consumer<ModelResourceLocation> register) {
        for (PanelModule module : PanelModule.values()) {
            register.accept(model(module, true));
            register.accept(model(module, false));
        }
    }

    @Override
    public void render(ModularPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ModularPanelBlock block = panel.panel();
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - panel.getBlockState().getValue(FixtureBlock.FACING).toYRot()));
        pose.translate(-0.5F, 0.0F, -0.5F);
        for (int group = 0; group < ModularPanelBlock.GROUPS; group++) {
            String sign = block.columns() > ModularPanelBlock.GROUPS ? GROUP_SIGNS[group] : GROUP_SIGNS[group].replace(" ", "");
            FixtureText.draw(font, pose, buffers, sign, 8.0 - block.acrossGroup(group), SIGN_Y, SIGN_Z, 0.11F, 1.8F, INK);
        }
        for (int i = 0; i < block.places(); i++) {
            PanelModule module = panel.module(i);
            if (module == null) {
                continue;
            }
            pose.pushPose();
            pose.translate(-block.across(i) / 16.0, block.rise(i) / 16.0, OUT / 16.0);
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null,
                Minecraft.getInstance().getModelManager().getModel(model(module, panel.isClosed(i))), 1.0F, 1.0F, 1.0F, light, overlay);
            if (module == PanelModule.VOLTAGE_RELAY) {
                FixtureText.draw(font, pose, buffers, panel.display(i), 8.0, 8.78, 6.6, 0.075F, 1.6F, panel.isClosed(i) ? GREEN : RED);
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
