package com.ostapyrih.voltcraft.block.storage;

import net.minecraft.world.ItemInteractionResult;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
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
import com.ostapyrih.voltcraft.block.TurnedShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Modular Battery Rack Block.
 * Contains 16 internal bays for inserting and extracting individual portable battery cells
 * (18650 Li-Ion, 21700 Li-Ion, NiMH, NiCd, etc.).
 * Supports reconfigurable Series or Parallel internal busbar topology.
 */
public class BatteryRackBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final TurnedShape SHAPE = new TurnedShape(new double[]{1.4, 0, 1.4, 14.6, 11.4, 14.6}, new double[]{7, 11.4, 2, 9, 12.8, 4},
        new double[]{7, 11.4, 12, 9, 12.8, 14});

    public BatteryRackBlock(Properties settings) {
        super(settings);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        Direction facing = state.getValue(FACING);
        return side == facing || side == facing.getOpposite();
    }

    @Override
    public boolean isThroughConductor() {
        return false;
    }

    @Override
    protected ConductorType getPlacementConductorType() {
        return ConductorType.HEAVY_COPPER;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryRackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        return world.isClientSide() ? null : (w, p, s, be) -> {
            if (be instanceof BatteryRackBlockEntity rack) {
                rack.tick((ServerLevel) w);
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof BatteryRackBlockEntity rack) {
                // Reconfigure busbars between Series and Parallel using Copper Busbar or Cables
                if (stack.is(VoltcraftBlocks.COPPER_BUSBAR.asItem()) ||
                    (stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof CableBlock)) {
                    rack.toggleWiringMode();
                    player.displayClientMessage(Component.literal("Reconfigured Internal Busbars to: " + rack.getWiringMode().name() + " Mode").withStyle(ChatFormatting.AQUA), true);
                    return ItemInteractionResult.SUCCESS;
                }

                if (stack.getItem() instanceof BatteryCellItem) {
                    if (!rack.canPlaceItem(0, stack)) {
                        player.displayClientMessage(Component.literal("Rack already holds " + rack.getChemistry().getDisplayName()
                            + " cells: chemistries cannot be mixed.").withStyle(ChatFormatting.RED), true);
                        return ItemInteractionResult.SUCCESS;
                    }
                    // Try to insert cell into first empty slot
                    for (int i = 0; i < rack.getContainerSize(); i++) {
                        if (rack.getItem(i).isEmpty()) {
                            ItemStack inserted = stack.split(1);
                            rack.setItem(i, inserted);
                            player.displayClientMessage(Component.literal(String.format("Slotted %s into Bay %d/16", inserted.getHoverName().getString(), i + 1)).withStyle(ChatFormatting.GREEN), true);
                            return ItemInteractionResult.SUCCESS;
                        }
                    }
                    player.displayClientMessage(Component.literal("Battery Rack is full (16/16 bays occupied)!").withStyle(ChatFormatting.RED), true);
                    return ItemInteractionResult.SUCCESS;
                }
            }
        }
        return super.useItemOn(stack, state, world, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof BatteryRackBlockEntity rack) {
                // Sneak-click with empty hand extracts the last cell
                if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                    for (int i = rack.getContainerSize() - 1; i >= 0; i--) {
                        ItemStack slotted = rack.getItem(i);
                        if (!slotted.isEmpty()) {
                            ItemStack removed = rack.removeItemNoUpdate(i);
                            player.addItem(removed);
                            player.displayClientMessage(Component.literal(String.format("Extracted %s from Bay %d/16", removed.getHoverName().getString(), i + 1)).withStyle(ChatFormatting.YELLOW), true);
                            return InteractionResult.SUCCESS;
                        }
                    }
                    player.displayClientMessage(Component.literal("Battery Rack is empty!").withStyle(ChatFormatting.GRAY), true);
                    return InteractionResult.SUCCESS;
                }

                // Regular right click displays rack telemetry
                int count = rack.getSlottedCellCount();
                double soc = rack.getStateOfCharge() * 100.0;
                double v = rack.getElectromotiveForce();
                double maxJ = rack.getMaxStorageJoules();
                double avgT = rack.getAverageTemperatureCelsius();
                double maxT = rack.getMaxCellTemperatureCelsius();

                ChatFormatting tempColor = maxT > 70.0 ? ChatFormatting.RED : (maxT > 45.0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN);

                player.displayClientMessage(Component.literal("--- Modular Battery Rack (16 Bays) ---").withStyle(ChatFormatting.GOLD), false);
                player.displayClientMessage(Component.literal(String.format("Occupied Bays: %d / 16", count)).withStyle(ChatFormatting.WHITE), false);
                player.displayClientMessage(Component.literal(String.format("Wiring Configuration: %s (Click with Copper Busbar to toggle)", rack.getWiringMode().name())).withStyle(ChatFormatting.YELLOW), false);
                player.displayClientMessage(Component.literal(String.format("Rack EMF: %.2fV", v)).withStyle(ChatFormatting.AQUA), false);
                player.displayClientMessage(Component.literal(String.format("Average SoC: %.1f%%", soc)).withStyle(ChatFormatting.GREEN), false);
                player.displayClientMessage(Component.literal(String.format("Temperature: %.1f°C (Max: %.1f°C)", avgT, maxT)).withStyle(tempColor), false);
                player.displayClientMessage(Component.literal(String.format("Capacity: %.1f kJ (%.2f Wh)", maxJ / 1000.0, maxJ / 3600.0)).withStyle(ChatFormatting.YELLOW), false);
                player.displayClientMessage(Component.literal("Sneak + Right-Click with empty hand to extract cells.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (level instanceof ServerLevel world && !state.is(newState.getBlock())) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof BatteryRackBlockEntity rack) {
                rack.dropCells(world);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
