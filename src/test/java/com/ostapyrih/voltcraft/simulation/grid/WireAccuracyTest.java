package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Laid wires against textbook formulas: line resistance, sharing, heating and burning. */
class WireAccuracyTest {
    private static final double SOURCE_R = 0.01;

    private record Source(Complex emf) implements ElectricalElement {
        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public int stateCount() {
            return 0;
        }

        @Override
        public void stamp(Complex[][] y, Complex[] in, int[] t, Complex[] v, double[] state, double omega) {
            Stamps.thevenin(y, in, t[0], t[1], new Complex(1.0 / SOURCE_R, 0.0), emf);
        }

        @Override
        public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        }
    }

    /** Source at x=0 and load at x=n+1, both rails n cables long, three blocks apart. */
    private static AdapterTopologyTest.TestBlock[] circuit(GridManager m, int n, ConductorType type,
                                                           double emf, double loadOhm, boolean ac) {
        for (int x = 1; x <= n; x++) {
            m.putCable(new BlockPos(x, 0, 0), type);
            m.putCable(new BlockPos(x, 0, 3), type);
        }
        var source = new AdapterTopologyTest.TestBlock(new BlockPos(0, 0, 0), new Source(new Complex(emf, 0.0)), true, ac,
            new BlockPos(1, 0, 0), new BlockPos(1, 0, 3));
        var load = new AdapterTopologyTest.TestBlock(new BlockPos(n + 1, 0, 0),
            new AdapterTopologyTest.ResistorElement(loadOhm), false, false,
            new BlockPos(n, 0, 0), new BlockPos(n, 0, 3));
        m.putAttachedBlock(source);
        m.putAttachedBlock(load);
        return new AdapterTopologyTest.TestBlock[] {source, load};
    }

    private static double current(GridManager m, AdapterTopologyTest.TestBlock block) {
        IslandContext island = m.getIslandOf(block);
        return island.kernel().terminalCurrents(island.elementIndex().get(block.getBlockPos()))[0].magnitude();
    }

    @Test
    void lineOfAnyLengthHasTheResistanceOfAllItsBlocks() {
        for (boolean ac : new boolean[] {false, true}) {
            for (int n : new int[] {1, 2, 5, 20}) {
                GridManager m = new GridManager();
                var blocks = circuit(m, n, ConductorType.BARE_COPPER, 48.0, 10.0, ac);
                m.tick(null);
                double expected = 48.0 / (10.0 + SOURCE_R + 2 * n * 0.0068);
                assertEquals(expected, current(m, blocks[1]), expected * 1e-6, "n=" + n + " ac=" + ac);
                assertEquals(expected, current(m, blocks[0]), expected * 1e-6, "current in = current out");
            }
        }
    }

    @Test
    void parallelWiresShareCurrentByResistance() {
        GridManager m = new GridManager();
        var blocks = circuit(m, 3, ConductorType.BARE_COPPER, 48.0, 4.0, false);
        // A detour of three blocks beside the middle cable's two links: 4 links against 2.
        for (int x = 1; x <= 3; x++) {
            m.putCable(new BlockPos(x, 1, 0), ConductorType.BARE_COPPER);
        }
        m.removeCable(new BlockPos(2, 1, 0));
        m.putCable(new BlockPos(1, 2, 0), ConductorType.BARE_COPPER);
        m.putCable(new BlockPos(2, 2, 0), ConductorType.BARE_COPPER);
        m.putCable(new BlockPos(3, 2, 0), ConductorType.BARE_COPPER);
        m.tick(null);
        double r = 0.0068;
        double rail = r + 1.0 / (1.0 / (2 * r) + 1.0 / (6 * r));
        double expected = 48.0 / (4.0 + SOURCE_R + rail + 3 * r);
        assertEquals(expected, current(m, blocks[1]), expected * 1e-6);
    }

    @Test
    void everyBlockOfALoadedLineReachesTheSameTemperature() {
        GridManager m = new GridManager();
        circuit(m, 4, ConductorType.BARE_COPPER, 48.0, 48.0 / 25.0, false);
        for (int i = 0; i < 20 * 600; i++) {
            m.tick(null);
        }
        IslandContext island = m.getIslands().get(0);
        // Steady state of I^2 R0 (1 + a dT) = k dT, with the current the hot line really carries.
        double t = Double.NaN;
        for (Conductor c : island.conductors()) {
            Complex dv = island.kernel().getLastSolution()[c.nodeA()].sub(island.kernel().getLastSolution()[c.nodeB()]);
            double amps = dv.magnitude() / c.resistance();
            double i2r = amps * amps * 0.0068;
            double expected = GridConstants.AMBIENT_C + i2r / (0.18 - i2r * 0.00393);
            assertEquals(expected, c.temperature(), 0.05);
            assertTrue(Double.isNaN(t) || Math.abs(t - c.temperature()) < 0.05, "ends as warm as the middle");
            t = c.temperature();
        }
        assertTrue(t > 40.0, "25 A warms bare copper: " + t);
    }

    /** Three 230 V sources 120 degrees apart: 400 V between lines, and a balanced neutral carries nothing. */
    @Test
    void threePhasesShareOneNeutral() {
        for (boolean balanced : new boolean[] {true, false}) {
            GridManager m = new GridManager();
            BlockPos sourceNeutral = new BlockPos(0, 0, 0);
            BlockPos loadNeutral = new BlockPos(1, 0, 0);
            m.putCable(sourceNeutral, ConductorType.BARE_COPPER);
            m.putCable(loadNeutral, ConductorType.BARE_COPPER);
            var loads = new AdapterTopologyTest.TestBlock[3];
            for (int p = 0; p < 3; p++) {
                BlockPos line = new BlockPos(0, 0, 10 * (p + 1));
                m.putCable(line, ConductorType.BARE_COPPER);
                double angle = -2.0 * Math.PI * p / 3.0;
                m.putAttachedBlock(new AdapterTopologyTest.TestBlock(line.above(5),
                    new Source(new Complex(230.0 * Math.cos(angle), 230.0 * Math.sin(angle))), true, true,
                    sourceNeutral, line));
                loads[p] = new AdapterTopologyTest.TestBlock(line.above(9),
                    new AdapterTopologyTest.ResistorElement(balanced || p > 0 ? 23.0 : 46.0), false, false,
                    line, loadNeutral);
                m.putAttachedBlock(loads[p]);
            }
            m.tick(null);
            IslandContext island = m.getIslandOf(loads[0]);
            Complex[] v = island.kernel().getLastSolution();
            Complex a = v[island.nodeIndex().get(new BlockPos(0, 0, 10))];
            Complex b = v[island.nodeIndex().get(new BlockPos(0, 0, 20))];
            assertEquals(230.0 * Math.sqrt(3.0), a.sub(b).magnitude(), 1.0, "line to line");
            double neutral = v[island.nodeIndex().get(sourceNeutral)]
                .sub(v[island.nodeIndex().get(loadNeutral)]).magnitude() / 0.0068;
            assertEquals(balanced ? 0.0 : 5.0, neutral, 0.02, "neutral current");
        }
    }

    /** Three loads of 1 kW over 20 blocks: with a shared neutral three wires carry what needs six in pairs. */
    @Test
    void threeLinesLoseHalfOfWhatThreePairsLose() {
        double[] loss = new double[2];
        for (boolean shared : new boolean[] {true, false}) {
            GridManager m = new GridManager();
            int length = 20;
            var loads = new AdapterTopologyTest.TestBlock[3];
            for (int p = 0; p < 3; p++) {
                BlockPos line = new BlockPos(0, 0, 10 * (p + 1));
                BlockPos neutral = shared ? BlockPos.ZERO : line.above(3);
                for (int x = 0; x < length; x++) {
                    m.putCable(line.east(x), ConductorType.BARE_COPPER);
                    m.putCable(neutral.east(x), ConductorType.BARE_COPPER);
                }
                double angle = -2.0 * Math.PI * p / 3.0;
                m.putAttachedBlock(new AdapterTopologyTest.TestBlock(line.above(5),
                    new Source(Complex.polar(230.0, angle)), true, true, neutral, line));
                loads[p] = new AdapterTopologyTest.TestBlock(line.above(9), new AdapterTopologyTest.ResistorElement(53.0),
                    false, false, line.east(length - 1), neutral.east(length - 1));
                m.putAttachedBlock(loads[p]);
            }
            m.tick(null);
            for (int p = 0; p < 3; p++) {
                IslandContext island = m.getIslandOf(loads[p]);
                Complex[] v = island.kernel().getLastSolution();
                BlockPos line = new BlockPos(0, 0, 10 * (p + 1));
                BlockPos neutral = shared ? BlockPos.ZERO : line.above(3);
                Complex sent = v[island.nodeIndex().get(line)].sub(v[island.nodeIndex().get(neutral)]);
                Complex got = v[island.nodeIndex().get(line.east(length - 1))]
                    .sub(v[island.nodeIndex().get(neutral.east(length - 1))]);
                loss[shared ? 0 : 1] += sent.sub(got).magnitude() * got.magnitude() / 53.0;
            }
        }
        assertEquals(0.5, loss[0] / loss[1], 0.01);
    }

    @Test
    void oneCableBetweenTwoDevicesBurnsOnOverload() {
        GridManager m = new GridManager();
        circuit(m, 1, ConductorType.INSULATED_COPPER, 48.0, 0.5, false);
        for (int i = 0; i < 20 * 300 && m.getPendingBreaks().isEmpty(); i++) {
            m.tick(null);
        }
        assertTrue(m.getPendingBreaks().contains(new BlockPos(1, 0, 0)), "90 A through a 32 A cable");
    }

    @Test
    void theThinnerCableBurnsAtAJoint() {
        GridManager m = new GridManager();
        circuit(m, 4, ConductorType.HEAVY_COPPER, 48.0, 0.6, false);
        m.putCable(new BlockPos(2, 0, 0), ConductorType.INSULATED_COPPER);
        for (int i = 0; i < 20 * 300 && m.getPendingBreaks().isEmpty(); i++) {
            m.tick(null);
        }
        assertEquals(java.util.Set.of(new BlockPos(2, 0, 0)), m.getPendingBreaks());
    }
}
