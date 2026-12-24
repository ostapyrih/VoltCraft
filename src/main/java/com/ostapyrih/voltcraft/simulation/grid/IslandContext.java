package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.electrical.Conductor;
import com.ostapyrih.voltcraft.api.electrical.ElectricalElement;
import com.ostapyrih.voltcraft.api.electrical.GridConstants;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.api.grid.KernelAttachedBlock;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * Structural snapshot of one electrically isolated island.
 *
 * <p>Shape (island contract): {@link #kernel}, {@link #elementIndex}
 * ({@code BlockPos -> int}, keyed by block-entity position, sorted by
 * {@code BlockPos} so indices are deterministic regardless of discovery order),
 * {@link #nodeIndex} ({@code BlockPos -> int}, sorted node positions),
 * {@link #blocks}, {@link #elements}, {@link #terminalIndices} (per-element
 * kernel node indices), {@link #conductors}, {@link #omega}, plus
 * {@link #nodeCount} and the mutable {@link #fallbackActive} flag observed
 * after each tick.</p>
 */
public final class IslandContext {
    private final ElectricalKernel kernel;
    private final Map<BlockPos, Integer> elementIndex;
    private final Map<BlockPos, Integer> nodeIndex;
    private final List<KernelAttachedBlock> blocks;
    private final List<ElectricalElement> elements;
    private final List<int[]> terminalIndices;
    private final List<Conductor> conductors;
    private double omega;
    /** Galvanic component per node: converters couple an island without joining their two sides. */
    private final int[] galvanicComponents;
    private final double[] elementOmega;
    private final Waveform[] elementWaveform;
    private final Map<BlockPos, List<KernelAttachedBlock>> inputCircuits = new java.util.HashMap<>();
    private final Map<BlockPos, List<KernelAttachedBlock>> outputCircuits = new java.util.HashMap<>();
    private final int nodeCount;
    private boolean fallbackActive;
    private ElectricalKernel.KernelSolveResult lastSolveResult;

    public IslandContext(
        ElectricalKernel kernel,
        Map<BlockPos, Integer> elementIndex,
        Map<BlockPos, Integer> nodeIndex,
        List<KernelAttachedBlock> blocks,
        List<ElectricalElement> elements,
        List<int[]> terminalIndices,
        List<Conductor> conductors,
        double omega,
        int nodeCount,
        boolean fallbackActive
    ) {
        this.kernel = kernel;
        this.elementIndex = Collections.unmodifiableMap(elementIndex);
        this.nodeIndex = Collections.unmodifiableMap(nodeIndex);
        this.blocks = Collections.unmodifiableList(blocks);
        this.elements = Collections.unmodifiableList(elements);
        List<int[]> terminalCopy = new java.util.ArrayList<>(terminalIndices.size());
        for (int[] t : terminalIndices) {
            terminalCopy.add(t.clone());
        }
        this.terminalIndices = Collections.unmodifiableList(terminalCopy);
        this.conductors = Collections.unmodifiableList(conductors);
        this.omega = omega;
        this.nodeCount = nodeCount;
        this.galvanicComponents = galvanicComponents(nodeCount, terminalIndices, conductors);
        this.elementOmega = new double[elements.size()];
        this.elementWaveform = new Waveform[elements.size()];
        java.util.Arrays.fill(elementWaveform, Waveform.DC);
        this.fallbackActive = fallbackActive;
    }

    public ElectricalKernel kernel() {
        return kernel;
    }

    public Map<BlockPos, Integer> elementIndex() {
        return elementIndex;
    }

    public Map<BlockPos, Integer> nodeIndex() {
        return nodeIndex;
    }

    public List<KernelAttachedBlock> blocks() {
        return blocks;
    }

    public List<ElectricalElement> elements() {
        return elements;
    }

    public List<int[]> terminalIndices() {
        return terminalIndices;
    }

    public List<Conductor> conductors() {
        return conductors;
    }

    public double omega() {
        return omega;
    }

    /**
     * Re-derives AC/DC from the sources active right now. An element sees the waveform of
     * the galvanic network it draws from, so a battery feeding an inverter stays DC even
     * though the inverter's output, in the same island, is AC. Where several AC sources
     * share a network, the most distorted one sets its shape.
     */
    void refreshOmega() {
        this.omega = GridManager.resolveOmega(blocks);
        this.kernel.setOmega(omega);
        Map<Integer, Waveform> acComponents = new java.util.HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            int[] terminals = terminalIndices.get(i);
            if (terminals.length > 0 && blocks.get(i).isActiveSource() && blocks.get(i).isACSource()) {
                // Four-terminal converters source on their output pair [2..3].
                acComponents.merge(galvanicComponents[terminals[terminals.length >= 4 ? 2 : 0]],
                    blocks.get(i).outputWaveform(), (a, b) -> a.distortion() >= b.distortion() ? a : b);
            }
        }
        for (int i = 0; i < elementOmega.length; i++) {
            int[] terminals = terminalIndices.get(i);
            Waveform ac = terminals.length > 0 ? acComponents.get(galvanicComponents[terminals[0]]) : null;
            elementOmega[i] = ac != null ? GridConstants.AC_OMEGA_RAD_PER_S : 0.0;
            elementWaveform[i] = ac != null ? ac : Waveform.DC;
        }
        this.kernel.setElementOmega(elementOmega);
    }

    /** Input frequency in Hz seen by the block at {@code pos}; 0 for DC or an unknown block. */
    public double inputFrequencyHz(BlockPos pos) {
        Integer index = elementIndex.get(pos);
        return index == null ? 0.0 : elementOmega[index] / (2.0 * Math.PI);
    }

    /** Shape of the voltage feeding the block at {@code pos}; {@link Waveform#DC} for an unknown block. */
    public Waveform inputWaveform(BlockPos pos) {
        Integer index = elementIndex.get(pos);
        return index == null ? Waveform.DC : elementWaveform[index];
    }

    /**
     * Blocks sharing a closed circuit with the input pair (terminals 0 and 1) of the block
     * at {@code pos}, itself included. A device hanging on one wire, or looped only with
     * other such devices, can exchange no power with it and is left out. The topology of an
     * island never changes, so the result is computed once.
     */
    public List<KernelAttachedBlock> blocksInInputCircuit(BlockPos pos) {
        return inputCircuits.computeIfAbsent(pos.immutable(), p -> findCircuit(p, 0));
    }

    /** Same for the output pair (terminals 2 and 3) of a converter. */
    public List<KernelAttachedBlock> blocksInOutputCircuit(BlockPos pos) {
        return outputCircuits.computeIfAbsent(pos.immutable(), p -> findCircuit(p, 2));
    }

    /**
     * Two elements lie on a common loop iff no single net separates them. Nets are the
     * cable-connected node groups; every element port is an edge between two nets.
     */
    private List<KernelAttachedBlock> findCircuit(BlockPos pos, int port) {
        Integer self = elementIndex.get(pos);
        if (self == null || terminalIndices.get(self).length < port + 2) {
            return List.of();
        }
        int[] net = galvanicComponents(nodeCount, List.of(), conductors);
        Map<Integer, List<Integer>> links = new java.util.HashMap<>();
        for (int[] t : terminalIndices) {
            for (int pair = 0; pair + 1 < t.length; pair += 2) {
                links.computeIfAbsent(net[t[pair]], k -> new java.util.ArrayList<>()).add(net[t[pair + 1]]);
                links.computeIfAbsent(net[t[pair + 1]], k -> new java.util.ArrayList<>()).add(net[t[pair]]);
            }
        }
        int inA = net[terminalIndices.get(self)[port]];
        int inB = net[terminalIndices.get(self)[port + 1]];
        boolean[] connected = new boolean[blocks.size()];
        java.util.Arrays.fill(connected, true);
        for (int removed : links.keySet()) {
            java.util.Set<Integer> reached = new java.util.HashSet<>();
            java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
            for (int start : new int[]{inA, inB}) {
                if (start != removed && reached.add(start)) {
                    queue.add(start);
                }
            }
            while (!queue.isEmpty()) {
                for (int next : links.get(queue.poll())) {
                    if (next != removed && reached.add(next)) {
                        queue.add(next);
                    }
                }
            }
            for (int i = 0; i < connected.length; i++) {
                int[] t = terminalIndices.get(i);
                connected[i] &= t.length >= 2 && net[t[0]] != net[t[1]]
                    && (reached.contains(net[t[0]]) || reached.contains(net[t[1]]));
            }
        }
        List<KernelAttachedBlock> out = new java.util.ArrayList<>();
        for (int i = 0; i < connected.length; i++) {
            if (connected[i] || i == self) {
                out.add(blocks.get(i));
            }
        }
        return List.copyOf(out);
    }

    private static int[] galvanicComponents(int nodeCount, List<int[]> terminals, List<Conductor> conductors) {
        int[] parent = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            parent[i] = i;
        }
        for (Conductor conductor : conductors) {
            GridManager.union(parent, conductor.nodeA(), conductor.nodeB());
        }
        for (int[] t : terminals) {
            for (int pair = 0; pair + 1 < t.length; pair += 2) {
                GridManager.union(parent, t[pair], t[pair + 1]);
            }
        }
        for (int i = 0; i < nodeCount; i++) {
            parent[i] = GridManager.find(parent, i);
        }
        return parent;
    }

    /** Temperature of the hottest cable link touching {@code pos}; ambient where there is none. */
    public double cableTemperature(BlockPos pos) {
        double hottest = GridConstants.AMBIENT_C;
        for (Conductor conductor : conductors) {
            if (conductor instanceof CableConductorAdapter cable && cable.temperature() > hottest
                && (pos.equals(cable.posA()) || pos.equals(cable.posB()))) {
                hottest = cable.temperature();
            }
        }
        return hottest;
    }

    public int nodeCount() {
        return nodeCount;
    }

    public boolean fallbackActive() {
        return fallbackActive;
    }

    public void setFallbackActive(boolean fallbackActive) {
        this.fallbackActive = fallbackActive;
    }

    /** Result of the most recent {@code kernel.tick()} on this island; null before the first tick. */
    public ElectricalKernel.KernelSolveResult lastSolveResult() {
        return lastSolveResult;
    }

    public void setLastSolveResult(ElectricalKernel.KernelSolveResult result) {
        this.lastSolveResult = result;
    }
}
