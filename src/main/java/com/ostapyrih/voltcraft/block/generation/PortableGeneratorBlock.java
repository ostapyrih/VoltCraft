package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import net.minecraft.world.ItemInteractionResult;
import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1.8-2.2 kW Portable Inverter Generator block.
 * Consumes furnace fuels, runs with an eco-throttle load-adaptive 4-stroke engine model,
 * and supplies 230V 50Hz pure sine wave AC power from its front socket.
 */
public class PortableGeneratorBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    public static final MapCodec<PortableGeneratorBlock> CODEC = simpleCodec(PortableGeneratorBlock::new);

    /** Front of the socket panel, from the front of the block space, in pixels of the model. */
    public static final double PANEL = 1.7;
    private static final TurnedShape SHAPE = new TurnedShape(new double[]{3, 0, PANEL, 13, 9.4, 16}, new double[]{7, 9.4, 4, 9, 12, 12});

    public PortableGeneratorBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any()
            .setValue(FACING, Direction.NORTH)
            .setValue(RUNNING, false)
        );
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return GridDevices.hasTerminal(world, pos, side);
    }

    @Override
    public boolean isThroughConductor() {
        return false;
    }

   
    /**
     * Ticks at full load from fuel that burns {@code burnTicks} in a furnace. One coal (1600 ticks) is
     * 1 kg at 27.9 MJ; an 18% efficient set turns that into 1.4 kWh.
     */
    public static int fuelTicks(int burnTicks) {
        double ticksPerCoal = 27.9e6 * 0.18
            / (PortableGeneratorBlockEntity.RATED_POWER_WATTS * VoltcraftApi.TICK_SECONDS * VoltcraftApi.TIME_SCALE);
        return Math.max(1, (int) Math.round(burnTicks * ticksPerCoal / 1600.0));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int burnTicks = stack.getBurnTime(null);
        if (burnTicks > 0) {
            if (!world.isClientSide()) {
                BlockEntity be = world.getBlockEntity(pos);
                if (be instanceof PortableGeneratorBlockEntity gen) {
                    int fuelTicks = fuelTicks(burnTicks);
                    gen.addFuel(fuelTicks);

                    VoltcraftSounds.play(world, pos, VoltcraftSounds.GENERATOR_REFUEL);
                    player.displayClientMessage(Component.literal("Added fuel: +" + (fuelTicks / 20) + "s at full load.").withStyle(ChatFormatting.GOLD), true);

                    if (!player.getAbilities().instabuild) {
                        ItemStack remainder = stack.getCraftingRemainingItem();
                        stack.shrink(1);
                        if (!remainder.isEmpty()) {
                            player.getInventory().placeItemBackInInventory(remainder);
                        }
                    }
                }
            }
            return ItemInteractionResult.SUCCESS;
        }

        return super.useItemOn(stack, state, world, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof PortableGeneratorBlockEntity gen) {
                if (gen.isBreakerOpen()) {
                    String cause = gen.isShorted() ? "a short circuit."
                        : "another source with a different frequency in the same circuit.";
                    gen.closeBreaker();
                    player.displayClientMessage(Component.literal("Output breaker closed. It had tripped on " + cause).withStyle(ChatFormatting.GOLD), false);
                    return InteractionResult.SUCCESS;
                }
                if (gen.engine().use((ServerLevel) world, pos, player, gen.isFuelled())) {
                    return InteractionResult.SUCCESS;
                }
                int fuelSec = (int) Math.round(gen.getRemainingFuelTicks() / 20.0);
                double loadW = gen.getLastDeliveredPowerWatts();
                boolean running = gen.isRunning();
                player.displayClientMessage(
                    Component.literal(String.format("Generator %s | Fuel: %ds | Output: %.0f W / 1800 W @ 230V AC",
                        running ? "RUNNING" : gen.isFuelled() ? "STOPPED" : "STOPPED (EMPTY)", fuelSec, loadW)
                    ).withStyle(running ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    false
                );
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (state.getValue(RUNNING)) {
            Direction facing = state.getValue(FACING);
            Direction exhaustDir = facing.getClockWise(); // Exhaust pipe on side

            Vec3 at = DeviceAdapter.modelPoint(facing, 13.6, 6.2, 11.0);
            double px = pos.getX() + at.x;
            double py = pos.getY() + at.y;
            double pz = pos.getZ() + at.z;

            world.addParticle(ParticleTypes.SMOKE, px, py, pz,
                exhaustDir.getStepX() * 0.05, 0.05, exhaustDir.getStepZ() * 0.05);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortableGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide()) return (w, pos, st, be) -> LoopingDevice.Client.ticker.accept(be);
        return (w, pos, st, be) -> {
            if (be instanceof PortableGeneratorBlockEntity gen && w instanceof ServerLevel sw) {
                gen.tick(sw);
            }
        };
    }
}
