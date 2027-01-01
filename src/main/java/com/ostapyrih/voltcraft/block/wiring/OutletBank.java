package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.item.AdapterItem;
import java.util.Objects;
import com.ostapyrih.voltcraft.item.CordItem;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Knows which device is plugged into which outlet, so the devices of other mods need to store nothing. */
public final class OutletBank {
    /** Blocks between a socket and a device with a cord of its own. */
    public static final int DEVICE_CORD = 3;
    /** Height of the sockets in the front of a device, in blocks. */
    private static final double FRONT_HEIGHT = 10.0 / 16.0;
    private static final double CLICK_RADIUS = 2.6 / 16.0;
    /** How far beside an outlet a click still counts. */
    private static final double CLICK_MARGIN = 0.8 / 16.0;

    /**
     * A cord from an outlet to a device with a plug.
     *
     * @param length in blocks
     * @param type of its plug
     */
    public record Cord(int outlet, BlockPos device, double length, PlugType type) {
    }

    private final BlockEntity owner;
    private final BlockPos[] plugs;
    /** Cord in every outlet; null for an extension lead, which has its own. */
    private final PlugType[] types;
    /** Adapters that sit in the outlets; a cord then goes into the adapter. */
    private final PowerAdapter[] adapters;
    /** Feeds all outlets of a USB socket; null for others. */
    @Nullable
    private final PowerAdapter builtIn;

    public OutletBank(BlockEntity owner, int outlets) {
        this(owner, outlets, null);
    }

    /** @param builtIn the supply inside a USB socket, null for an outlet of the mains */
    public OutletBank(BlockEntity owner, int outlets, @Nullable PowerAdapter.Kind builtIn) {
        this.owner = owner;
        this.plugs = new BlockPos[outlets];
        this.types = new PlugType[outlets];
        this.adapters = new PowerAdapter[outlets];
        this.builtIn = builtIn != null ? PowerAdapter.builtInto(owner.getBlockPos(), builtIn) : null;
    }

    @Nullable
    public PowerAdapter adapter(int outlet) {
        return adapters[outlet];
    }

    @Nullable
    public PowerAdapter builtIn() {
        return builtIn;
    }

    /** All that sit in outlets, and the one inside a USB socket. */
    public List<PowerAdapter> adapters() {
        return Stream.concat(Arrays.stream(adapters), Stream.of(builtIn).filter(Objects::nonNull)).filter(Objects::nonNull).toList();
    }

    /** -1 for the one inside a USB socket. */
    public int indexOf(PowerAdapter adapter) {
        return Arrays.asList(adapters).indexOf(adapter);
    }

    /** What fits into an outlet of {@code host} now: its own plug, or that of the adapter in it. */
    public static PlugType openType(OutletHost host, int outlet) {
        return host.outletBank().adapters[outlet] != null ? host.outletBank().adapters[outlet].kind().plug() : host.outletType(outlet);
    }

    public static boolean takes(BlockGetter level, BlockPos pos, int outlet, PlugType cord) {
        OutletHost host = hostAt(level, pos);
        return host != null && cord.fits(openType(host, outlet));
    }

    void setAdapter(int outlet, @Nullable PowerAdapter.Kind kind) {
        adapters[outlet] = kind != null ? create(outlet, kind) : null;
        changed();
    }

    private PowerAdapter create(int outlet, PowerAdapter.Kind kind) {
        return PowerAdapter.in(owner.getBlockPos(), outlet, kind, () -> wantedVolts(outlet));
    }

    /** Voltage the device on the cord asks a USB-C port for; 0 without one. */
    public double wantedVolts(int outlet) {
        BlockPos device = plugs[outlet];
        return device != null && owner.getLevel() != null && owner.getLevel().isLoaded(device)
            && GridDevices.of(owner.getLevel().getBlockEntity(device)) instanceof DeviceAdapter adapter ? adapter.nominalVolts() : 0.0;
    }

    public int size() {
        return plugs.length;
    }

    /** Position of the device plugged in, or null. */
    @Nullable
    public BlockPos plug(int outlet) {
        return plugs[outlet];
    }

    /** Type of the cord in an outlet, or null when it is free or its device is unknown. */
    @Nullable
    public PlugType type(int outlet) {
        // Worlds from before 0.8 did not store it: then the device came with its cord.
        return plugs[outlet] == null ? null : types[outlet] != null || owner.getLevel() == null ? types[outlet]
            : plugType(owner.getLevel(), plugs[outlet]);
    }

    /** The cord in an outlet as an item; empty for an extension lead. */
    ItemStack cordItem(int outlet) {
        PlugType type = type(outlet);
        return type == null || types[outlet] == null && isLead(owner.getLevel(), plugs[outlet])
            ? ItemStack.EMPTY : new ItemStack(CordItem.of(type));
    }

    /** @param cord type of a crafted cord; null for an extension lead */
    void setPlug(int outlet, @Nullable BlockPos device, @Nullable PlugType cord) {
        plugs[outlet] = device == null ? null : device.immutable();
        types[outlet] = device == null ? null : cord;
        changed();
    }

    private void changed() {
        owner.setChanged();
        if (owner.getLevel() instanceof ServerLevel world) {
            GridManager.get(world).markTopologyDirty();
            world.sendBlockUpdated(owner.getBlockPos(), owner.getBlockState(), owner.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether the block at {@code pos} has a plug. */
    public static boolean hasPlug(BlockGetter level, BlockPos pos) {
        return plugType(level, pos) != null;
    }

    @Nullable
    public static PlugType plugType(BlockGetter level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof OutletBlock outlet) {
            return outlet.isLead() ? PlugType.SCHUKO : null;
        }
        if (level.getBlockState(pos).getBlock() instanceof DcTerminalBlock) {
            return PlugType.DC;
        }
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos));
        return device != null ? device.plugType() : null;
    }

    /** The crafted cords that fit the inlet at {@code pos}; none for an extension lead. */
    public static Set<PlugType> cordsFor(BlockGetter level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof DcTerminalBlock) {
            return DcTerminalBlock.CORDS;
        }
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos));
        return device != null ? device.cordTypes() : Set.of();
    }

    static boolean isLead(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof OutletBlock lead && lead.isLead();
    }

    private static int cordLength(BlockGetter level, BlockPos device) {
        return level.getBlockState(device).getBlock() instanceof OutletBlock lead && lead.isLead() ? lead.leadLength() : DEVICE_CORD;
    }

    /** Whether the cord of the device at {@code device} is long enough. */
    boolean isInReach(BlockPos device) {
        double reach = cordLength(owner.getLevel(), device) + 0.5;
        return owner.getBlockPos().distSqr(device) <= reach * reach;
    }

    /** Whether the device is still there and takes the cord. */
    private boolean holds(int outlet) {
        PlugType plug = type(outlet);
        return plug != null && (types[outlet] == null || cordsFor(owner.getLevel(), plugs[outlet]).contains(plug))
            && (!(owner instanceof OutletHost host) || plug.fits(openType(host, outlet)));
    }

    public List<Cord> cords() {
        List<Cord> out = new ArrayList<>();
        for (int i = 0; i < plugs.length; i++) {
            if (plugs[i] != null && owner.getLevel() != null) {
                PlugType type = type(i);
                // Another device may have taken the place of the one that was plugged in.
                if (!hasPlug(owner.getLevel(), plugs[i]) || holds(i)) {
                    out.add(new Cord(i, plugs[i], cordLength(owner.getLevel(), plugs[i]), type != null ? type : PlugType.SCHUKO));
                }
            }
        }
        return out;
    }

    /** Pulls out plugs whose device is gone. */
    public void checkCords(ServerLevel world) {
        for (int i = 0; i < plugs.length; i++) {
            if (plugs[i] != null && world.isLoaded(plugs[i]) && !holds(i)) {
                Block.popResource(world, owner.getBlockPos(), cordItem(i));
                setPlug(i, null, null);
            }
        }
    }

    /** The block with these outlets is being removed. */
    public static void dropCords(ServerLevel world, BlockPos pos) {
        OutletHost host = hostAt(world, pos);
        for (int i = 0; host != null && i < host.outletBank().size(); i++) {
            Block.popResource(world, pos, host.outletBank().cordItem(i));
            if (host.outletBank().adapter(i) != null) {
                Block.popResource(world, pos, new ItemStack(AdapterItem.of(host.outletBank().adapter(i).kind())));
            }
        }
    }

    @Nullable
    static OutletHost hostAt(BlockGetter level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        KernelAttachedBlock device = GridDevices.of(entity);
        return entity instanceof OutletHost host ? host : device != null ? device.outlets() : null;
    }

    /** An overloaded cord burns through and takes the extension lead with it. */
    public void burn(ServerLevel world, int slot) {
        int outlet = slot - WireNodes.CORD_SLOT;
        if (outlet < 0 || outlet >= plugs.length || plugs[outlet] == null) {
            return;
        }
        BlockPos device = plugs[outlet];
        setPlug(outlet, null, null);
        WireLaying.smoke(world, owner.getBlockPos());
        if (world.isLoaded(device) && world.getBlockState(device).getBlock() instanceof OutletBlock) {
            WireLaying.smoke(world, device);
            world.destroyBlock(device, false);
        }
    }

    public void save(CompoundTag tag) {
        // Clients ignore an empty tag, and would go on drawing the last cord that was pulled out.
        tag.putInt("outlets", plugs.length);
        for (int i = 0; i < plugs.length; i++) {
            if (adapters[i] != null) {
                tag.putString("adapter" + i, adapters[i].kind().name());
            }
            if (plugs[i] != null) {
                tag.put("plug" + i, NbtUtils.writeBlockPos(plugs[i]));
                if (types[i] != null) {
                    tag.putString("cord" + i, types[i].name());
                }
            }
        }
    }

    public void load(CompoundTag tag) {
        for (int i = 0; i < plugs.length; i++) {
            plugs[i] = NbtUtils.readBlockPos(tag, "plug" + i).orElse(null);
            // Kept while it stays, with what it measured.
            String adapter = tag.getString("adapter" + i);
            PowerAdapter.Kind kind = Arrays.stream(PowerAdapter.Kind.values()).filter(k -> k.name().equals(adapter)).findFirst().orElse(null);
            adapters[i] = kind == null ? null : adapters[i] != null && adapters[i].kind() == kind ? adapters[i] : create(i, kind);
            String cord = tag.getString("cord" + i);
            types[i] = Arrays.stream(PlugType.values()).filter(type -> type.name().equals(cord) || type == PlugType.DC && cord.startsWith("DC_")).findFirst().orElse(null);
        }
    }

    // ==================== Sockets in the front of a device ====================

    /** Middle of socket {@code outlet} of {@code count} in a front that looks to {@code facing}. */
    public static Vec3 frontPosition(Direction facing, int outlet, int count) {
        return new Vec3(0.5, FRONT_HEIGHT, 0.5).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5))
            .add(Vec3.atLowerCornerOf(Terminals.right(facing).getNormal()).scale((outlet - (count - 1) / 2.0) * (count == 2 ? 6.0 : 5.0) / 16.0));
    }

    /**
     * A click on the front of a device: true when it was about a plug. An empty socket and empty hands leave the
     * click to the device.
     */
    public static boolean use(BlockGetter level, BlockPos pos, Player player, BlockHitResult hit) {
        int outlet = outletAt(level, pos, hit.getDirection(), hit.getLocation());
        OutletHost host = outlet >= 0 && player instanceof ServerPlayer ? hostAt(level, pos) : null;
        if (host == null || host.outletBank().plug(outlet) == null && host.outletBank().adapter(outlet) == null && !Plugs.isHolding(player)) {
            return false;
        }
        Plugs.useOutlet((ServerPlayer) player, host, outlet);
        return true;
    }

    /** The outlet under the crosshair, or -1. */
    public static int outletAt(BlockGetter level, BlockPos pos, Direction side, Vec3 hit) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof OutletBlock outlet) {
            return outlet.outletAt(state, pos, hit);
        }
        OutletHost host = hostAt(level, pos);
        if (host == null) {
            return -1;
        }
        Vec3 at = hit.subtract(Vec3.atLowerCornerOf(pos));
        int nearest = -1;
        double least = CLICK_RADIUS;
        for (int i = 0; i < host.outletBank().size(); i++) {
            if (side != host.outletSide(i) && !host.isClickedFromAnySide()) {
                continue;
            }
            Vec3 away = at.subtract(host.outletPosition(i));
            double distance = Math.max(Math.abs(away.y), Math.max(Math.abs(away.x), Math.abs(away.z)));
            if (distance <= least && distance <= host.outletRadius(i) + CLICK_MARGIN) {
                nearest = i;
                least = distance;
            }
        }
        return nearest;
    }
}
