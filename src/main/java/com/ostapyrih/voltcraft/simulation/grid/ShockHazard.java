package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.Set;
import java.util.LinkedHashSet;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.item.tool.WireStripperItem;
import com.ostapyrih.voltcraft.item.tool.InstrumentItem;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Electric shocks: a body between a bare conductor or a live case and the ground, or between two conductors.
 * A circuit that nothing ties to the ground gives no shock to who touches one side of it only.
 */
public final class ShockHazard {
    public static final ResourceKey<DamageType> ELECTRIC_SHOCK = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "electric_shock"));
    /** Touch voltage limits of IEC 60364: 50 V on dry skin, 25 V on wet skin. */
    private static final double DRY_LIMIT_V = 50.0;
    private static final double WET_LIMIT_V = 25.0;
    private static final double GLOVES_LIMIT_V = 1000.0;
    private static final double VOLTS_PER_DAMAGE = 25.0;
    /** A residual-current breaker ends the shock within 30 ms: painful, not deadly. */
    private static final float SHORT_SHOCK_DAMAGE = 1.0F;
    /** Insulation bridged by water. */
    static final double LEAK_OHMS = 1000.0;
    /** Hand to hand or hand to foot. */
    private static final double BODY_OHMS = 1000.0;
    /** Opens on every shock that can be felt. */
    private static final double PERSONAL_LIMIT_A = 0.03;
    private static final int LEAK_INTERVAL_TICKS = 20;
    private static final int WATER_REACH = 4;
    private static final int WATER_INTERVAL_TICKS = 20;
    /** One charge of the gloves per half second of contact, the time between two hits. */
    private static final int GLOVE_WEAR_TICKS = 10;

    private ShockHazard() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof LivingEntity living && living.level() instanceof ServerLevel world
                && (world.getGameTime() + living.getId()) % WATER_INTERVAL_TICKS == 0 && living.isInWater()) {
                swim(world, living);
            }
        });
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                handle(event.getEntity(), event.getPos());
                touchWire(event.getEntity(), event.getPos(), event.getHitVec().getLocation());
            }
        });
        bus.addListener(PlayerInteractEvent.LeftClickBlock.class, event -> {
            if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
                handle(event.getEntity(), event.getPos());
            }
        });
        bus.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel world && world.getGameTime() % LEAK_INTERVAL_TICKS == 0) {
                senseLeaks(world);
            }
        });
    }

    private static boolean isInsulatedTool(ItemStack stack) {
        return stack.getItem() instanceof InstrumentItem || stack.getItem() instanceof WireStripperItem;
    }

    private static void touchWire(Player player, BlockPos pos, Vec3 hit) {
        if (player.level() instanceof ServerLevel world && world.getBlockEntity(pos) instanceof WiringBlockEntity wiring) {
            WireRun run = wiring.runAt(hit);
            if (run != null && touchLooseEnd(world, pos, run, player)) {
                player.displayClientMessage(Component.translatable("voltcraft.shock.loose_end").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    /** The probes of instruments and the handles of pliers are insulated. */
    private static void handle(Player player, BlockPos pos) {
        if (player.level() instanceof ServerLevel world && !isInsulatedTool(player.getMainHandItem())
            && touchCase(world, pos, player)) {
            player.displayClientMessage(Component.translatable("voltcraft.shock.case").withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * A wet device leaks from its live parts to its metal case.
     *
     * @param volts between the case and the ground; NaN where nothing ties the circuit to the ground
     * @param leakAmps what flows off through the protective earth
     * @param node the live terminal it comes from
     */
    public record CaseFault(double volts, double leakAmps, BlockPos node) {
    }

    /** Null while the device at {@code pos} is dry. */
    @Nullable
    public static CaseFault caseFault(ServerLevel world, BlockPos pos) {
        GridManager grid = GridManager.get(world);
        BlockPos shell = WireNodes.enclosure(pos);
        IslandContext island = grid.earthFacts().leaks().containsKey(pos) ? grid.getIslandAt(shell) : null;
        for (CableConductorAdapter leak : island != null ? leaks(island) : List.<CableConductorAdapter>of()) {
            if (leak.posB().equals(shell)) {
                return new CaseFault(island.voltsToSoil(leak.nodeB()), island.kernel().conductorCurrent(leak).magnitude(), leak.posA());
            }
        }
        return null;
    }

    /** Places where current leaves the circuits of an island. */
    private static List<CableConductorAdapter> leaks(IslandContext island) {
        List<CableConductorAdapter> out = new ArrayList<>();
        for (Conductor conductor : island.conductors()) {
            if (conductor instanceof CableConductorAdapter cable && cable.path() == CableConductorAdapter.Path.LEAK) {
                out.add(cable);
            }
        }
        return out;
    }

    /** Voltage on the case of the block at {@code pos}, also one brought there by the earth wire from another device. */
    private static double caseVolts(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(WireNodes.enclosure(pos));
        double volts = island != null ? island.voltsToSoil(island.nodeIndex().get(WireNodes.enclosure(pos))) : 0.0;
        return Double.isNaN(volts) ? 0.0 : volts;
    }

    /** A body touches the case of the device at {@code pos}. True when the current went through it. */
    public static boolean touchCase(ServerLevel world, BlockPos pos, LivingEntity living) {
        GridManager grid = GridManager.get(world);
        double volts = caseVolts(grid, pos);
        boolean wet = living.isInWater();
        return volts >= (wet ? WET_LIMIT_V : DRY_LIMIT_V) && (wet || !glovesHold(world, living, volts))
            && shock(world, breakersBehindCase(grid, pos), living, volts);
    }

    /** Residual-current breakers that feed whatever makes the case at {@code pos} live. */
    private static List<Protection> breakersBehindCase(GridManager grid, BlockPos pos) {
        Set<Protection> out = new LinkedHashSet<>();
        for (CableConductorAdapter leak : leaks(grid.getIslandAt(WireNodes.enclosure(pos)))) {
            out.addAll(residualBreakersFeeding(grid, leak.posA()));
        }
        return List.copyOf(out);
    }

    /** With a way to the ground or back to the neutral a residual-current breaker opens before anybody touches the device. */
    private static void senseLeaks(ServerLevel world) {
        GridManager grid = GridManager.get(world);
        for (IslandContext island : List.copyOf(grid.getIslands())) {
            if (island.blocks().stream().noneMatch(ProtectiveDevice.class::isInstance)) {
                continue;
            }
            // A device sees all that is missing behind it, so many small leaks open it as well as a big one.
            Map<Protection, Double> missing = new HashMap<>();
            List<List<Protection>> feeding = new ArrayList<>();
            for (CableConductorAdapter leak : leaks(island)) {
                double amps = island.kernel().conductorCurrent(leak).magnitude();
                List<Protection> devices = Protection.residualFeeding(island, leak.nodeA());
                devices.forEach(device -> missing.merge(device, amps, Double::sum));
                feeding.add(devices);
            }
            Set<Protection> opening = new LinkedHashSet<>();
            for (List<Protection> devices : feeding) {
                opening.addAll(Protection.mostSensitive(devices.stream().filter(device -> missing.get(device) >= device.limit()).toList()));
            }
            opening.forEach(device -> device.trip(world));
        }
    }

    /** A body touches the conductor at {@code cable}. True when the current went through it. */
    public static boolean touch(ServerLevel world, BlockPos cable, LivingEntity living) {
        GridManager grid = GridManager.get(world);
        double volts = voltsToEarth(grid, cable);
        boolean toGround = volts > 0.0;
        for (BlockPos other : BlockPos.betweenClosed(BlockPos.containing(living.getBoundingBox().inflate(0.05).getMinPosition()),
            BlockPos.containing(living.getBoundingBox().inflate(0.05).getMaxPosition()))) {
            if (isBare(world.getBlockState(other))) {
                double between = voltsBetween(grid, cable, other);
                toGround &= between <= volts;
                volts = Math.max(volts, between);
            }
        }
        boolean wet = living.isInWater();
        if (volts < (wet ? WET_LIMIT_V : DRY_LIMIT_V) || !wet && glovesHold(world, living, volts)) {
            return false;
        }
        // What goes from one conductor to the other is not missing in the circuit.
        return shock(world, toGround ? residualBreakersFeeding(grid, cable) : List.of(), living, volts);
    }

    /** A body touches the bare end of a wire that leads nowhere. Who lays wires holds them by the insulation. */
    public static boolean touchLooseEnd(ServerLevel world, BlockPos pos, WireRun run, LivingEntity living) {
        if (!run.hasLooseEnd() || living.getMainHandItem().getItem() instanceof WireItem || isInsulatedTool(living.getMainHandItem())) {
            return false;
        }
        GridManager grid = GridManager.get(world);
        List<BlockPos> cores = run.cores().stream().map(core -> WireNodes.run(pos, run, core)).toList();
        double volts = 0.0;
        BlockPos toGround = null;
        for (BlockPos core : cores) {
            double here = voltsToEarth(grid, core);
            if (here > volts) {
                volts = here;
                toGround = core;
            }
        }
        for (BlockPos core : cores) {
            double between = voltsBetween(grid, cores.getFirst(), core);
            if (between > volts) {
                volts = between;
                toGround = null;
            }
        }
        boolean wet = living.isInWater();
        return volts >= (wet ? WET_LIMIT_V : DRY_LIMIT_V) && (wet || !glovesHold(world, living, volts))
            && shock(world, toGround != null ? residualBreakersFeeding(grid, toGround) : List.of(), living, volts);
    }

    private static boolean isBare(BlockState state) {
        return state.getBlock() instanceof CableBlock cable && !cable.getConductorType().isInsulated();
    }

    /** Looks through the water around a swimmer for the bare conductor or live case that is felt most. */
    private static void swim(ServerLevel world, LivingEntity living) {
        GridManager grid = GridManager.get(world);
        if (grid.getIslands().isEmpty()) {
            return;
        }
        Map<BlockPos, Integer> distance = new HashMap<>();
        Map<BlockPos, Integer> bare = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = living.blockPosition();
        distance.put(start, 0);
        queue.add(start);
        List<Protection> breakers = List.of();
        double felt = WET_LIMIT_V;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            int steps = distance.get(pos);
            BlockState state = world.getBlockState(pos);
            if (isBare(state)) {
                double volts = voltsToEarth(grid, pos) / (1 + steps);
                if (volts >= felt) {
                    felt = volts;
                    breakers = residualBreakersFeeding(grid, pos);
                }
                for (Map.Entry<BlockPos, Integer> other : bare.entrySet()) {
                    // Between two conductors the body lies in the field of both.
                    double between = voltsBetween(grid, pos, other.getKey()) / (1.0 + (steps + other.getValue()) / 2.0);
                    if (between > felt) {
                        felt = between;
                        breakers = List.of();
                    }
                }
                bare.put(pos, steps);
            } else if (state.hasBlockEntity()) {
                double volts = caseVolts(grid, pos) / (1 + steps);
                if (volts >= felt) {
                    felt = volts;
                    breakers = breakersBehindCase(grid, pos);
                }
            }
            // Dry blocks beside the water are looked at, but lead no further.
            if (steps >= WATER_REACH || !state.getFluidState().is(FluidTags.WATER)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (world.isLoaded(next) && distance.putIfAbsent(next, steps + 1) == null) {
                    queue.add(next);
                }
            }
        }
        if (felt > WET_LIMIT_V) {
            shock(world, breakers, living, felt);
        }
    }

    private static boolean shock(ServerLevel world, List<Protection> tripping, LivingEntity living, double volts) {
        if (living.isSpectator()) {
            return false;
        }
        List<Protection> opening = Protection.mostSensitive(tripping.stream()
            .filter(device -> device.limit() <= PERSONAL_LIMIT_A || volts / BODY_OHMS >= device.limit()).toList());
        opening.forEach(device -> device.trip(world));
        VoltcraftSounds.play(world, living.blockPosition(), VoltcraftSounds.ELECTRIC_SHOCK);
        living.hurt(world.damageSources().source(ELECTRIC_SHOCK),
            opening.isEmpty() ? (float) Math.max(1.0, volts / VOLTS_PER_DAMAGE) : SHORT_SHOCK_DAMAGE);
        return true;
    }

    private static boolean glovesHold(ServerLevel world, LivingEntity living, double volts) {
        if (volts > GLOVES_LIMIT_V) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = living.getItemInHand(hand);
            if (stack.is(VoltcraftItems.ELECTRICIAN_GLOVES)) {
                if (world.getGameTime() % GLOVE_WEAR_TICKS == 0) {
                    stack.hurtAndBreak(1, living, LivingEntity.getSlotForHand(hand));
                }
                return true;
            }
        }
        return false;
    }

    /** RMS voltage between {@code pos} and the ground; 0 in a circuit without a source or without a tie to the ground. */
    static double voltsToEarth(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(pos);
        double volts = island != null ? island.voltsToSoil(island.nodeIndex().get(pos)) : 0.0;
        // A piece cut off by an open breaker floats: whatever the solver finds there drives no current.
        return volts >= WET_LIMIT_V && reachesSource(island, island.nodeIndex().get(pos)) ? volts : 0.0;
    }

    private static double voltsBetween(GridManager grid, BlockPos a, BlockPos b) {
        IslandContext island = grid.getIslandAt(a);
        if (a.equals(b) || island == null || !island.nodeIndex().containsKey(b)) {
            return 0.0;
        }
        double volts = island.voltsBetween(island.nodeIndex().get(a), island.nodeIndex().get(b));
        return volts >= WET_LIMIT_V && reachesSource(island, island.nodeIndex().get(a))
            && reachesSource(island, island.nodeIndex().get(b)) ? volts : 0.0;
    }

    private static List<Protection> residualBreakersFeeding(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(pos);
        return Protection.residualFeeding(island, island.nodeIndex().get(pos));
    }

    private static boolean reachesSource(IslandContext island, int start) {
        return isFed(island, start, null, 0);
    }

    /** Whether current gets from a source to {@code start} without the given pair of contacts. */
    public static boolean isFed(IslandContext island, int start, @Nullable KernelAttachedBlock without, int pair) {
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < island.nodeCount(); i++) {
            links.add(new ArrayList<>());
        }
        island.circuitConductors().forEach(cable -> CircuitProbe.link(links, cable.nodeA(), cable.nodeB()));
        boolean[] fed = new boolean[island.nodeCount()];
        for (int i = 0; i < island.blocks().size(); i++) {
            KernelAttachedBlock block = island.blocks().get(i);
            int[] nodes = island.terminalIndices().get(i);
            if (block.isSeriesDevice()) {
                for (int k = 0; k + 1 < nodes.length; k += 2) {
                    if ((block != without || k / 2 != pair) && !block.isPairOpen(k)) {
                        CircuitProbe.link(links, nodes[k], nodes[k + 1]);
                    }
                }
            } else if (block.isTransformer()) {
                int first = block.bondedTerminal() - 1;
                boolean live = island.voltsBetween(nodes[first], nodes[first + 1]) > 1.0;
                fed[nodes[first]] |= live;
                fed[nodes[first + 1]] |= live;
            } else if (block.isActiveSource()) {
                for (int k = Math.max(0, block.outputTerminal()); k < nodes.length; k++) {
                    fed[nodes[k]] = true;
                }
            }
        }
        boolean[] reached = new boolean[island.nodeCount()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        reached[start] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            int node = queue.poll();
            if (fed[node]) {
                return true;
            }
            for (int next : links.get(node)) {
                if (!reached[next]) {
                    reached[next] = true;
                    queue.add(next);
                }
            }
        }
        return false;
    }
}
