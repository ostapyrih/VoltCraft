package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wall socket, or the block of outlets of an extension lead, which has a plug instead of wires. */
public class OutletBlock extends FixtureBlock {
    /** Pixels from side to side. */
    public static final double DOUBLE_WIDTH = 15.4;
    private final int outlets;
    private final int leadLength;
    private final PlugType type;
    @Nullable
    private final PowerAdapter.Kind supply;
    private final boolean sealed;

    /** A USB socket with two ports and the supply for them inside. */
    public OutletBlock(Properties settings, PowerAdapter.Kind supply) {
        super(settings, 10.0, 10.0, 2.0);
        this.outlets = 2;
        this.leadLength = 0;
        this.type = supply.plug();
        this.supply = supply;
        this.sealed = false;
    }

    /** A wall socket for three phases. */
    public OutletBlock(Properties settings, PlugType type) {
        super(settings, threePhaseWidth(type), threePhaseWidth(type), 4.0);
        this.outlets = 1;
        this.leadLength = 0;
        this.type = type;
        this.supply = null;
        this.sealed = false;
    }

    /** A single wall socket. @param sealed with a lid over the plug, for outdoors */
    protected OutletBlock(Properties settings, double height, double depth, boolean sealed) {
        super(settings, 10.0, height, depth);
        this.outlets = 1;
        this.leadLength = 0;
        this.type = PlugType.SCHUKO;
        this.supply = null;
        this.sealed = sealed;
    }

    public static OutletBlock outdoor(Properties settings) {
        return new OutletBlock(settings, 10.0, 4.0, true);
    }

    @Override
    public boolean isSealed() {
        return sealed;
    }

    /** Pixels an outlet is above the middle. */
    public double rise() {
        return isLead() ? 0.5 : 0.0;
    }

    /** Pixels from the wall to the front the plug lies on. */
    public double front() {
        return type.lines() == 3 || sealed ? 4.0 : isLead() ? 3.04 : 2.0;
    }

    /** @param leadLength blocks of cord of an extension lead; 0 for a wall socket */
    public OutletBlock(Properties settings, int outlets, int leadLength) {
        super(settings, outlets == 1 ? 10.0 : leadLength > 0 ? 14.0 : DOUBLE_WIDTH, leadLength > 0 ? 6.0 : 10.0, leadLength > 0 ? 3.0 : 2.0);
        this.outlets = outlets;
        this.leadLength = leadLength;
        this.type = PlugType.SCHUKO;
        this.supply = null;
        this.sealed = false;
    }

    /** What turns the voltage of the wires into that of the ports; null for a plain socket. */
    @Nullable
    public PowerAdapter.Kind supply() {
        return supply;
    }

    /** At a USB port first the output, then the wires behind it. */
    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        return supply != null ? new int[]{2, 3, 0, 1} : super.probes(state, pos, hit);
    }

    public PlugType type() {
        return type;
    }

    public int outlets() {
        return outlets;
    }

    public int leadLength() {
        return leadLength;
    }

    public boolean isLead() {
        return leadLength > 0;
    }

    @Override
    public List<WireColor> clamps() {
        return type.lines() == 3 ? List.of(WireColor.BROWN, WireColor.BLACK, WireColor.GREY, WireColor.BLUE)
            : supply != null && supply.isFedByDc() ? List.of(WireColor.RED, WireColor.BLACK) : super.clamps();
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        if (isLead()) {
            return -1;
        }
        if (supply != null && supply.isFedByDc()) {
            return core == WireColor.RED ? 0 : core == WireColor.BLACK ? 1 : -1;
        }
        return switch (core) {
            case BROWN -> 0;
            case BLUE, EARTH -> 1;
            case BLACK -> type.lines() == 3 ? 2 : -1;
            case GREY -> type.lines() == 3 ? 3 : -1;
            case RED -> -1;
        };
    }

    /** Offset of an outlet from the middle of the fixture, in blocks to the viewer's right. */
    public double offset(int outlet) {
        return switch (outlets) {
            case 1 -> 0.0;
            case 2 -> (supply != null ? 2.0 : 3.5) * (outlet == 0 ? -1.0 : 1.0) / 16.0;
            default -> 3.0 * (outlet - (outlets - 1) / 2.0) / 16.0;
        };
    }

    /** Half the size of an outlet in the picture. */
    public double radius() {
        return (switch (type) {
            case CEE_32 -> 3.5;
            case CEE_16 -> 2.9;
            case USB -> 1.2;
            default -> isLead() ? 1.45 : 2.1;
        }) / 16.0;
    }

    /** Pixels from side to side of the box behind a three-phase socket. */
    public static double threePhaseWidth(PlugType type) {
        return type == PlugType.CEE_32 ? 11.0 : 9.6;
    }

    /** Half the size of the hole a plug goes into, in blocks. The collar of a three-phase socket stands around it. */
    public double wellRadius() {
        return radius() - (type.lines() == 3 ? 0.7 / 16.0 : 0.0);
    }

    int outletAt(BlockState state, BlockPos pos, Vec3 hit) {
        double across = along(pos, hit, right(state.getValue(FACING)));
        int nearest = 0;
        for (int i = 1; i < outlets; i++) {
            if (Math.abs(across - offset(i)) < Math.abs(across - offset(nearest))) {
                nearest = i;
            }
        }
        return nearest;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OutletBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof OutletBlockEntity socket) {
            Plugs.useOutlet(serverPlayer, socket, outletAt(state, pos, hit.getLocation()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A new extension lead comes with its plug in the player's hand. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (isLead() && level instanceof ServerLevel && placer instanceof ServerPlayer player) {
            Plugs.take(player, pos);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(supply != null ? (supply.isFedByDc() ? "block.voltcraft.socket_usb_dc.hint" : "block.voltcraft.socket_usb.hint") : isLead() ? "block.voltcraft.extension_lead.hint"
            : type.lines() == 3 ? "block.voltcraft.socket_three_phase.hint" : "block.voltcraft.socket.hint", isLead() ? leadLength : (int) type.maxAmps()).withStyle(ChatFormatting.GRAY));
    }
}
