package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeGeneratorElement;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeLoadElement;
import com.ostapyrih.voltcraft.simulation.electrical.GeneratorElement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Straight cable runs are one resistor for the solver, and nobody outside can tell. */
class ReducedNetworkTest {
    /** Connected to a node without drawing anything: forces the solver to keep it. */
    private static final class Tap implements ElectricalElement {
        @Override
        public int terminalCount() {
            return 1;
        }

        @Override
        public int stateCount() {
            return 0;
        }

        @Override
        public void stamp(Complex[][] y, Complex[] in, int[] t, Complex[] v, double[] state, double omega) {
        }

        @Override
        public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        }
    }

    private static AdapterTopologyTest.TestBlock source(BlockPos pos, double volts, boolean ac, BlockPos minus, BlockPos plus) {
        return new AdapterTopologyTest.TestBlock(pos,
            new CreativeGeneratorElement(() -> true, () -> volts, () -> 0.05, new double[2]), true, ac, minus, plus);
    }

    private static AdapterTopologyTest.TestBlock load(BlockPos pos, double ohms, BlockPos a, BlockPos b) {
        return new AdapterTopologyTest.TestBlock(pos, new AdapterTopologyTest.ResistorElement(ohms), false, false, a, b);
    }

    /** Two random tangles of cable (loops, dead ends, joints of two gauges) with a source and three loads between them. */
    private static GridManager tangle(long seed, boolean everyNodeKept) {
        Random random = new Random(seed);
        GridManager m = new GridManager();
        List<List<BlockPos>> nets = new ArrayList<>();
        for (int net = 0; net < 2; net++) {
            List<BlockPos> cells = new ArrayList<>();
            BlockPos at = new BlockPos(0, 20 * net, 0);
            for (int i = 0; i < 60; i++) {
                cells.add(at);
                m.putCable(at, random.nextInt(4) == 0 ? ConductorType.ALUMINUM_TRANSMISSION : ConductorType.BARE_COPPER);
                BlockPos from = random.nextInt(8) == 0 ? cells.get(random.nextInt(cells.size())) : at;
                at = switch (random.nextInt(3)) {
                    case 0 -> from.east();
                    case 1 -> from.south();
                    default -> random.nextBoolean() ? from.east() : from.north();
                };
            }
            nets.add(cells);
        }
        m.putAttachedBlock(source(new BlockPos(-9, 0, 0), 48.0, false, nets.get(0).get(0), nets.get(1).get(0)));
        for (int i = 0; i < 3; i++) {
            m.putAttachedBlock(load(new BlockPos(-9, 0, 9 + i), 5.0 + i, nets.get(0).get(20 * i + 15), nets.get(1).get(20 * i + 9)));
        }
        if (everyNodeKept) {
            int k = 0;
            for (BlockPos pos : m.getKnownCablePositions()) {
                m.putAttachedBlock(new AdapterTopologyTest.TestBlock(new BlockPos(500, 0, 2 * k++), new Tap(), false, false, pos));
            }
        }
        return m;
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    void voltagesCurrentsAndHeatMatchTheFullSolution(long seed) {
        GridManager merged = tangle(seed, false);
        GridManager full = tangle(seed, true);
        for (int i = 0; i < 40; i++) {
            merged.tick(null);
            full.tick(null);
        }
        assertTrue(merged.getIslands().get(0).lastSolveResult().converged());
        for (BlockPos pos : merged.getKnownCablePositions()) {
            PointReading a = merged.readingAt(pos);
            PointReading b = full.readingAt(pos);
            assertEquals(b.voltage().re, a.voltage().re, 48.0 * 1e-6, "voltage at " + pos);
            assertEquals(b.currentAmps(), a.currentAmps(), 1e-3, "current at " + pos);
            assertEquals(b.temperatureC(), a.temperatureC(), 1e-3, "temperature at " + pos);
        }
    }

    @Test
    void lengthOfALineDoesNotEnlargeTheMatrix() {
        int[] steps = new int[2];
        for (int run = 0; run < 2; run++) {
            int n = run == 0 ? 5 : 200;
            GridManager m = new GridManager();
            for (int x = 1; x <= n; x++) {
                m.putCable(new BlockPos(x, 0, 0), ConductorType.BARE_COPPER);
                m.putCable(new BlockPos(x, 0, 5), ConductorType.BARE_COPPER);
            }
            m.putAttachedBlock(source(new BlockPos(0, 0, 0), 230.0, false, new BlockPos(1, 0, 0), new BlockPos(1, 0, 5)));
            m.putAttachedBlock(load(new BlockPos(n + 1, 0, 0), 50.0, new BlockPos(n, 0, 0), new BlockPos(n, 0, 5)));
            m.tick(null);
            var result = m.getIslands().get(0).lastSolveResult();
            assertTrue(result.converged());
            steps[run] = result.linearEliminationSteps() / result.newtonIterations();
        }
        assertTrue(steps[1] <= steps[0] + 5, steps[0] + " row updates for 10 cables, " + steps[1] + " for 400");
    }

    @Test
    void ringWithoutDevicesStaysAtRest() {
        GridManager m = new GridManager();
        for (BlockPos pos : List.of(BlockPos.ZERO, BlockPos.ZERO.east(), BlockPos.ZERO.south(), BlockPos.ZERO.east().south())) {
            m.putCable(pos, ConductorType.BARE_COPPER);
        }
        m.tick(null);
        assertTrue(m.getIslands().get(0).lastSolveResult().converged());
        assertEquals(0.0, m.readingAt(BlockPos.ZERO.east().south()).voltage().magnitude(), 0.0);
        assertEquals(0.0, m.readingAt(BlockPos.ZERO).currentAmps(), 0.0);
    }

    @Test
    void onlyTheThinCableInsideARunBurns() {
        GridManager m = new GridManager();
        for (int x = 1; x <= 9; x++) {
            m.putCable(new BlockPos(x, 0, 0), x == 5 ? ConductorType.INSULATED_COPPER : ConductorType.HEAVY_COPPER);
            m.putCable(new BlockPos(x, 0, 5), ConductorType.HEAVY_COPPER);
        }
        m.putAttachedBlock(source(new BlockPos(0, 0, 0), 48.0, false, new BlockPos(1, 0, 0), new BlockPos(1, 0, 5)));
        m.putAttachedBlock(load(new BlockPos(10, 0, 0), 0.5, new BlockPos(9, 0, 0), new BlockPos(9, 0, 5)));
        for (int i = 0; i < 20_000 && m.getPendingBreaks().isEmpty(); i++) {
            m.tick(null);
        }
        assertEquals(java.util.Set.of(new BlockPos(5, 0, 0)), m.getPendingBreaks());
    }

    @Test
    void readingGivesWhatAMeterShows() {
        GridManager m = new GridManager();
        BlockPos minus = new BlockPos(1, 0, 0);
        BlockPos plus = new BlockPos(1, 0, 5);
        BlockPos lonely = new BlockPos(1, 0, 40);
        for (BlockPos pos : List.of(minus, plus, lonely)) {
            m.putCable(pos, ConductorType.BARE_COPPER);
        }
        assertNull(m.readingAt(minus), "nothing is known before the first solve");
        m.putAttachedBlock(source(new BlockPos(0, 0, 0), 230.0, true, minus, plus));
        m.putAttachedBlock(load(new BlockPos(2, 0, 0), 23.0, minus, plus));
        m.tick(null);
        PointReading a = m.readingAt(minus);
        PointReading b = m.readingAt(plus);
        double amps = 230.0 / (23.0 + 0.05 + 2 * 0.0068);
        assertEquals(amps, a.currentAmps(), 1e-3);
        assertEquals(amps * (23.0 + 0.0068), a.voltsTo(b), 1e-3);
        assertEquals(50.0, a.frequencyHz(), 0.0);
        assertEquals(20.0, a.temperatureC(), 0.1);
        assertEquals(0.0, a.voltsTo(m.readingAt(lonely)), 0.0, "separate circuits have no voltage between them");
        assertNull(m.readingAt(new BlockPos(9, 9, 9)));
    }

    @Test
    void eachNetworkRunsAtTheFrequencyOfItsSource() {
        GridManager m = new GridManager();
        for (int i = 0; i < 2; i++) {
            double hz = i == 0 ? 50.0 : 60.0;
            BlockPos minus = new BlockPos(1, 0, 100 * i);
            BlockPos plus = new BlockPos(1, 0, 100 * i + 5);
            m.putCable(minus, ConductorType.BARE_COPPER);
            m.putCable(plus, ConductorType.BARE_COPPER);
            var element = new CreativeGeneratorElement(() -> true, () -> 230.0, () -> 0.05, new double[2]);
            BlockPos pos = new BlockPos(0, 0, 100 * i);
            m.putAttachedBlock(new com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock() {
                @Override
                public ElectricalElement getElement() {
                    return element;
                }

                @Override
                public BlockPos[] getTerminalPositions() {
                    return new BlockPos[]{minus, plus};
                }

                @Override
                public double[] getStateArray() {
                    return new double[0];
                }

                @Override
                public void setStateArray(double[] state) {
                }

                @Override
                public BlockPos getBlockPos() {
                    return pos;
                }

                @Override
                public void tickElectrical(net.minecraft.server.level.ServerLevel world) {
                }

                @Override
                public boolean isActiveSource() {
                    return true;
                }

                @Override
                public boolean isACSource() {
                    return true;
                }

                @Override
                public double outputFrequencyHz() {
                    return hz;
                }

                @Override
                public double outputPhaseRadians() {
                    return Math.PI / 2.0;
                }
            });
            m.putAttachedBlock(load(new BlockPos(2, 0, 100 * i), 23.0, minus, plus));
            m.tick(null);
            assertEquals(hz, m.readingAt(plus).frequencyHz(), 1e-9);
            Complex across = m.readingAt(plus).voltage().sub(m.readingAt(minus).voltage());
            assertEquals(Math.PI / 2.0, across.phase(), 1e-9, "the source's own phase reaches the wires");
        }
    }

    /** At any phase angle the sources deliver, limit and report the same as at zero. */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 1.0, 2.0 * Math.PI / 3.0, Math.PI, -2.0})
    void telemetryDoesNotDependOnThePhase(double phase) {
        double[] creative = new double[2];
        double[] limited = new double[2];
        double[] fuel = new double[2];
        double[] converter = new double[ConverterElement.TELE_LEN];
        double[] loadTele = new double[2];
        List<ElectricalElement> sources = List.of(
            new CreativeGeneratorElement(() -> true, () -> 230.0, () -> 0.1, creative),
            new CreativeGeneratorElement(() -> true, () -> 230.0, () -> 0.1, () -> 4.0, limited),
            new GeneratorElement(() -> true, fuel));
        double[][] tele = {creative, limited, fuel};
        for (int i = 0; i < sources.size(); i++) {
            ElectricalKernel k = new ElectricalKernel();
            k.setNodeCount(2);
            var load = new CreativeLoadElement(() -> CreativeLoadElement.MODE_RESISTANCE, () -> 46.0, () -> true, () -> 230.0, loadTele);
            k.setElements(List.of(sources.get(i), load), List.of(new int[]{0, 1}, new int[]{0, 1}));
            sources.get(i).setOutputPhase(phase);
            assertTrue(k.tick().converged());
            double amps = i == 0 ? 230.0 / 46.1 : i == 1 ? 4.0
                : PortableGeneratorBlockEntity.OUTPUT_VOLTAGE_RMS / (46.0 + GeneratorElement.INTERNAL_RESISTANCE_OHM);
            double volts = amps * 46.0;
            assertEquals(i == 2 ? amps : volts, tele[i][0], 0.02);
            assertEquals(i == 2 ? amps * volts : amps, tele[i][1], i == 2 ? 0.5 : 0.02);
            assertEquals(volts, loadTele[0], 0.02);
            assertEquals(amps, loadTele[1], 0.02);
        }
        ElectricalKernel k = new ElectricalKernel();
        k.setNodeCount(4);
        var transformer = new ConverterElement(() -> false, () -> 100.0, () -> 24.0, () -> 230.0, converter);
        k.setElements(List.of(sources.get(0), transformer, new AdapterTopologyTest.ResistorElement(6.0)),
            List.of(new int[]{0, 1}, new int[]{1, 0, 2, 3}, new int[]{2, 3}));
        transformer.setOutputPhase(phase);
        assertTrue(k.tick().converged());
        assertEquals(230.0, converter[ConverterElement.TELE_V_IN], 0.2);
        assertEquals(24.0 * 6.0 / (6.0 + ConverterElement.SOURCE_R_OHM), converter[ConverterElement.TELE_V_OUT], 1e-6);
        assertEquals(Math.cos(phase), Math.cos(transformer.inputPhaseRadians()), 1e-6);
        assertEquals(Math.sin(phase), Math.sin(transformer.inputPhaseRadians()), 1e-6);
    }

    @Test
    void cablesCoolTowardsTheAirAroundThem() {
        GridManager m = new GridManager();
        m.setAmbient(pos -> pos.getX() < 50 ? -10.0 : 40.0);
        BlockPos cold = BlockPos.ZERO;
        BlockPos hot = new BlockPos(100, 0, 0);
        for (BlockPos pos : List.of(cold, cold.east(), hot, hot.east())) {
            m.putCable(pos, ConductorType.BARE_COPPER);
        }
        m.tick(null);
        assertEquals(-10.0, m.readingAt(cold).temperatureC(), 1e-9);
        assertEquals(40.0, m.readingAt(hot).temperatureC(), 1e-9);
        Conductor cable = m.getIslandAt(hot).conductors().get(0);
        assertEquals(0.0068 * (1.0 + 0.00393 * 20.0), cable.resistance(), 1e-9, "resistance is quoted at 20 C");
        cable.setTemperature(90.0);
        for (int i = 0; i < 20 * 600; i++) {
            m.tick(null);
        }
        assertEquals(40.0, cable.temperature(), 0.5);
    }

    @Test
    void biomesMapToRealTemperatures() {
        assertEquals(20.0, AmbientTemperature.fromBiome(0.8, 64), 1e-9);
        assertEquals(0.0, AmbientTemperature.fromBiome(0.15, 64), 1e-9);
        assertEquals(40.0, AmbientTemperature.fromBiome(2.0, 64), 1e-9);
        assertEquals(-26.0, AmbientTemperature.fromBiome(-0.7, 64), 0.5);
    }

    @Test
    void heightHourAndCoverMoveTheTemperature() {
        assertEquals(0.0, AmbientTemperature.fromBiome(0.25, 160), 1e-9, "taiga snow line of the game");
        assertEquals(1.0, AmbientTemperature.dayWave(9000), 1e-9);
        assertEquals(-1.0, AmbientTemperature.dayWave(24000L * 7 + 21000), 1e-9);
        assertEquals(1.0, AmbientTemperature.swingShare(-3), 1e-9);
        assertEquals(0.5, AmbientTemperature.swingShare(4), 1e-9);
        assertEquals(0.0, AmbientTemperature.swingShare(40), 1e-9);
    }

    @Test
    void theHourReachesCablesWithoutARebuild() {
        GridManager m = new GridManager();
        m.putCable(BlockPos.ZERO, ConductorType.BARE_COPPER);
        m.putCable(BlockPos.ZERO.east(), ConductorType.BARE_COPPER);
        m.tick(null);
        IslandContext island = m.getIslandAt(BlockPos.ZERO);
        island.setAir(pos -> new AmbientTemperature.Air(40.0, 10.0), 0.0);
        island.updateAir(-1.0);
        assertEquals(30.0, island.conductors().get(0).ambient(), 1e-9);
        island.updateAir(1.0);
        assertEquals(50.0, island.conductors().get(0).ambient(), 1e-9);
    }

    /** AC source with a frequency relay that stays open once tripped. */
    private static final class RelaySource implements com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock {
        private final BlockPos pos;
        private final BlockPos[] terminals;
        private final double hz;
        private boolean open;
        private final ElectricalElement element =
            new CreativeGeneratorElement(() -> !this.open, () -> 230.0, () -> 1.0, new double[2]);

        RelaySource(BlockPos pos, double hz, BlockPos minus, BlockPos plus) {
            this.pos = pos;
            this.hz = hz;
            this.terminals = new BlockPos[]{minus, plus};
        }

        @Override
        public ElectricalElement getElement() {
            return element;
        }

        @Override
        public BlockPos[] getTerminalPositions() {
            return terminals;
        }

        @Override
        public double[] getStateArray() {
            return new double[0];
        }

        @Override
        public void setStateArray(double[] state) {
        }

        @Override
        public BlockPos getBlockPos() {
            return pos;
        }

        @Override
        public void tickElectrical(net.minecraft.server.level.ServerLevel world) {
        }

        @Override
        public boolean isActiveSource() {
            return !open;
        }

        @Override
        public boolean isACSource() {
            return true;
        }

        @Override
        public double outputFrequencyHz() {
            return hz;
        }

        @Override
        public void onFrequencyClash() {
            open = true;
        }
    }

    /** Sources at x = 0 and 10 between a shared neutral and either one live wire or one each. */
    private static RelaySource[] twoSources(double hzA, double hzB, boolean sharedLive) {
        GridManager m = new GridManager();
        for (int x = 0; x <= 12; x++) {
            m.putCable(new BlockPos(x, 0, 0), ConductorType.HEAVY_COPPER);
            if (sharedLive || x != 6) {
                m.putCable(new BlockPos(x, 0, 2), ConductorType.HEAVY_COPPER);
            }
        }
        RelaySource a = new RelaySource(new BlockPos(0, 0, 1), hzA, new BlockPos(0, 0, 0), new BlockPos(0, 0, 2));
        RelaySource b = new RelaySource(new BlockPos(10, 0, 1), hzB, new BlockPos(10, 0, 0), new BlockPos(10, 0, 2));
        m.putAttachedBlock(a);
        m.putAttachedBlock(b);
        m.putAttachedBlock(load(new BlockPos(2, 0, 1), 46.0, new BlockPos(2, 0, 0), new BlockPos(2, 0, 2)));
        m.putAttachedBlock(load(new BlockPos(12, 0, 1), 46.0, new BlockPos(12, 0, 0), new BlockPos(12, 0, 2)));
        for (int i = 0; i < 3; i++) {
            m.tick(null);
        }
        assertTrue(!a.open && !b.open, "a relay does not react to a passing disturbance");
        for (int i = 0; i < 10; i++) {
            m.tick(null);
        }
        return new RelaySource[]{a, b};
    }

    @Test
    void sourcesOfDifferentFrequencyDisconnect() {
        RelaySource[] clash = twoSources(50.0, 60.0, true);
        assertTrue(clash[0].open && clash[1].open);
        RelaySource[] equal = twoSources(50.0, 50.0, true);
        assertTrue(!equal[0].open && !equal[1].open);
        RelaySource[] neutralOnly = twoSources(50.0, 60.0, false);
        assertTrue(!neutralOnly[0].open && !neutralOnly[1].open, "one common wire is no loop");
    }

    @Test
    void cableWearSurvivesSavingAndLeavesWithTheCable() {
        GridManager m = new GridManager();
        BlockPos worn = BlockPos.ZERO;
        m.putCable(worn, ConductorType.BARE_COPPER);
        m.putCable(worn.east(), ConductorType.BARE_COPPER);
        m.setCableWear(worn, 0.25);
        GridManager loaded = GridManager.fromSaveData(m.toSaveData());
        assertEquals(0.25, loaded.getCableWear(worn), 0.0);
        assertEquals(0.0, loaded.getCableWear(worn.east()), 0.0);
        loaded.removeCable(worn);
        loaded.putCable(worn, ConductorType.BARE_COPPER);
        assertEquals(0.0, loaded.getCableWear(worn), 0.0, "a new cable is not worn");
    }
}
