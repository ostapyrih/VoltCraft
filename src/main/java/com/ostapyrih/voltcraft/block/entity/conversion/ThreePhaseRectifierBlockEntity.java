package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.ElectricalPort;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.conversion.RectifierType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Works without a bulk capacitor: the six half waves overlap, so its output is their mean, not their peak. */
public class ThreePhaseRectifierBlockEntity extends ElectricalBlockEntity implements RippleFilter {
    private static final double LINE_VOLTS = 230.0;
    private static final double MAX_AMPS = 32.0;
    /** Mean of six pulses against the RMS voltage between lines. */
    public static final double SIX_PULSE_MEAN = 3.0 * Math.sqrt(2.0) / Math.PI;
    /** The same with only two lines left. */
    private static final double TWO_PULSE_MEAN = 2.0 * Math.sqrt(2.0) / Math.PI;
    /** From the peak down to where the next line takes over, 30 degrees later. */
    private static final double SIX_PULSE_SWING = (1.0 - Math.cos(Math.PI / 6.0)) * Math.PI / 3.0;
    private static final double IDLE_WATTS = 2.0;

    public ThreePhaseRectifierBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.THREE_PHASE_RECTIFIER_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.resistive(LINE_VOLTS, this::inputDemand).range(0.0, 1.15 * LINE_VOLTS)
            .threePhase(RelativeSide.BACK, RelativeSide.LEFT, RelativeSide.RIGHT, RelativeSide.BOTTOM));
        device.output(OutputSpec.dc(this::openVolts, () -> MAX_AMPS)
            .terminals(RelativeSide.FRONT, RelativeSide.TOP));
    }

    private ElectricalPort input() {
        return getElectricalDevice().input();
    }

    public boolean missesLine() {
        return input().phaseOrder() == PhaseOrder.NONE;
    }

    private double openVolts() {
        if (input().status() == PortStatus.SURGE) {
            return 0.0;
        }
        double live = input().lines().stream().mapToDouble(PortReading::volts).filter(volts -> volts > 1.0).average().orElse(0.0);
        long count = input().lines().stream().filter(line -> line.volts() > 1.0).count();
        if (count < 2) {
            return 0.0;
        }
        double mean = missesLine() ? TWO_PULSE_MEAN : SIX_PULSE_MEAN;
        return Math.max(0.0, Math.sqrt(3.0) * live * mean - RectifierType.BRIDGE.getForwardVoltageDrop());
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        PortReading out = getElectricalDevice().output().reading();
        int pulses = missesLine() ? 2 : 6;
        return RippleFilter.pulses(out.amps(), pulses * input().reading().frequencyHz(), out.volts(), farads, ohms,
            missesLine() ? Math.PI / 2.0 : SIX_PULSE_SWING);
    }

    /** What the output took, as the rating of a resistor on a 230 V supply. */
    private double inputDemand() {
        PortReading out = getElectricalDevice().output().reading();
        double squares = input().lines().stream().mapToDouble(line -> line.volts() * line.volts()).sum();
        if (squares < 100.0) {
            return IDLE_WATTS;
        }
        double watts = IDLE_WATTS + (out.watts() > 0.0 ? out.watts() / RectifierType.BRIDGE.calculateEfficiency(out.volts()) : 0.0);
        return watts * 3.0 * LINE_VOLTS * LINE_VOLTS / squares;
    }
}
