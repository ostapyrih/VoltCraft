package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.grid.GridManager.Branch;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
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
                        joinBlock(out, pos, run, end.side(), cables, isOpen, blocks, terminalNodes);
                    } else {
                        joinWire(out, pos, run, end);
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
        for (OutletBank.Cord cord : outlets.outletBank().cords()) {
            boolean present = hosts.containsKey(cord.device()) || blocks.containsKey(cord.device());
            // A device has one plug, whatever two outlets may claim.
            if (!present || !supplied.add(cord.device())) {
                continue;
            }
            for (int pin = 0; pin < 2; pin++) {
                int node = outlets.outletNode(cord.outlet(), pin);
                BlockPos from = terminals != null ? terminals[node] : WireNodes.host(pos, node);
                if (from != null) {
                    out.add(new Branch(from, WireNodes.host(cord.device(), pin),
                        ConductorType.CORD.getBaseResistance() * cord.length(), ConductorType.CORD,
                        WireNodes.cord(pos, cord.outlet()), cord.length()));
                }
            }
        }
    }

    private void joinWire(List<Branch> out, BlockPos pos, WireRun run, WireEnd end) {
        WireEnd.Partner partner = end.partner(pos, run.face());
        WireHost host = hosts.get(partner.pos());
        WireRun other = host != null ? host.run(partner.face(), run.lane()) : null;
        if (other == null || !other.goesTo(partner.end())) {
            return;
        }
        for (WireColor core : run.cores()) {
            BlockPos here = WireNodes.run(pos, run, core);
            BlockPos there = WireNodes.run(partner.pos(), other, core);
            if (GridManager.POS_ORDER.compare(here, there) < 0) { // Seen from both sides, laid once.
                boolean weaker = run.type().getMaxAmpacity() <= other.type().getMaxAmpacity();
                out.add(new Branch(here, there, (run.type().getBaseResistance() + other.type().getBaseResistance()) / 2.0,
                    weaker ? run.type() : other.type(), weaker ? here : there, 1.0));
            }
        }
    }

    private void joinBlock(List<Branch> out, BlockPos pos, WireRun run, Direction side, Map<BlockPos, ConductorType> cables,
                           BiPredicate<BlockPos, Direction> isOpen, Map<BlockPos, KernelAttachedBlock> blocks,
                           Map<KernelAttachedBlock, BlockPos[]> terminalNodes) {
        BlockPos target = pos.relative(side);
        Direction from = side.getOpposite();
        WireHost fixture = hosts.get(target);
        KernelAttachedBlock device = blocks.get(target);
        for (WireColor core : run.cores()) {
            BlockPos node = null;
            if (fixture != null) {
                int contact = fixture.fixtureFace() == run.face() ? fixture.contact(from, incoming.get(target), core) : -1;
                node = contact >= 0 ? WireNodes.host(target, contact) : null;
            } else if (device != null) {
                BlockPos[] nodes = terminalNodes.get(device);
                int terminal = nodes != null ? terminalFor(device, pos, run, core) : -1;
                node = terminal >= 0 ? nodes[terminal] : terminal == THROUGH ? WireNodes.neutral(target) : null;
            } else if (run.isMains() && core == WireColor.BLUE) {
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

    private static final int THROUGH = -2;

    /** Terminal of the device for a core of the wire at {@code pos}: -1 for none, {@link #THROUGH} past a breaker. */
    static int terminalFor(KernelAttachedBlock device, BlockPos pos, WireRun run, WireColor core) {
        if (!run.isMains()) {
            return Terminals.forWire(device, pos, core);
        }
        int touched = Arrays.asList(device.getTerminalPositions()).indexOf(pos);
        if (touched < 0) {
            return -1;
        }
        TerminalRole[] roles = device.getTerminalRoles();
        if (roles[touched] == TerminalRole.CONTACT) {
            return core == WireColor.BLUE ? THROUGH : touched;
        }
        if (!roles[touched].isAc()) {
            return -1;
        }
        int first = touched & ~1;
        boolean returnFirst = roles[first].isReturn();
        return first + ((core == WireColor.BLUE) == returnFirst ? 0 : 1);
    }
}
