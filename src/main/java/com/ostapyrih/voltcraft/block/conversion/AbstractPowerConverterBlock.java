package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Base block for all multi-port conversion hardware (DC-DC converters, AC transformers, rectifiers, inverters).
 * Directional: Back face is Electrical Input (Primary), Front face is Electrical Output (Secondary).
 */
public abstract class AbstractPowerConverterBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public AbstractPowerConverterBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return GridDevices.hasTerminal(world, pos, side);
    }

    @Override
    public boolean isThroughConductor() {
        return false; // Multi-port converter isolated boundary: do not conduct through directly
    }

    /**
     * Converters never hold a grid node of their own: the input and output ports couple
     * two isolated networks through the endpoints discovered per-tick by
     * {@code GridManager}. Seeding a node here would link
     * conductors from the input side to the output side straight through the converter
     * position and short the isolation the conversion model depends on.
     */
    @Override
    protected boolean shouldSeedNode(BlockState state) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof AbstractPowerConverterBlockEntity converter) {
                if (player.isShiftKeyDown() && converter.isTripped()) {
                    converter.resetTrip();
                    player.displayClientMessage(Component.literal("Protection trip reset. Converter re-armed.").withStyle(ChatFormatting.GREEN), false);
                    return InteractionResult.SUCCESS;
                }
                player.openMenu(converter, pos);
            }
        }
        return InteractionResult.SUCCESS;
    }

    public abstract String getConverterDisplayName();

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        return world.isClientSide() ? (w, p, s, be) -> LoopingDevice.Client.ticker.accept(be) : (w, p, s, be) -> {
            if (be instanceof AbstractPowerConverterBlockEntity converter) {
                converter.tickElectrical((ServerLevel) w);
            }
        };
    }

    protected abstract TurnedShape outline();

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return outline().of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }
}
