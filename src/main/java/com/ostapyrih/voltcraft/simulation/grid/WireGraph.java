package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.block.wiring.WallGlandBlock;
import com.ostapyrih.voltcraft.simulation.grid.CableConductorAdapter.Path;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.grid.GridManager.Branch;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Turns thin wires, fixtures and cords into branches of the circuit. Unlike whole-block cables they join only where they lead. */
final class WireGraph {
    private final Map<BlockPos, WireHost> hosts;
    /** Sides over which wires lead to a block. */
    private final Map<BlockPos, EnumSet<Direction>> incoming = new HashMap<>();
    /** The same for cables with several cores. */
    private final Map<BlockPos, EnumSet<Direction>> incomingCables = new HashMap<>();
    private final Set<BlockPos> supplied = new HashSet<>();

    WireGraph(Map<BlockPos, WireHost> hosts) {
        this.hosts = hosts;
        for (Map.Entry<BlockPos, WireHost> entry : hosts.entrySet()) {
            for (WireRun run : entry.getValue().runs()) {
                if (Earthing.isEarth(run)) {
                    continue;
                }
                for (WireEnd end : run.ends()) {
                    if (end.reach() == WireEnd.Reach.BLOCK) {
                        incoming.computeIfAbsent(entry.getKey().relative(end.side()), key -> EnumSet.noneOf(Direction.class))
                            .add(end.side().getOpposite());
                        if (run.isCable()) {
                            incomingCables.computeIfAbsent(entry.getKey().relative(end.side()), key -> EnumSet.noneOf(Direction.class))
                                .add(end.side().getOpposite());
                        }
                    }
                }
            }
        }
    }

    boolean hasHost(BlockPos pos) {
        return hosts.containsKey(pos);
    }

    /** Whether a wire in the block space on {@code side} of {@code block} leads to that block. */
    boolean leadsTo(BlockPos block, Direction side) {
        EnumSet<Direction> sides = incoming.get(block);
        return sides != null && sides.contains(side);
    }

    void addBranches(List<Branch> out, Map<BlockPos, ConductorType> cables, BiPredicate<BlockPos, Direction> isOpen,
                     Map<BlockPos, KernelAttachedBlock> blocks, Map<KernelAttachedBlock, BlockPos[]> terminalNodes) {
        for (Map.Entry<BlockPos, WireHost> entry : hosts.entrySet()) {
            BlockPos pos = entry.getKey();
            for (WireRun run : entry.getValue().runs()) {
                if (Earthing.isEarth(run)) {
                    continue;
                }
                for (WireEnd end : run.ends()) {
                    if (end.reach() == WireEnd.Reach.BLOCK) {
                        joinBlock(out, pos, run, end, cables, isOpen, blocks, terminalNodes);
                    } else {
                        joinWire(out, pos, run, end, run.cores(), Path.CIRCUIT);
                    }
                }
            }
            if (entry.getValue() instanceof OutletHost outlets) {
                addCords(out, outlets, blocks, null);
            }
        }
        blocks.forEach((pos, block) -> {
            if (block.outlets() != null && terminalNodes.get(block) != null) {
                addCords(out, block.outlets(), blocks, terminalNodes.get(block));
            }
        });
        Set<BlockPos> wired = new HashSet<>();
        out.forEach(branch -> {
            wired.add(branch.a());
            wired.add(branch.b());
        });
        throughWalls((pos, other, blocksApart) -> {
            for (WireColor core : WireColor.values()) {
                BlockPos a = WireNodes.host(pos, core.ordinal());
                BlockPos b = WireNodes.host(other, core.ordinal());
                if (core != WireColor.EARTH && wired.contains(a) && wired.contains(b)) {
                    out.add(new Branch(a, b, wallOhms(blocksApart), null, a, 1.0));
                }
            }
        });
        hosts.forEach((pos, host) -> {
            for (WireHost.Joint joint : host.joints()) {
                BlockPos a = WireNodes.host(pos, joint.a());
                BlockPos b = WireNodes.host(pos, joint.b());
                if (wired.contains(a) && wired.contains(b)) {
                    out.add(new Branch(a, b, joint.ohms(), null, a, 1.0));
                }
            }
        });
    }

    /** @param terminals nodes of a device with sockets of its own; null for a fixture */
    private void addCords(List<Branch> out, OutletHost outlets, Map<BlockPos, KernelAttachedBlock> blocks, @Nullable BlockPos[] terminals) {
        BlockPos pos = outlets.getBlockPos();
        for (PowerAdapter adapter : outlets.outletBank().adapters()) {
            int outlet = outlets.outletBank().indexOf(adapter);
            if (outlet < 0) {
                continue; // Built into the socket: the clamps are its pins.
            }
            for (int pin = 0; pin < 2; pin++) {
                BlockPos from = pinOf(outlets, outlet, pin, terminals);
                if (from != null) {
                    out.add(new Branch(from, adapter.getTerminalPositions()[pin], PLUG_OHMS, null, from, 1.0));
                }
            }
        }
        for (OutletBank.Cord cord : outlets.outletBank().cords()) {
            boolean present = hosts.containsKey(cord.device()) || blocks.containsKey(cord.device());
            // A device has one plug, whatever two outlets may claim.
            if (!present || !supplied.add(cord.device())) {
                continue;
            }
            ConductorType type = ConductorType.cordOf(cord.type());
            double ohms = type.getBaseResistance() * cord.length();
            if (cord.type().isEarthed()) {
                out.add(new Branch(WireNodes.enclosure(pos), WireNodes.enclosure(cord.device()), ohms, type,
                    WireNodes.cord(pos, cord.outlet()), cord.length(), Path.EARTH));
            }
            PowerAdapter adapter = outlets.outletBank().adapter(cord.outlet());
            for (int pin = 0; pin <= cord.type().lines(); pin++) {
                BlockPos from = adapter != null ? adapter.getTerminalPositions()[2 + pin] : pinOf(outlets, cord.outlet(), pin, terminals);
                if (from != null) {
                    out.add(new Branch(from, WireNodes.host(cord.device(), pin),
                        ohms, type, WireNodes.cord(pos, cord.outlet()), cord.length()));
                }
            }
        }
    }

    @Nullable
    private static BlockPos pinOf(OutletHost outlets, int outlet, int pin, @Nullable BlockPos[] terminals) {
        BlockPos part = outlets.partPin(outlet, pin);
        int node = part == null ? outlets.outletNode(outlet, pin) : -1;
        return part != null ? part : terminals != null ? terminals[node] : WireNodes.host(outlets.getBlockPos(), node);
    }

    /** Earth wires, the earth cores of mains cables, leaking devices and the frames of AC sources. */
    void addEarth(List<Branch> out, Map<BlockPos, ConductorType> cables, BiPredicate<BlockPos, Direction> isOpen,
                  Map<BlockPos, KernelAttachedBlock> blocks, Map<KernelAttachedBlock, BlockPos[]> terminalNodes, EarthFacts facts) {
        for (Map.Entry<BlockPos, WireHost> entry : hosts.entrySet()) {
            BlockPos pos = entry.getKey();
            for (WireRun run : entry.getValue().runs()) {
                if (!Earthing.hasEarthCore(run)) {
                    continue;
                }
                for (WireEnd end : run.ends()) {
                    if (end.reach() == WireEnd.Reach.BLOCK) {
                        earthBlock(out, pos, run, end.side(), cables, isOpen, blocks, facts);
                    } else {
                        joinWire(out, pos, run, end, List.of(WireColor.EARTH), Path.EARTH);
                    }
                }
            }
        }
        throughWalls((pos, other, blocksApart) -> out.add(new Branch(WireNodes.enclosure(pos), WireNodes.enclosure(other),
            wallOhms(blocksApart), null, null, 1.0, Path.EARTH)));
        facts.bonds().forEach((pos, terminal) -> {
            BlockPos[] nodes = terminalNodes.get(blocks.get(pos));
            if (nodes != null && nodes[terminal] != null) {
                out.add(new Branch(WireNodes.enclosure(pos), nodes[terminal], FRAME_OHMS, null, null, 1.0, Path.EARTH));
            }
        });
        facts.leaks().forEach((pos, terminal) -> {
            if (blocks.get(pos) == null) {
                out.add(new Branch(WireNodes.host(pos, terminal), WireNodes.enclosure(pos), ShockHazard.LEAK_OHMS, null, null, 1.0, Path.LEAK));
                return;
            }
            BlockPos[] nodes = terminalNodes.get(blocks.get(pos));
            if (nodes != null && terminal < nodes.length && nodes[terminal] != null) {
                out.add(new Branch(nodes[terminal], WireNodes.enclosure(pos), ShockHazard.LEAK_OHMS, null, null, 1.0, Path.LEAK));
            }
        });
    }

    private interface WallPair {
        void join(BlockPos pos, BlockPos other, int blocksApart);
    }

    /** Both ends of every wire that goes through a wall, once. */
    private void throughWalls(WallPair pair) {
        hosts.forEach((pos, host) -> {
            WireHost other = WallGlandBlock.otherSide(pos, hosts::get);
            if (other != null && GridManager.POS_ORDER.compare(pos, other.getBlockPos()) < 0) {
                pair.join(pos, other.getBlockPos(), pos.distManhattan(other.getBlockPos()));
            }
        });
    }

    /** Thick wires, so that those outside the wall are always the first to burn. */
    private static double wallOhms(int blocks) {
        return ConductorType.HEAVY_COPPER.getBaseResistance() * blocks;
    }

    /** The screw that joins neutral and frame inside a source. */
    private static final double FRAME_OHMS = 0.005;
    /** Two pins in an outlet. */
    private static final double PLUG_OHMS = 0.005;

    private void earthBlock(List<Branch> out, BlockPos pos, WireRun run, Direction side, Map<BlockPos, ConductorType> cables,
                            BiPredicate<BlockPos, Direction> isOpen, Map<BlockPos, KernelAttachedBlock> blocks, EarthFacts facts) {
        BlockPos target = pos.relative(side);
        BlockPos here = WireNodes.run(pos, run, WireColor.EARTH);
        double ohms = run.type().getBaseResistance() / 2.0;
        WireHost fixture = hosts.get(target);
        boolean hasCase = fixture != null ? fixture.fixtureFace() == run.face()
            : blocks.containsKey(target) || facts.switches().contains(target) || facts.rods().containsKey(target) || run.isMains();
        if (hasCase) {
            out.add(new Branch(here, WireNodes.enclosure(target), ohms, run.type(), here, 0.5, Path.EARTH));
        } else if (fixture == null && cables.containsKey(target) && isOpen.test(target, side.getOpposite())) {
            out.add(new Branch(target.immutable(), here, ohms, run.type(), here, 0.5, Path.LEAK));
        }
    }

    private void joinWire(List<Branch> out, BlockPos pos, WireRun run, WireEnd end, List<WireColor> cores, Path path) {
        WireEnd.Partner partner = end.partner(pos, run.face());
        WireHost host = hosts.get(partner.pos());
        WireRun other = host != null ? host.run(partner.face(), run.laneAt(end)) : null;
        if (other == null || !other.goesTo(partner.end())) {
            return;
        }
        for (WireColor core : cores) {
            BlockPos here = WireNodes.run(pos, run, core);
            BlockPos there = WireNodes.run(partner.pos(), other, core);
            if (GridManager.POS_ORDER.compare(here, there) < 0) { // Seen from both sides, laid once.
                boolean weaker = run.type().getMaxAmpacity() <= other.type().getMaxAmpacity();
                out.add(new Branch(here, there, (run.type().getBaseResistance() + other.type().getBaseResistance()) / 2.0,
                    weaker ? run.type() : other.type(), weaker ? here : there, 1.0, path));
            }
        }
    }

    private void joinBlock(List<Branch> out, BlockPos pos, WireRun run, WireEnd end, Map<BlockPos, ConductorType> cables,
                           BiPredicate<BlockPos, Direction> isOpen, Map<BlockPos, KernelAttachedBlock> blocks,
                           Map<KernelAttachedBlock, BlockPos[]> terminalNodes) {
        Direction side = end.side();
        BlockPos target = pos.relative(side);
        Direction from = side.getOpposite();
        WireHost fixture = hosts.get(target);
        KernelAttachedBlock device = blocks.get(target);
        for (WireColor core : run.cores()) {
            BlockPos node = null;
            if (fixture != null) {
                int contact = fixture.fixtureFace() == run.face() ? run.isCable() ? fixture.cableContact(from, incomingCables.get(target), core)
                    : fixture.contact(from, incoming.get(target), clampOf(run, end, core)) : -1;
                node = contact >= 0 ? WireNodes.host(target, contact) : null;
            } else if (device != null) {
                BlockPos[] nodes = terminalNodes.get(device);
                int terminal = nodes != null ? terminalFor(device, pos, run, core) : -1;
                node = terminal >= 0 ? nodes[terminal] : terminal == THROUGH ? WireNodes.neutral(target) : null;
            } else if (run.isReturn(core)) {
                node = WireNodes.neutral(target);
            } else if (cables.containsKey(target) && isOpen.test(target, from)) {
                node = target.immutable();
            }
            if (node != null) {
                BlockPos here = WireNodes.run(pos, run, core);
                out.add(new Branch(here, node, run.type().getBaseResistance() / 2.0, run.type(), here, 0.5));
            }
        }
    }

    /** The core a clamp is meant for, whatever the colour of the wire in it. */
    static WireColor clampOf(WireRun run, WireEnd end, WireColor core) {
        return end.to() >= 0 && !run.isCable() ? WireColor.values()[end.to()] : core;
    }

    private static final int THROUGH = -2;

    /** Terminal of the device for a core of the wire at {@code pos}: -1 for none, {@link #THROUGH} past a breaker. */
    static int terminalFor(KernelAttachedBlock device, BlockPos pos, WireRun run, WireColor core) {
        if (!run.isCable()) {
            return Terminals.forRun(device, pos, run);
        }
        int touched = Arrays.asList(device.getTerminalPositions()).indexOf(pos);
        if (touched < 0) {
            return -1;
        }
        TerminalRole[] roles = device.getTerminalRoles();
        if (roles[touched] == TerminalRole.CONTACT) {
            return run.isReturn(core) ? THROUGH : touched;
        }
        if (!(run.isMains() ? roles[touched].isAc() : roles[touched].isDc())) {
            return -1;
        }
        int first = touched & ~1;
        boolean returnFirst = roles[first].isReturn();
        return first + (run.isReturn(core) == returnFirst ? 0 : 1);
    }
}
