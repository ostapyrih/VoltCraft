package com.ostapyrih.voltcraft.block.entity.generation;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.api.data.ElectricalState;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.api.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.generation.MPPTLogic;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MPPT solar charge controller (Perturb &amp; Observe) with multi-stage battery charging.
 * Snaps to 12/24/48 V banks with mismatch protection; load is limited to upstream
 * solar availability. Reuses the shared converter 4-terminal kernel pattern.
 */
public class ChargeControllerBlockEntity extends AbstractPowerConverterBlockEntity {

    // --- Fixed converter ratings ---
    private static final double DEFAULT_BANK_VOLTAGE = 24.0;
    private static final double MIN_INPUT_VOLTAGE = 15.0; // Minimum input to start MPPT tracking
    private static final double MAX_INPUT_VOLTAGE = 150.0; // 150V Max PV open-circuit rating
    private static final double MAX_OUTPUT_CURRENT_A = 60.0; // 60A charge controller rating
    private static final double EFFICIENCY = 0.98; // 98% MPPT synchronous buck efficiency
    private static final int TRIP_GRACE_TICKS = 40;
    private static final double DEAD_RAIL_VOLTAGE = 1.0;
    /** Share of the array a controller may add per tick beyond its equal split. */
    private static final double SURPLUS_CLAIM_STEP = 0.05;
    /**
     * Charge-controller output series resistance: the shared soft value.
     * Kept deliberately soft: with a near-zero stamp every millivolt of
     * lagged staging error becomes tens of amps, and post-reconnect restrikes
     * hit kiloamps; the soft stamp keeps transients to tens of amps (safe for
     * wires) and gives the current hug volts of authority. Exact terminal
     * voltage comes from the compensation below, not from stiffness.
     */
    private static final double CHARGER_SOURCE_R_OHM = ConverterElement.SOURCE_R_OHM;
    /**
     * Terminal-side wiring headroom (volts) added to the stage target once
     * output current exceeds a trickle. The stage machine regulates chemistry
     * voltage, but the battery sits behind game-scale wiring: without
     * headroom the drops eat the charge margin on a nearly-full bank. Gated
     * on current so a resting full bank still sees pure absorption (no
     * overcharge push), ramping in over 0-5 A.
     */
    private static final double WIRING_HEADROOM_V = 0.3;
    /** Output current over which the full headroom applies. */
    private static final double WIRING_HEADROOM_FULL_A = 5.0;
    /**
     * Lagged cable-compensation gain (ohms): the staged target additionally
     * rides up with previously delivered current. Loop gain
     * ({@code R_COMP / R_src < 1}) is a contraction by construction, so it
     * converges geometrically instead of hunting. Capped.
     */
    private static final double CABLE_COMP_R_OHM = 0.03;
    /** Ceiling for the compensation term above the headroom-adjusted target. */
    private static final double CABLE_COMP_MAX_V = 0.8;

    // --- Battery bank classification (12V / 24V / 48V) ---
    private static final double BANK_12V_MAX = 15.0;
    private static final double BANK_24V_MAX = 30.0;

    // --- Live terminal-voltage sanity ranges per bank (isBatteryVoltageMismatch) ---
    private static final double SAFE_12V_MIN = 8.0;
    private static final double SAFE_12V_MAX = 17.0;
    /** Above a full 12 V bank (14.4 V), below an empty 10S LTO pack (15 V). */
    private static final double SAFE_24V_MIN = 14.8;
    private static final double SAFE_24V_MAX = 34.0;
    private static final double SAFE_48V_MIN = 34.0;
    private static final double SAFE_48V_MAX = 68.0;

    // --- Storage nominal-voltage mismatch thresholds (isBatteryStorageMismatch) ---
    private static final double STORAGE_NOMINAL_12V_LIMIT = 18.0;
    private static final double STORAGE_NOMINAL_24V_LIMIT = 36.0;

    private final MPPTLogic mpptLogic = new MPPTLogic();

    /**
     * Battery-mismatch trip debounce: a transient sag through the mismatch
     * window (cable churn, brownout hiccup) must ride through; only a
     * sustained mismatch (genuinely wrong bank) latches the trip. Transient.
     */
    private static final int MISMATCH_TRIP_TICKS = 20;
    private int mismatchTicks = 0;

    public ChargeControllerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.CHARGE_CONTROLLER_BLOCK_ENTITY, pos, state);
        this.targetOutputVoltage = DEFAULT_BANK_VOLTAGE;
        mpptLogic.setBatteryBankVoltage(DEFAULT_BANK_VOLTAGE);
    }

    public MPPTLogic getMpptLogic() {
        return mpptLogic;
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return frequencyHz <= 0.001; // DC only from solar panels
    }

    @Override
    public double getOutputFrequency() {
        return 0.0; // DC output to battery
    }

    @Override
    public boolean isOutputConfigurable() {
        return true;
    }

    @Override
    public int getTypeKind() {
        return ConverterScreenHandler.TYPE_CHARGE_CONTROLLER;
    }

    @Override
    public double getEfficiency() {
        return EFFICIENCY;
    }

    @Override
    public double getMinInputVoltage() {
        return MIN_INPUT_VOLTAGE;
    }

    @Override
    public double getMaxInputVoltage() {
        return MAX_INPUT_VOLTAGE;
    }

    @Override
    public double getMaxOutputCurrent() {
        return MAX_OUTPUT_CURRENT_A;
    }

    @Override
    protected double getOutputSourceResistance() {
        return CHARGER_SOURCE_R_OHM;
    }

    @Override
    protected boolean hasOutputDiode() {
        return true;
    }

    @Override
    public double getNominalOutputVoltage() {
        return targetOutputVoltage;
    }

    @Override
    public boolean isGridTie() {
        return false;
    }

    @Override
    public double getTotalHarmonicDistortion() {
        return 0.0;
    }

    @Override
    public void setTargetOutputVoltage(double target) {
        double bank = classifyBank(target);
        super.setTargetOutputVoltage(bank);
        mpptLogic.setBatteryBankVoltage(bank);
        this.tripGraceTicks = TRIP_GRACE_TICKS;
        setChanged();
    }

    private static double classifyBank(double target) {
        if (target <= BANK_12V_MAX) return 12.0;
        if (target <= BANK_24V_MAX) return 24.0;
        return 48.0;
    }

    private BlockPos getOutputPos() {
        return worldPosition.relative(getOutputPortDirection());
    }

    public boolean hasDownstreamStorage() {
        BlockEntity out = level instanceof ServerLevel sw ? sw.getBlockEntity(getOutputPos()) : null;
        if (out instanceof BatteryBlockEntity || out instanceof BatteryRackBlockEntity) {
            return true;
        }
        return getDownstreamRailVoltage() > DEAD_RAIL_VOLTAGE;
    }

    public double getDownstreamRailVoltage() {
        return actualOutputVoltage;
    }

    public boolean isBatteryStorageMismatch() {
        BlockEntity out = level instanceof ServerLevel sw ? sw.getBlockEntity(getOutputPos()) : null;
        if (out instanceof BatteryBlockEntity battery) {
            double nominal = battery.getChemistry().getNominalVoltage()
                * Math.max(1, battery.getSeriesCount());
            return isNominalVoltageMismatched(nominal);
        }
        return false;
    }

    private boolean isNominalVoltageMismatched(double nom) {
        double bank = targetOutputVoltage;
        if (bank <= BANK_12V_MAX) {
            return nom > STORAGE_NOMINAL_12V_LIMIT;
        }
        if (bank <= BANK_24V_MAX) {
            return nom < STORAGE_NOMINAL_12V_LIMIT || nom > STORAGE_NOMINAL_24V_LIMIT;
        }
        return nom < STORAGE_NOMINAL_24V_LIMIT;
    }

    public boolean isBatteryVoltageMismatch(double battV) {
        if (isBatteryStorageMismatch()) {
            return true;
        }
        if (battV <= DEAD_RAIL_VOLTAGE) {
            return false;
        }
        double bank = targetOutputVoltage;
        if (bank <= BANK_12V_MAX) {
            return battV < SAFE_12V_MIN || battV > SAFE_12V_MAX;
        } else if (bank <= BANK_24V_MAX) {
            return battV < SAFE_24V_MIN || battV > SAFE_24V_MAX;
        } else {
            return battV < SAFE_48V_MIN || battV > SAFE_48V_MAX;
        }
    }

    @Override
    public boolean isOutputCurrentRegulated() {
        return !tripped && hasDownstreamStorage() && mpptLogic.getStage() == MPPTLogic.ChargeStage.BULK
            && getUpstreamAvailableSolarWatts() > 0.0;
    }

    /**
     * Sunlight this controller may draw: every panel in a closed circuit with its input,
     * less what other controllers on the same array already take, never below an equal share.
     * Growth beyond that share is gradual, so controllers cannot claim one surplus together.
     */
    public double getUpstreamAvailableSolarWatts() {
        IslandContext island = level instanceof ServerLevel sw ? GridManager.get(sw).getIslandOf(this) : null;
        if (island != null) {
            double total = 0.0;
            double takenByOthers = 0.0;
            int controllers = 1;
            for (KernelAttachedBlock kab : island.blocksInInputCircuit(worldPosition)) {
                if (kab instanceof SolarPanelBlockEntity panel) {
                    total += panel.getPeakPowerAvailable();
                } else if (kab instanceof ChargeControllerBlockEntity other && other != this) {
                    takenByOthers += other.stagedInputDemandWatts;
                    controllers++;
                }
            }
            if (total > 0.0) {
                return controllers == 1 ? total : Math.max(total / controllers,
                    Math.min(total - takenByOthers, stagedInputDemandWatts + SURPLUS_CLAIM_STEP * total));
            }
        }
        if (inputVoltage > DEAD_RAIL_VOLTAGE && inputPowerWatts > 0.0) {
            return inputPowerWatts;
        }
        return 0.0;
    }

    @Override
    protected double computeOutputVoltage(double inputVoltage) {
        mpptLogic.setBatteryBankVoltage(targetOutputVoltage);
        if (tripped || inputVoltage < getMinInputVoltage()) {
            return 0.0;
        }

        if (hasDownstreamStorage() && isBatteryVoltageMismatch(actualOutputVoltage)) {
            return 0.0;
        }

        double railV = getDownstreamRailVoltage();
        double battV = railV > DEAD_RAIL_VOLTAGE ? railV : targetOutputVoltage;
        boolean settled = MPPTLogic.isRailSettled(inputVoltage, getMinInputVoltage(),
                mpptLogic.getTargetInputVoltage(), calculateInputPowerDemand(), lastDemandWatts);
        mpptLogic.step(inputVoltage, inputCurrentAmps, battV, settled);

        double targetV;
        if (mpptLogic.getStage() == MPPTLogic.ChargeStage.BULK
                || mpptLogic.getStage() == MPPTLogic.ChargeStage.ABSORPTION) {
            targetV = mpptLogic.getAbsorptionVoltage();
        } else {
            targetV = mpptLogic.getFloatVoltage();
        }
        // Compensated charge voltage: headroom (gated on delivered current so
        // rest sees pure chemistry voltage) plus lagged cable compensation
        // (contraction, converges). Lifts the battery to absorption through
        // bus drops without touching the pinned stage-machine voltages.
        double iPrev = Math.max(0.0, outputCurrentAmps);
        targetV += WIRING_HEADROOM_V * Math.min(1.0, iPrev / WIRING_HEADROOM_FULL_A)
            + Math.min(iPrev * CABLE_COMP_R_OHM, CABLE_COMP_MAX_V);

        // CC/CV regulation: constant voltage at the stage target, held back to the EMF that
        // pushes exactly the sustainable current into the live bus. Working from the bus
        // voltage each tick approaches the limit from below, so a deeply discharged bank
        // gets the full solar power without current pulses. A dead bus stages the raw
        // target to bootstrap; the diode OR-ing below keeps a hotter bank from backfeeding.
        if (actualOutputVoltage > DEAD_RAIL_VOLTAGE) {
            double limit = actualOutputVoltage
                + sustainableCurrent(getUpstreamAvailableSolarWatts(), actualOutputVoltage) * getOutputSourceResistance();
            targetV = Math.max(actualOutputVoltage, Math.min(targetV, limit));
        }

        if (actualOutputVoltage <= DEAD_RAIL_VOLTAGE && outputCurrentAmps > getMaxOutputCurrent()) {
            // Bolted fault signature (dead bus, rail current above rating):
            // open the output instead of feeding a dead short. Clears by
            // itself once the fault does (current falls, bootstrap resumes).
            targetV = 0.0;
        }

        return targetV;
    }

    /**
     * Output current the sun can sustain on a bus at {@code busVolts}, capped by the rating.
     * Solves {@code I * (V + I * Rs) = P}: the bus cannot rise above {@code V + I * Rs}
     * within the tick, so output power never exceeds the sunlight.
     */
    private double sustainableCurrent(double availSolarWatts, double busVolts) {
        double watts = (availSolarWatts - ConverterElement.IDLE_DRAW_WATTS) * getEfficiency();
        if (!(watts > 0.0)) {
            return 0.0;
        }
        double rs = getOutputSourceResistance();
        double amps = (Math.sqrt(busVolts * busVolts + 4.0 * rs * watts) - busVolts) / (2.0 * rs);
        return Math.min(getMaxOutputCurrent(), amps);
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        super.doTickElectrical(world);
        double availSolar = getUpstreamAvailableSolarWatts();
        if (availSolar > 0.0) {
            this.stagedInputDemandWatts = Math.min(this.stagedInputDemandWatts, availSolar);
        }
        if (hasDownstreamStorage() && isBatteryVoltageMismatch(actualOutputVoltage)) {
            if (++mismatchTicks >= MISMATCH_TRIP_TICKS && tripGraceTicks == 0) {
                this.tripped = true;
                this.reportedState = ElectricalState.SURGE;
            }
        } else {
            mismatchTicks = 0;
        }
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        mpptLogic.setBatteryBankVoltage(this.targetOutputVoltage);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
    }
}