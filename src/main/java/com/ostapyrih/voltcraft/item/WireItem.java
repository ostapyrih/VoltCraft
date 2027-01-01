package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Thin wire that is laid along walls and floors. A single wire comes in six colours, chosen by sneaking and clicking into the air. */
public class WireItem extends Item {
    private static final Map<ConductorType, WireItem> BY_TYPE = new EnumMap<>(ConductorType.class);
    /** Order in which the colours are offered: battery wires first. */
    private static final List<WireColor> COLORS = List.of(WireColor.RED, WireColor.BLACK, WireColor.BROWN, WireColor.BLUE, WireColor.GREY, WireColor.EARTH);
    private final ConductorType type;

    public WireItem(ConductorType type, Properties settings) {
        super(isCable(type) ? settings : settings.component(VoltcraftDataComponents.WIRE_COLOR, WireColor.RED));
        this.type = type;
        BY_TYPE.put(type, this);
    }

    public ConductorType type() {
        return type;
    }

    public boolean isCable() {
        return isCable(type);
    }

    private static boolean isCable(ConductorType type) {
        return type == ConductorType.MAINS_CABLE || type == ConductorType.LOW_VOLTAGE_CABLE;
    }

    /** Null for a cable. */
    public WireColor color(ItemStack stack) {
        return isCable() ? null : stack.getOrDefault(VoltcraftDataComponents.WIRE_COLOR, WireColor.RED);
    }

    public ItemStack of(WireColor color) {
        ItemStack stack = new ItemStack(this);
        if (!isCable()) {
            stack.set(VoltcraftDataComponents.WIRE_COLOR, color);
        }
        return stack;
    }

    public static ItemStack stackOf(WireRun run) {
        return BY_TYPE.get(run.type()).of(run.color());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isCable() || !player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        stack.set(VoltcraftDataComponents.WIRE_COLOR, COLORS.get((COLORS.indexOf(color(stack)) + 1) % COLORS.size()));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** A face of a block space that a wire can lie on. */
    public record Surface(BlockPos pos, Direction face) {
    }

    /** Where a click lays a wire. @param looking the way the player looks */
    public static Surface surface(Level level, BlockPos clicked, Direction side, Vec3 hit, Direction looking) {
        BlockState state = level.getBlockState(clicked);
        if (level.getBlockEntity(clicked) instanceof WiringBlockEntity wiring && !wiring.runs().isEmpty()) {
            return new Surface(clicked, wiring.runAt(hit).face());
        }
        if (state.getBlock() instanceof FixtureBlock) {
            Direction face = state.getValue(FixtureBlock.FACING).getOpposite();
            return new Surface(clicked.relative(side.getAxis() == face.getAxis() ? edge(clicked, hit, face) : side), face);
        }
        if (state.getBlock() instanceof GroundRodBlock) {
            return new Surface(clicked.relative(side.getAxis().isVertical() ? looking.getOpposite() : side), Direction.DOWN);
        }
        return state.canBeReplaced() ? new Surface(clicked, Direction.DOWN) : new Surface(clicked.relative(side), side.getOpposite());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        Direction side = context.getClickedFace();
        Surface surface = surface(level, clicked, side, context.getClickLocation(), context.getHorizontalDirection());
        BlockPos pos = surface.pos();
        Direction face = surface.face();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player != null && !player.mayUseItemAt(pos, side, stack)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel world) {
            if (player != null) {
                return WireLeading.clickSurface(world, player, stack, pos, face, context.getClickLocation())
                    ? InteractionResult.CONSUME : InteractionResult.FAIL;
            }
            if (!WireLaying.lay(world, pos, face, type, color(stack), true)) {
                return InteractionResult.FAIL;
            }
            VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
            stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** The edge of a fixture nearest to the point clicked on its front. */
    private static Direction edge(BlockPos pos, Vec3 hit, Direction face) {
        Vec3 d = hit.subtract(Vec3.atCenterOf(pos));
        return switch (face.getAxis()) {
            case X -> Direction.getNearest(0.0, d.y, d.z);
            case Y -> Direction.getNearest(d.x, 0.0, d.z);
            case Z -> Direction.getNearest(d.x, d.y, 0.0);
        };
    }

    @Override
    public Component getName(ItemStack stack) {
        return isCable() ? super.getName(stack) : Component.translatable("item.voltcraft.wire.colored", super.getName(stack),
            Component.translatable("voltcraft.wire." + color(stack).getSerializedName()));
    }

    /** Lasting current, and the power that makes at the voltages the wire is usual for. */
    private Component rating() {
        int[] volts = switch (type) {
            case MAINS_CABLE -> new int[] {230};
            case LOW_VOLTAGE_CABLE -> new int[] {12, 24};
            case INSULATED_COPPER -> new int[] {12, 230};
            default -> new int[] {12, 48};
        };
        int amps = type == ConductorType.LOW_VOLTAGE_CABLE ? 3 : (int) type.getMaxAmpacity();
        List<Object> words = new ArrayList<>(List.of(amps));
        for (int v : volts) {
            words.add(power(amps * v));
            words.add(v);
        }
        return Component.translatable("item.voltcraft.wire.hint.rating." + volts.length, words.toArray()).withStyle(ChatFormatting.YELLOW);
    }

    private static String power(int watts) {
        return watts < 100 ? watts + " W" : watts < 1000 ? watts / 10 * 10 + " W" : watts / 1000 + "." + watts % 1000 / 100 + " kW";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(rating());
        tooltip.add(Component.translatable("item.voltcraft." + type.getId() + ".hint").withStyle(ChatFormatting.GRAY));
        if (!isCable()) {
            tooltip.add(Component.translatable("voltcraft.wire." + color(stack).getSerializedName() + ".use").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.voltcraft.wire.hint.color").withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("item.voltcraft.wire.hint.lead").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.voltcraft.wire.hint.lay").withStyle(ChatFormatting.DARK_GRAY));
    }
}
