package com.ostapyrih.voltcraft.block.wiring;


import net.minecraft.world.level.Level;
import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.item.CordItem;
import com.ostapyrih.voltcraft.item.AdapterItem;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/** Joining devices and outlets with crafted cords, and moving the plug of an extension lead. */
public final class Plugs {
    private static final String KEY = "voltcraft.plug.";

    /**
     * What a player clicked first. Forgotten on logout.
     *
     * @param outlet of the socket, or -1 for a device
     * @param cord type of the cord in hand; null for the plug of an extension lead
     */
    private record End(GlobalPos at, int outlet, @Nullable PlugType cord) {
    }

    private static final Map<Player, End> HELD = new WeakHashMap<>();

    private Plugs() {
    }

    /** Sneaking with an empty hand pulls the cord, even of a device with a window of its own. */
    public static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            Player player = event.getEntity();
            if (event.getHand() == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()
                && OutletBank.hasPlug(event.getLevel(), event.getPos())) {
                if (player instanceof ServerPlayer serverPlayer) {
                    take(serverPlayer, event.getPos());
                }
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        });
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable(KEY + key, OutletBank.DEVICE_CORD), true);
    }

    /** The round plug fits every adapter, so a wrong voltage is worth a word. */
    private static void sayJoined(Player player, OutletHost socket, int outlet) {
        if (isWrongVoltage(player.level(), socket, outlet)) {
            player.displayClientMessage(Component.translatable(KEY + "wrong_volts", volts(voltsOf(socket, outlet)), volts(socket.outletBank().wantedVolts(outlet))), true);
        } else {
            say(player, "in");
        }
    }

    private static String volts(double volts) {
        return volts == Math.rint(volts) ? Integer.toString((int) volts) : String.format(java.util.Locale.ROOT, "%.1f", volts);
    }

    private static double voltsOf(OutletHost socket, int outlet) {
        PowerAdapter adapter = socket.outletBank().adapter(outlet);
        return adapter != null ? adapter.kind().volts() : PortablePower.CAR_VOLTS;
    }

    /** Whether the round plug in {@code outlet} brings its device a voltage it is not made for. */
    public static boolean isWrongVoltage(Level level, OutletHost socket, int outlet) {
        BlockPos pos = socket.outletBank().plug(outlet);
        return pos != null && socket.outletBank().type(outlet) == PlugType.DC
            && GridDevices.of(level.getBlockEntity(pos)) instanceof DeviceAdapter device && !device.acceptsVolts(voltsOf(socket, outlet));
    }

    /** "This device needs: ..." */
    private static void sayNeeds(Player player, BlockPos device) {
        MutableComponent names = Component.empty();
        Set<PlugType> cords = OutletBank.cordsFor(player.level(), device);
        for (PlugType type : PlugType.values()) {
            if (cords.contains(type)) {
                names.append(names.getSiblings().isEmpty() ? "" : " / ").append(CordItem.of(type).getDescription());
            }
        }
        player.displayClientMessage(Component.translatable(KEY + (cords.isEmpty() ? "own_cord" : "needs"), names), true);
    }

    /** Pulls the cord of the device at {@code pos} and gives it to the player, or puts the plug of an extension lead in their hand. */
    public static void take(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        ItemStack cord = unplug(level, pos);
        if (OutletBank.isLead(level, pos)) {
            HELD.put(player, new End(GlobalPos.of(level.dimension(), pos.immutable()), -1, null));
            say(player, "taken");
        } else if (!cord.isEmpty()) {
            if (!player.hasInfiniteMaterials() || !player.getInventory().contains(cord)) {
                player.getInventory().placeItemBackInInventory(cord);
            }
            say(player, "out");
        } else {
            sayNeeds(player, pos);
        }
    }

    /** Returns the cord that was in; empty for an extension lead. */
    private static ItemStack unplug(ServerLevel level, BlockPos device) {
        ItemStack cord = ItemStack.EMPTY;
        OutletHost host = GridManager.get(level).outletOf(device);
        if (host != null) {
            OutletBank bank = host.outletBank();
            for (int i = 0; i < bank.size(); i++) {
                if (device.equals(bank.plug(i))) {
                    cord = bank.cordItem(i);
                    bank.setPlug(i, null, null);
                    VoltcraftSounds.play(level, host.getBlockPos(), VoltcraftSounds.PLUG_OUT);
                }
            }
        }
        return cord;
    }

    /** Whether the player holds the plug of an extension lead. */
    static boolean isHolding(Player player) {
        End held = HELD.get(player);
        return held != null && held.cord() == null;
    }

    /** A click on an outlet without a cord in hand. */
    static void useOutlet(ServerPlayer player, OutletHost socket, int outlet) {
        ServerLevel level = player.serverLevel();
        BlockPos plugged = socket.outletBank().plug(outlet);
        if (plugged != null) {
            take(player, plugged);
            return;
        }
        if (socket.outletBank().adapter(outlet) != null && !isHolding(player)) {
            player.getInventory().placeItemBackInInventory(new ItemStack(AdapterItem.of(socket.outletBank().adapter(outlet).kind())));
            socket.outletBank().setAdapter(outlet, null);
            VoltcraftSounds.play(level, socket.getBlockPos(), VoltcraftSounds.PLUG_OUT);
            say(player, "adapter_out");
            return;
        }
        End held = isHolding(player) ? HELD.get(player) : null;
        BlockPos lead = held != null && held.at().dimension() == level.dimension() ? held.at().pos() : null;
        String problem = plugIn(level, socket, outlet, lead, null);
        if (problem == null) {
            HELD.remove(player);
        }
        say(player, problem == null ? "in" : problem);
    }

    public static void useAdapter(ServerPlayer player, ItemStack stack, PowerAdapter.Kind kind, BlockPos pos, int outlet) {
        OutletHost socket = OutletBank.hostAt(player.serverLevel(), pos);
        String problem = socket == null ? "none" : putAdapter(player.serverLevel(), socket, outlet, kind);
        if (problem == null) {
            stack.consume(1, player);
        }
        say(player, problem == null ? "adapter_in" : problem);
    }

    /** Returns what is in the way, or null when the adapter sits in the outlet. */
    @Nullable
    public static String putAdapter(ServerLevel level, OutletHost socket, int outlet, PowerAdapter.Kind kind) {
        if (socket.outletBank().plug(outlet) != null || socket.outletBank().adapter(outlet) != null) {
            return "occupied";
        }
        if (!PlugType.EURO.fits(socket.outletType(outlet))) {
            return "wrong_adapter";
        }
        socket.outletBank().setAdapter(outlet, kind);
        VoltcraftSounds.play(level, socket.getBlockPos(), VoltcraftSounds.PLUG_IN);
        return null;
    }

    /** A click with a cord on an outlet, or on a device when {@code outlet} is -1. The second end plugs it in. */
    public static void useCord(ServerPlayer player, ItemStack stack, PlugType cord, BlockPos pos, int outlet) {
        ServerLevel level = player.serverLevel();
        if (outlet >= 0) {
            OutletHost socket = OutletBank.hostAt(level, pos);
            String problem = socket.outletBank().plug(outlet) != null ? "occupied"
                : !cord.fits(OutletBank.openType(socket, outlet)) ? "wrong_socket" : null;
            if (problem != null) {
                say(player, problem);
                return;
            }
        } else if (!OutletBank.cordsFor(level, pos).contains(cord)) {
            sayNeeds(player, pos);
            return;
        } else if (GridManager.get(level).outletOf(pos) != null) {
            say(player, "has_cord");
            return;
        }
        End first = HELD.get(player);
        if (first != null && first.cord() == cord && first.outlet() >= 0 != outlet >= 0 && first.at().dimension() == level.dimension()) {
            BlockPos socketPos = outlet >= 0 ? pos : first.at().pos();
            OutletHost socket = level.isLoaded(socketPos) ? OutletBank.hostAt(level, socketPos) : null;
            String problem = socket == null ? "none"
                : plugIn(level, socket, Math.max(outlet, first.outlet()), outlet >= 0 ? first.at().pos() : pos, cord);
            if (problem == null) {
                HELD.remove(player);
                stack.consume(1, player);
                sayJoined(player, socket, Math.max(outlet, first.outlet()));
                return;
            }
            if (!problem.equals("none")) {
                say(player, problem);
                return;
            }
        }
        HELD.put(player, new End(GlobalPos.of(level.dimension(), pos.immutable()), outlet, cord));
        say(player, outlet >= 0 ? "socket_first" : "device_first");
    }

    /**
     * Returns what is in the way, or null when the plug is in.
     *
     * @param cord type of a crafted cord; null for the plug of an extension lead
     */
    @Nullable
    public static String plugIn(ServerLevel level, OutletHost socket, int outlet, @Nullable BlockPos device, @Nullable PlugType cord) {
        if (device == null || !level.isLoaded(device)
            || (cord == null ? !OutletBank.isLead(level, device) : !OutletBank.hasPlug(level, device))) {
            return "none";
        }
        if (cord != null && !OutletBank.cordsFor(level, device).contains(cord)) {
            return "wrong_cord";
        }
        if (device.equals(socket.getBlockPos())) {
            return "itself";
        }
        if (outlet >= socket.outletBank().size()) {
            return "none";
        }
        if (socket.outletBank().plug(outlet) != null) {
            return "occupied";
        }
        if (!(cord != null ? cord : PlugType.SCHUKO).fits(OutletBank.openType(socket, outlet))) {
            return "wrong_socket";
        }
        if (!socket.outletBank().isInReach(device)) {
            return "too_far";
        }
        Block.popResource(level, device, unplug(level, device));
        socket.outletBank().setPlug(outlet, device, cord);
        VoltcraftSounds.play(level, socket.getBlockPos(), VoltcraftSounds.PLUG_IN);
        return null;
    }
}
