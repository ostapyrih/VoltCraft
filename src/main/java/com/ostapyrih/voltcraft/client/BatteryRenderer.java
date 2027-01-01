package com.ostapyrih.voltcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What changes on a battery: the charge lamps of a module, the cells in a rack. */
final class BatteryRenderer {
    private static final int OFF = 0xFF20262B;
    private static final int GREEN = 0xFF3BE36A;
    private static final int RED = 0xFFFF3B30;

    private BatteryRenderer() {
    }

    static final class Lamps implements BlockEntityRenderer<BatteryBlockEntity> {
        Lamps(BlockEntityRendererProvider.Context context) {
        }

        /** One red lamp when the protection has cut the battery off or a fifth of the charge is left. */
        @Override
        public void render(BatteryBlockEntity battery, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (!(battery.getBlockState().getBlock() instanceof BatteryBlock block) || block.build() != BatteryBlock.Build.MODULE) {
                return;
            }
            MovingPartsRenderer.enter(pose, battery);
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            int lit = battery.lamps();
            for (int i = 0; i < BatteryBlockEntity.LAMPS; i++) {
                boolean on = i < Math.abs(lit);
                double z = 12.3 - 0.75 * i;
                CordRenderer.tube(pose.last(), buffer, new Vec3(15.5, 6.9, z), new Vec3(15.7, 6.9, z), 0.24, !on ? OFF : lit <= 1 ? RED : GREEN,
                    on ? LightTexture.FULL_BRIGHT : light, on ? LightTexture.FULL_BRIGHT : light);
            }
            pose.popPose();
        }
    }

    static final class Rack implements BlockEntityRenderer<BatteryRackBlockEntity> {
        private static final double FLOOR = 0.8;
        private static final double PITCH = 3.0;
        private static final int ROW = 4;
        private static final int NICKEL = 0xFFC9CCCE;

        Rack(BlockEntityRendererProvider.Context context) {
        }

        /** Middle of a bay. They go to and fro, from the near left of whoever placed the rack, as cells in series are joined. */
        private static Vec3 bay(int bay) {
            int row = bay / ROW;
            int column = row % 2 == 0 ? bay % ROW : ROW - 1 - bay % ROW;
            return new Vec3(12.5 - PITCH * row, FLOOR, 12.5 - PITCH * column);
        }

        /** In series every second cell stands on its head, and nickel strips join them in pairs; in parallel all stand alike. */
        @Override
        public void render(BatteryRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            MovingPartsRenderer.enter(pose, rack);
            VertexConsumer buffer = buffers.getBuffer(CordRenderer.TYPE);
            boolean series = rack.getWiringMode() == BatteryRackBlockEntity.RackWiringMode.SERIES;
            for (int bay = 0; bay < rack.getContainerSize(); bay++) {
                ItemStack cell = rack.getItem(bay);
                if (cell.isEmpty()) {
                    continue;
                }
                CellLook look = CellLook.of(cell).inRack();
                boolean onHead = series && bay % 2 == 1;
                Vec3 foot = bay(bay);
                look.draw(pose.last(), buffer, onHead ? foot.add(0.0, look.length(), 0.0) : foot, new Vec3(0.0, onHead ? -1.0 : 1.0, 0.0), light);
                boolean joined = series ? bay % 2 == 0 : bay % ROW < ROW - 1;
                if (joined && !rack.getItem(bay + 1).isEmpty()) {
                    Vec3 top = foot.add(0.0, look.length() + 0.04, 0.0);
                    Vec3 next = bay(bay + 1).add(0.0, look.length() + 0.04, 0.0);
                    Vec3 along = next.subtract(top).normalize();
                    CordRenderer.turned(pose.last(), buffer, top.subtract(along.scale(0.5)), along, new CordRenderer.Ring[]{
                        new CordRenderer.Ring(0.0, 0.5, 0.06, NICKEL), new CordRenderer.Ring(PITCH + 1.0, 0.5, 0.06, NICKEL)}, light, true);
                }
            }
            pose.popPose();
        }
    }
}
