package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.electrical.Complex;
import com.ostapyrih.voltcraft.api.electrical.Conductor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The part of a cable network that decides its voltages: device terminals and joints.
 *
 * <p>A node where exactly two conductors meet and no device is connected only passes current
 * on, so a run of such nodes is one resistor for the solver, and a dead-end branch carries
 * nothing at all. Both are left out of the matrix and their voltages are filled in afterwards
 * with {@link #expand}, exactly, because the current through a run is the same everywhere.
 * Every conductor keeps its own resistance, temperature and melting point.</p>
 *
 * <p>The shape depends on topology only; {@link #runResistances} is read again for every
 * solve, since resistance follows temperature.</p>
 */
final class ReducedNetwork {
    /** Conductors in series from reduced node {@code a} to {@code b}, passing full nodes {@code inner}. */
    private record Run(int a, int b, int[] conductors, int[] inner) {
    }

    private final List<Conductor> conductors;
    private final int fullCount;
    /** Full index of every reduced node. */
    private final int[] kept;
    /** Reduced index of every full node, or -1. */
    private final int[] reducedIndex;
    private final List<Run> runs = new ArrayList<>();
    /** Dead-end nodes as {@code {node, neighbour}}; the neighbour is resolved before the node. */
    private final List<int[]> deadEnds = new ArrayList<>();

    ReducedNetwork(int nodeCount, List<Conductor> conductors, List<int[]> terminals) {
        this.fullCount = nodeCount;
        this.conductors = conductors;
        List<List<Integer>> touching = new ArrayList<>(nodeCount);
        int[] net = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            touching.add(new ArrayList<>());
            net[i] = i;
        }
        for (int c = 0; c < conductors.size(); c++) {
            Conductor conductor = conductors.get(c);
            touching.get(conductor.nodeA()).add(c);
            touching.get(conductor.nodeB()).add(c);
            GridManager.union(net, conductor.nodeA(), conductor.nodeB());
        }
        boolean[] keep = new boolean[nodeCount];
        for (int[] t : terminals) {
            for (int node : t) {
                keep[node] = true;
            }
        }
        // The lowest node of a cable net can become the 0 V reference and must stay.
        for (int i = 0; i < nodeCount; i++) {
            keep[GridManager.find(net, i)] = true;
        }

        boolean[] used = new boolean[conductors.size()];
        int[] degree = new int[nodeCount];
        Deque<Integer> leaves = new ArrayDeque<>();
        for (int i = 0; i < nodeCount; i++) {
            degree[i] = touching.get(i).size();
            if (degree[i] == 1 && !keep[i]) {
                leaves.add(i);
            }
        }
        while (!leaves.isEmpty()) {
            int leaf = leaves.poll();
            int c = nextUnused(touching.get(leaf), used);
            if (c < 0) {
                continue;
            }
            used[c] = true;
            int other = otherEnd(c, leaf);
            deadEnds.add(new int[]{leaf, other});
            degree[leaf] = 0;
            if (--degree[other] == 1 && !keep[other]) {
                leaves.add(other);
            }
        }
        for (int i = 0; i < nodeCount; i++) {
            keep[i] |= degree[i] > 2;
        }

        this.reducedIndex = new int[nodeCount];
        Arrays.fill(reducedIndex, -1);
        int count = 0;
        for (int i = 0; i < nodeCount; i++) {
            if (keep[i]) {
                reducedIndex[i] = count++;
            }
        }
        this.kept = new int[count];
        for (int i = 0; i < nodeCount; i++) {
            if (reducedIndex[i] >= 0) {
                kept[reducedIndex[i]] = i;
            }
        }
        for (int start : kept) {
            for (int first : touching.get(start)) {
                if (used[first]) {
                    continue;
                }
                List<Integer> path = new ArrayList<>();
                List<Integer> inner = new ArrayList<>();
                int c = first;
                int node = start;
                while (true) {
                    used[c] = true;
                    path.add(c);
                    node = otherEnd(c, node);
                    if (keep[node]) {
                        break;
                    }
                    inner.add(node);
                    c = nextUnused(touching.get(node), used);
                }
                runs.add(new Run(reducedIndex[start], reducedIndex[node], toArray(path), toArray(inner)));
            }
        }
    }

    private int otherEnd(int conductor, int node) {
        Conductor c = conductors.get(conductor);
        return c.nodeA() == node ? c.nodeB() : c.nodeA();
    }

    private static int nextUnused(List<Integer> candidates, boolean[] used) {
        for (int c : candidates) {
            if (!used[c]) {
                return c;
            }
        }
        return -1;
    }

    private static int[] toArray(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    int nodeCount() {
        return kept.length;
    }

    int runCount() {
        return runs.size();
    }

    int runStart(int run) {
        return runs.get(run).a();
    }

    int runEnd(int run) {
        return runs.get(run).b();
    }

    /** Reduced indices of the given full nodes, all of which must have been kept. */
    int[] map(int[] fullNodes) {
        int[] out = new int[fullNodes.length];
        for (int k = 0; k < out.length; k++) {
            out[k] = reducedIndex[fullNodes[k]];
        }
        return out;
    }

    int reducedIndex(int fullNode) {
        return reducedIndex[fullNode];
    }

    double[] runResistances() {
        double[] out = new double[runs.size()];
        for (int k = 0; k < out.length; k++) {
            for (int c : runs.get(k).conductors()) {
                out[k] += resistance(c);
            }
        }
        return out;
    }

    private double resistance(int conductor) {
        return Math.max(conductors.get(conductor).resistance(), ElectricalKernel.MIN_CONDUCTOR_R_OHM);
    }

    Complex[] reduce(Complex[] full) {
        Complex[] out = new Complex[kept.length];
        for (int k = 0; k < out.length; k++) {
            out[k] = full[kept[k]];
        }
        return out;
    }

    /** Voltages of all nodes from those of the kept ones. */
    Complex[] expand(Complex[] reduced) {
        Complex[] full = new Complex[fullCount];
        for (int k = 0; k < kept.length; k++) {
            full[kept[k]] = reduced[k];
        }
        double[] totals = runResistances();
        for (int k = 0; k < runs.size(); k++) {
            Run run = runs.get(k);
            Complex start = reduced[run.a()];
            Complex drop = reduced[run.b()].sub(start);
            double passed = 0.0;
            for (int s = 0; s < run.inner().length; s++) {
                passed += resistance(run.conductors()[s]);
                full[run.inner()[s]] = start.add(drop.mul(new Complex(passed / totals[k], 0.0)));
            }
        }
        for (int k = deadEnds.size() - 1; k >= 0; k--) {
            full[deadEnds.get(k)[0]] = full[deadEnds.get(k)[1]];
        }
        return full;
    }
}
