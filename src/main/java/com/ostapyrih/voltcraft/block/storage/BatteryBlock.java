package com.ostapyrih.voltcraft.block.storage;

import java.util.List;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 * Stationary electrochemical battery storage block (BESS).
 * Houses series/parallel chemistry stacks and interfaces directly with the electrical grid.
 */
public class BatteryBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** What the battery is built like. The posts are the highest part, for the wires end at the top of the outline. */
    public enum Build {
        /** A plastic case with six caps. */
        CASE(10.6, new double[]{3.2, 0, 0.5, 12.8, 9.4, 15.5}),
        /** A flat metal unit for a rack, with handles and charge lamps in front. */
        MODULE(9.7, new double[]{0.5, 0, 0.8, 15.5, 8.7, 15.2}),
        /** Single cells in a steel tray. */
        TRAY(9.7, new double[]{2, 0, 0.5, 14, 8.5, 15.5});

        private final double top;
        private final TurnedShape shape;

        Build(double top, double[] body) {
            this.top = top;
            this.shape = new TurnedShape(body, new double[]{7, body[4], 2, 9, top, 4}, new double[]{7, body[4], 12, 9, top, 14});
        }

        /** Upper end of the posts, in pixels. */
        public double top() {
            return top;
        }
    }

    private final BatteryChemistry chemistry;
    private final int seriesCount;
    private final int parallelCount;

    public BatteryBlock(Properties settings, BatteryChemistry chemistry, int seriesCount, int parallelCount) {
        super(settings);
        this.chemistry = chemistry;
        this.seriesCount = seriesCount;
        this.parallelCount = parallelCount;
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return build().shape.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    /** Plus on the left and minus on the right of whoever places it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, minusSide(ctx));
    }

    /** {@link #FACING} is the side of the minus post; the lamps and handles look to the right of it, at the player. */
    static Direction minusSide(BlockPlaceContext ctx) {
        return ctx.getHorizontalDirection().getClockWise();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        double charge = stack.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE, chemistry.getFactoryCharge());
        tooltip.add(Component.literal(String.format("State of Charge: %.1f%%", charge * 100.0)).withStyle(ChatFormatting.GREEN));
    }

    public Build build() {
        return switch (chemistry) {
            case LEAD_ACID -> Build.CASE;
            case NICD, NIMH -> Build.TRAY;
            default -> Build.MODULE;
        };
    }

    public BatteryChemistry getChemistry() {
        return chemistry;
    }

    public int getSeriesCount() {
        return seriesCount;
    }

    public int getParallelCount() {
        return parallelCount;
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
        return new BatteryBlockEntity(pos, state, chemistry, seriesCount, parallelCount);
    }

    // No ticker: the storage has no per-block tick work. Grid participation is
    // discovered centrally by GridManager.

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof BatteryBlockEntity battery) {
                double soc = battery.getStateOfCharge() * 100.0;
                double soh = battery.getStateOfHealth();
                double v = battery.getElectromotiveForce();
                double temp = battery.getTemperatureCelsius();

                player.displayClientMessage(Component.literal("--- " + chemistry.getDisplayName() + " Bank ---").withStyle(ChatFormatting.GOLD), false);
                player.displayClientMessage(Component.literal(String.format("Voltage: %.2fV (Nominal: %.2fV)", v, seriesCount * chemistry.getNominalVoltage())).withStyle(ChatFormatting.AQUA), false);
                player.displayClientMessage(Component.literal(String.format("State of Charge (SoC): %.1f%%", soc)).withStyle(ChatFormatting.GREEN), false);
                player.displayClientMessage(Component.literal(String.format("State of Health (SOH): %.1f%%", soh)).withStyle(ChatFormatting.DARK_GREEN), false);
                player.displayClientMessage(Component.literal(String.format("Core Temperature: %.1f°C", temp)).withStyle(temp > 60.0 ? ChatFormatting.RED : ChatFormatting.YELLOW), false);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
