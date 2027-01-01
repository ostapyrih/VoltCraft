package com.ostapyrih.voltcraft.block.entity.generation;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BankView;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.StorageBank;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.generation.MPPTLogic;
import com.ostapyrih.voltcraft.simulation.generation.SunBudget;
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
     * Share of the drop across the controller's own output resistance that is made up for.
     * Below 1 the correction converges and the battery terminals never exceed the setpoint,
     * so the current tapers to zero on a full bank.
     */
    private static final double OUTPUT_DROP_COMPENSATION = 0.8;

    // --- Battery bank classification (12V / 24V / 48V) ---
    private static final double BANK_12V_MAX = 15.0;
    private static final double BANK_24V_MAX = 30.0;

    // --- Live terminal-voltage sanity ranges per bank (isBatteryVoltageMismatch) ---
    private static final double SAFE_12V_MIN = 8.0;
    private static final double SAFE_12V_MAX = 17.0;
    /** Above a full 12 V bank (14.4 V), below an empty 10S LTO pack (15 V). */
    private static final double SAFE_24V_MIN = 14.8;
    private static final double SAFE_24V_MAX = 34.0;
    /** Three empty 12 V packs in series. */
    private static final double SAFE_48V_MIN = 30.0;
    private static final double SAFE_48V_MAX = 68.0;

    // --- Storage nominal-voltage mismatch thresholds (isBatteryStorageMismatch) ---
    private static final double STORAGE_NOMINAL_12V_LIMIT = 18.0;
    private static final double STORAGE_NOMINAL_24V_LIMIT = 36.0;

    private final MPPTLogic mpptLogic = new MPPTLogic();
    private final SunBudget sunBudget = new SunBudget();

    /**
     * Battery-mismatch trip debounce: a transient sag through the mismatch
     * window (cable churn, brownout hiccup) must ride through; only a
     * sustained mismatch (genuinely wrong bank) latches the trip. Transient.
     */
    private static final int MISMATCH_TRIP_TICKS = 20;
    private int mismatchTicks = 0;
    /** What the panels could give in the best case when last asked. */
    private double arrayPeakWatts;
    private BankView bankView = new BankView();
    /** Added to the output for the loss in the wires to the battery. */
    private double wireLoss;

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

    /**
     * Tells the charging logic what storage is wired to the output. Packs may be stacked in
     * series, three of 12 V as well, and their number follows from the voltages.
     */
    private void readConnectedBank() {
        bankView = new BankView();
        IslandContext island = level instanceof ServerLevel sw ? GridManager.get(sw).getIslandOf(this) : null;
        if (island != null) {
            for (KernelAttachedBlock kab : island.blocksInOutputCircuit(worldPosition)) {
                if (kab instanceof StorageBank bank && bank.getNominalPackVoltage() > 0.0) {
                    bankView.add(bank, bank.stackedOn(actualOutputVoltage,
                        Math.max(1, Math.round(targetOutputVoltage / bank.getNominalPackVoltage()))));
                }
            }
        }
        mpptLogic.setBank(bankView.isEmpty() ? Double.NaN : bankView.fullVolts(), bankView.floatVolts(), bankView.charge());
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
            double delivered = 0.0;
            double drawn = Math.max(0.0, inputPowerWatts);
            int controllers = 1;
            for (KernelAttachedBlock kab : island.blocksInInputCircuit(worldPosition)) {
                if (kab instanceof SolarPanelBlockEntity panel) {
                    total += panel.getPeakPowerAvailable();
                    delivered += panel.getDeliveredWatts();
                } else if (kab instanceof ChargeControllerBlockEntity other && other != this) {
                    takenByOthers += other.stagedInputDemandWatts;
                    drawn += Math.max(0.0, other.inputPowerWatts);
                    controllers++;
                }
            }
            arrayPeakWatts = total;
            if (total > 0.0) {
                total = sunBudget.usable(total, delivered - drawn);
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
        readConnectedBank();
        if (tripped || inputVoltage < getMinInputVoltage()) {
            mpptLogic.startNewCycle();
            wireLoss = 0.0;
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
            wireLoss = bankView.wireLoss(wireLoss);
            targetV = mpptLogic.getAbsorptionVoltage() + wireLoss;
        } else {
            wireLoss = 0.0;
            targetV = mpptLogic.getFloatVoltage();
        }
        targetV += OUTPUT_DROP_COMPENSATION * getOutputSourceResistance() * Math.max(0.0, outputCurrentAmps);

        // CC/CV regulation: constant voltage at the stage target, held back to the EMF that
        // pushes exactly the sustainable current into the live bus. Working from the bus
        // voltage each tick approaches the limit from below, so a deeply discharged bank
        // gets the full solar power without current pulses. A dead bus stages the raw
        // target to bootstrap; the output diode keeps a hotter bank from backfeeding.
        if (actualOutputVoltage > DEAD_RAIL_VOLTAGE) {
            double sunLimit = actualOutputVoltage
                + sustainableCurrent(getUpstreamAvailableSolarWatts(), actualOutputVoltage) * getOutputSourceResistance();
            if (sunLimit < targetV) {
                // While the sun sets the current the low voltage is not the fault of the wires.
                wireLoss = Math.max(0.0, wireLoss - (targetV - sunLimit));
                targetV = sunLimit;
            }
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
        sunBudget.watch(inputVoltage >= getMinInputVoltage(), arrayPeakWatts);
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