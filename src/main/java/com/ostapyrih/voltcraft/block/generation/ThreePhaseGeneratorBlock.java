package com.ostapyrih.voltcraft.block.generation;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.server.level.ServerLevel;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.ostapyrih.voltcraft.block.TurnedShape;

import java.util.Locale;

/** 6 kW engine set: three 230 V lines at the back, left and right, neutral at the front. */
public class ThreePhaseGeneratorBlock extends DeviceBlock {
    public static final BooleanProperty RUNNING = PortableGeneratorBlock.RUNNING;

    /** Front of the socket panel, from the front of the block space, in pixels of the model. */
    public static final double PANEL = 0.9;
    private static final TurnedShape SHAPE = new TurnedShape(new double[]{0.2, 0, PANEL, 15.8, 13.6, 16});

    public ThreePhaseGeneratorBlock(Properties settings) {
        super(settings);
        registerDefaultState(defaultBlockState().setValue(RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RUNNING);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThreePhaseGeneratorBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        int burnTicks = stack.getBurnTime(null);
        if (burnTicks <= 0) {
            return super.useItemOn(stack, state, world, pos, player, hand, hit);
        }
        if (world.getBlockEntity(pos) instanceof ThreePhaseGeneratorBlockEntity generator && !world.isClientSide()) {
            double seconds = generator.addFuel(burnTicks);
            VoltcraftSounds.play(world, pos, VoltcraftSounds.GENERATOR_REFUEL);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT, "Added fuel: +%.0fs at full load.", seconds))
                .withStyle(ChatFormatting.GOLD), true);
            if (!player.getAbilities().instabuild) {
                ItemStack remainder = stack.getCraftingRemainingItem();
                stack.shrink(1);
                if (!remainder.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(remainder);
                }
            }
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (world.getBlockEntity(pos) instanceof ThreePhaseGeneratorBlockEntity generator && !world.isClientSide()) {
            if (generator.getElectricalDevice().output().isLatched()) {
                String cause = generator.getElectricalDevice() instanceof DeviceAdapter adapter && adapter.isShorted()
                    ? "a short circuit." : "another source out of step with this one.";
                generator.getElectricalDevice().output().reset();
                player.displayClientMessage(Component.literal("Output breaker closed. It had tripped on " + cause).withStyle(ChatFormatting.GOLD), false);
            } else if (!generator.engine().use((ServerLevel) world, pos, player, generator.isFuelled())) {
                player.displayClientMessage(Component.literal(generator.describeState())
                    .withStyle(generator.isRunning() ? ChatFormatting.GREEN : ChatFormatting.GRAY), false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        return world.isClientSide() ? (w, pos, st, be) -> LoopingDevice.Client.ticker.accept(be) : super.getTicker(world, state, type);
    }

    @Override
    public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (state.getValue(RUNNING)) {
            Vec3 pipe = DeviceAdapter.modelPoint(state.getValue(FACING), 11.0, 9.6, 13.6);
            world.addParticle(ParticleTypes.SMOKE, pos.getX() + pipe.x, pos.getY() + pipe.y, pos.getZ() + pipe.z, 0.0, 0.05, 0.0);
        }
    }
}
