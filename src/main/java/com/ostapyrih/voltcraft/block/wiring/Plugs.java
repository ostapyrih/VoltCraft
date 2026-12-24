package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/** Taking the plug of a device and putting it into an outlet. */
public final class Plugs {
    private static final String KEY = "voltcraft.plug.";
    /** Device whose plug a player holds. Forgotten on logout, like a plug that was put down. */
    private static final Map<Player, GlobalPos> HELD = new WeakHashMap<>();

    private Plugs() {
    }

    /** Sneaking with an empty hand takes the plug, even of a device with a window of its own. */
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
        player.displayClientMessage(Component.translatable(KEY + key), true);
    }

    /** Pulls the plug of the device at {@code pos} if it is in, and hands it to the player. */
    public static void take(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        unplug(level, pos);
        HELD.put(player, GlobalPos.of(level.dimension(), pos.immutable()));
        say(player, "taken");
    }

    private static void unplug(ServerLevel level, BlockPos device) {
        OutletHost host = GridManager.get(level).outletOf(device);
        if (host != null) {
            OutletBank bank = host.outletBank();
            for (int i = 0; i < bank.size(); i++) {
                if (device.equals(bank.plug(i))) {
                    bank.setPlug(i, null);
                    click(level, host.getBlockPos(), 0.8F);
                }
            }
        }
    }

    static boolean isHolding(Player player) {
        return HELD.containsKey(player);
    }

    private static void click(ServerLevel level, BlockPos pos, float pitch) {
        level.playSound(null, pos, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, pitch);
    }

    static void useOutlet(ServerPlayer player, OutletHost socket, int outlet) {
        ServerLevel level = player.serverLevel();
        BlockPos plugged = socket.outletBank().plug(outlet);
        if (plugged != null) {
            take(player, plugged);
            return;
        }
        GlobalPos held = HELD.get(player);
        BlockPos device = held != null && held.dimension() == level.dimension() ? held.pos() : null;
        String problem = plugIn(level, socket, outlet, device);
        if (problem == null) {
            HELD.remove(player);
        }
        say(player, problem == null ? "in" : problem);
    }

    /** Returns what is in the way, or null when the plug is in. */
    @Nullable
    public static String plugIn(ServerLevel level, OutletHost socket, int outlet, @Nullable BlockPos device) {
        if (device == null || !level.isLoaded(device) || !OutletBank.hasPlug(level, device)) {
            return "none";
        }
        if (device.equals(socket.getBlockPos())) {
            return "itself";
        }
        if (!socket.outletBank().isInReach(device)) {
            return "too_far";
        }
        unplug(level, device);
        socket.outletBank().setPlug(outlet, device);
        click(level, socket.getBlockPos(), 1.2F);
        return null;
    }
}
