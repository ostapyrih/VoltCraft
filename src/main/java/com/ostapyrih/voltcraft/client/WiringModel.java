package com.ostapyrih.voltcraft.client;

import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.WireShapes;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Thin wires, baked into the chunk like any block, so they cost nothing per frame. */
final class WiringModel extends BakedModelWrapper<BakedModel> {
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final ModelProperty<List<WireShapes.Laid>> LAID = new ModelProperty<>();
    private final Map<WireShapes.Laid, List<BakedQuad>> baked = new ConcurrentHashMap<>();

    WiringModel(BakedModel original) {
        super(original);
    }

    /** Asked while the chunk is built, when the devices the wires lead to can be looked up. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        List<WireRun> runs = data.get(WiringBlockEntity.RUNS);
        return runs == null ? data : ModelData.of(LAID, runs.stream().map(run -> WireShapes.laid(level, pos, run)).toList());
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                    @Nullable RenderType renderType) {
        List<WireShapes.Laid> runs = data.get(LAID);
        if (side != null || runs == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        runs.forEach(run -> quads.addAll(baked.computeIfAbsent(run, WiringModel::bake)));
        return quads;
    }

    private static List<BakedQuad> bake(WireShapes.Laid laid) {
        WireRun run = laid.run();
        List<BakedQuad> quads = new ArrayList<>();
        for (WireShapes.Piece piece : WireShapes.pieces(laid)) {
            AABB box = piece.box();
            WireColor color = piece.core() != null ? piece.core() : run.color();
            int tint = color == null ? -1 : color.ordinal();
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, color != null ? "block/wire" : "block/" + run.type().getId()));
            double[] size = {box.getXsize(), box.getYsize(), box.getZsize()};
            for (Direction face : Direction.values()) {
                // The texture runs along the wire: u is the longer edge of the face.
                double u = size[face.getAxis() == Direction.Axis.X ? 2 : 0];
                Direction.Axis upright = face.getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
                double v = size[upright.ordinal()];
                // The middle of a straight wire is a square and has to go on like its ends.
                boolean turned = Math.abs(u - v) > 0.01 ? v > u : !run.ends().isEmpty() && run.isFreeAlong(upright);
                float[] uv = {0.0F, 0.0F, (float) Math.min(16.0, Math.max(0.5, Math.max(u, v))), 2.0F};
                quads.add(BAKERY.bakeQuad(new Vector3f((float) box.minX, (float) box.minY, (float) box.minZ),
                    new Vector3f((float) box.maxX, (float) box.maxY, (float) box.maxZ),
                    new BlockElementFace(null, tint, "", new BlockFaceUV(uv, turned ? 90 : 0)), sprite, face, BlockModelRotation.X0_Y0, null, true));
            }
        }
        return quads;
    }
}
