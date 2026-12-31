package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.block.TurnedShape;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import java.util.Locale;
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
 * Photovoltaic solar panel, thin on a frame. An empty hand tilts it towards its front.
 * Participates in the electrical grid as a through-conductor endpoint source: its own node
 * hosts the Thevenin source (discovered per-tick by {@code GridManager}), and returning
 * {@code true} from {@code isThroughConductor} lets a cable placed adjacent to the panel
 * merge grids in either placement order.
 */
public class SolarPanelBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, 2);
    /** Degrees of each tilt; block models turn in steps of 22.5. */
    private static final double[] DEGREES = {0.0, 22.5, 45.0};
    /** Height of the middle of the panel at each tilt, in pixels. */
    private static final double[] MIDDLE = {5.4, 5.4, 7.0};
    private static final int STRIPS = 4;
    private static final TurnedShape[] SHAPES = {shape(0), shape(1), shape(2)};

    private final SolarPanelType panelType;

    public SolarPanelBlock(Properties settings, SolarPanelType panelType) {
        super(settings);
        this.panelType = panelType;
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(TILT, 0));
    }

    private static TurnedShape shape(int tilt) {
        double[][] strips = new double[STRIPS][];
        double radians = Math.toRadians(DEGREES[tilt]);
        for (int i = 0; i < STRIPS; i++) {
            double from = 16.0 * i / STRIPS;
            double to = 16.0 * (i + 1) / STRIPS;
            double top = MIDDLE[tilt] + 0.6 + (0.5 * (from + to) - 8.0) * Math.tan(radians);
            strips[i] = new double[]{0.0, 0.0, from, 16.0, Math.max(1.0, top), to};
        }
        return new TurnedShape(strips);
    }

    public static double degrees(BlockState state) {
        return state.hasProperty(TILT) ? DEGREES[state.getValue(TILT)] : 0.0;
    }

    public static double middle(int tilt) {
        return MIDDLE[tilt];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            BlockState next = state.cycle(TILT);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.7F, 0.8F);
            Component lean = next.getValue(TILT) == 0 ? Component.translatable("block.voltcraft.solar_panel.flat")
                : Component.translatable("block.voltcraft.solar_panel.tilt", String.format(Locale.ROOT, "%.0f", degrees(next)),
                    Component.translatable("block.voltcraft.solar_panel." + next.getValue(FACING).getName()));
            player.displayClientMessage(level.getBlockEntity(pos) instanceof SolarPanelBlockEntity panel && level instanceof ServerLevel world
                ? Component.empty().append(lean).append(". ").append(panel.describeSun(world)) : lean, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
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
        builder.add(FACING, TILT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(TILT)].of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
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