package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.simulation.generation.SolarPanelType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Photovoltaic solar panel block with slab-style 6-pixel height.
 * Participates in the electrical grid as a through-conductor endpoint source: its own node
 * hosts the Thevenin source (discovered per-tick by {@code GridManager}), and returning
 * {@code true} from {@code isThroughConductor} lets a cable placed adjacent to the panel
 * merge grids in either placement order.
 */
public class SolarPanelBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    protected static final VoxelShape SLAB_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);

    private final SolarPanelType panelType;

    public SolarPanelBlock(Properties settings, SolarPanelType panelType) {
        super(settings);
        this.panelType = panelType;
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    public SolarPanelType getPanelType() {
        return panelType;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return RecordCodecBuilder.mapCodec(instance ->
            instance.group(propertiesCodec())
                .apply(instance, s -> new SolarPanelBlock(s, panelType))
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SLAB_SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // ==================== IElectricalConnectable ====================

    /**
     * Panels connect on every face except the sky-facing surface (which is the PV absorber).
     * This mirrors how a real panel exposes its DC terminals on the underside and edges.
     */
    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        Direction facing = state.getValue(FACING);
        return side == facing || side == facing.getOpposite();
    }

    @Override
    public boolean isThroughConductor() {
        return false;
    }

    // ==================== Lifecycle ====================

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state, panelType);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide()) return null;
        return (w, pos, st, be) -> {
            if (be instanceof SolarPanelBlockEntity spbe && w instanceof ServerLevel sw) {
                spbe.tick(sw);
            }
        };
    }
}