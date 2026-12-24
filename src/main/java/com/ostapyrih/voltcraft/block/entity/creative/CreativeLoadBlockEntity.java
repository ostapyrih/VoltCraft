package com.ostapyrih.voltcraft.block.entity.creative;

import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.world.MenuProvider;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.screen.handler.CreativeLoadScreenHandler;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic.LoadMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;

import com.ostapyrih.voltcraft.simulation.electrical.CreativeLoadElement;

/**
 * Creative-only test load (constant resistance / power / current).
 * Disabled or non-positive targets stamp open circuit; holds no kernel state.
 * Sign convention is T0-referenced: {@code V = Vt[0] - Vt[1]}.
 */
public class CreativeLoadBlockEntity extends BlockEntity implements KernelAttachedBlock, MenuProvider {


    private final CreativeLoadLogic logic;
    private final double[] telemetryCell = new double[2];
    private final double[] stateArray = CreativeLoadElement.newStateArray();
    private final ElectricalElement element;
    /**
     * Brownout dropout latch (transient): a constant-power/current load with
     * no return through a live bus drags a source-limited rail into a
     * collapse spiral instead of halting like real hardware. While set, the
     * load stays open; drops when terminal voltage falls below
     * {@link #DROPOUT_VOLTS}, picks back up above {@link #PICKUP_VOLTS}.
     * Resistance mode (linear, no spiral) is exempt.
     */
    public static final double DROPOUT_VOLTS = 6.0;
    public static final double PICKUP_VOLTS = 10.0;
    private boolean droppedOut = false;

    private final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            int targetVal = (int) Math.round(logic.getTargetValue() * 100.0);
            int v = (int) Math.round(logic.getLastMeasuredVoltage() * 10.0);
            int i = (int) Math.round(logic.getLastDeliveredCurrent() * 100.0);
            int p = (int) Math.round(logic.getLastDeliveredPower() * 10.0);
            double rVal = getEquivalentResistance();
            if (Double.isInfinite(rVal) || Double.isNaN(rVal)) rVal = 99999.0;
            int rEq = (int) Math.round(Math.min(99999.0, rVal) * 100.0);
            int kJ = (int) Math.round(logic.getTotalEnergyConsumedJoules() / 1000.0);

            return switch (index) {
                case CreativeLoadScreenHandler.PROP_MODE_ORDINAL -> logic.getMode().ordinal();
                case CreativeLoadScreenHandler.PROP_TARGET_VALUE_LOW -> CreativeLoadScreenHandler.packLow(targetVal);
                case CreativeLoadScreenHandler.PROP_TARGET_VALUE_HIGH -> CreativeLoadScreenHandler.packHigh(targetVal);
                case CreativeLoadScreenHandler.PROP_ENABLED -> logic.isEnabled() ? 1 : 0;
                case CreativeLoadScreenHandler.PROP_VOLTAGE_X10 -> v;
                case CreativeLoadScreenHandler.PROP_CURRENT_LOW -> CreativeLoadScreenHandler.packLow(i);
                case CreativeLoadScreenHandler.PROP_CURRENT_HIGH -> CreativeLoadScreenHandler.packHigh(i);
                case CreativeLoadScreenHandler.PROP_POWER_LOW -> CreativeLoadScreenHandler.packLow(p);
                case CreativeLoadScreenHandler.PROP_POWER_HIGH -> CreativeLoadScreenHandler.packHigh(p);
                case CreativeLoadScreenHandler.PROP_RESISTANCE_LOW -> CreativeLoadScreenHandler.packLow(rEq);
                case CreativeLoadScreenHandler.PROP_RESISTANCE_HIGH -> CreativeLoadScreenHandler.packHigh(rEq);
                case CreativeLoadScreenHandler.PROP_ENERGY_LOW -> CreativeLoadScreenHandler.packLow(kJ);
                case CreativeLoadScreenHandler.PROP_ENERGY_HIGH -> CreativeLoadScreenHandler.packHigh(kJ);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return CreativeLoadScreenHandler.PROPERTY_COUNT;
        }
    };

    public CreativeLoadBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.CREATIVE_LOAD_BLOCK_ENTITY, pos, state);
        this.logic = new CreativeLoadLogic(pos);
        this.element = new CreativeLoadElement(
            () -> logic.getMode().ordinal(), () -> logic.getTargetValue(),
            this::isEffectivelyEnabled, () -> logic.getNominalVoltage(), telemetryCell);
    }

    /**
     * Enabled for discharge only when configured on and not dropped out on
     * brownout. Read by the kernel stamp.
     */
    private boolean isEffectivelyEnabled() {
        return logic.isEnabled() && !droppedOut;
    }

    public ContainerData getPropertyDelegate() {
        return propertyDelegate;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new CreativeLoadScreenHandler(syncId, playerInventory, this.worldPosition, this.propertyDelegate);
    }

    public CreativeLoadLogic getLogic() {
        return logic;
    }

    public LoadMode getMode() {
        return logic.getMode();
    }

    public void setMode(LoadMode mode) {
        logic.setMode(mode);
        setChanged();
    }

    public double getTargetValue() {
        return logic.getTargetValue();
    }

    public void setTargetValue(double targetValue) {
        logic.setTargetValue(targetValue);
        setChanged();
    }

    public boolean isEnabled() {
        return logic.isEnabled();
    }

    public void setEnabled(boolean enabled) {
        logic.setEnabled(enabled);
        setChanged();
    }

    public void toggleEnabled() {
        logic.toggleEnabled();
        setChanged();
    }

    public double getLastMeasuredVoltage() {
        return logic.getLastMeasuredVoltage();
    }

    public double getLastDeliveredCurrent() {
        return logic.getLastDeliveredCurrent();
    }

    public double getLastDeliveredPower() {
        return logic.getLastDeliveredPower();
    }

    public double getTotalEnergyConsumedJoules() {
        return logic.getTotalEnergyConsumedJoules();
    }

    public void resetEnergy() {
        logic.resetEnergy();
        setChanged();
    }

    public String getTargetDisplay() {
        return logic.getTargetDisplay();
    }

    public LoadMode cycleMode() {
        LoadMode m = logic.cycleMode();
        setChanged();
        return m;
    }

    public double cycleTargetValue() {
        double val = logic.cycleTargetValue();
        setChanged();
        return val;
    }

    // ==================== KernelAttachedBlock ====================

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.NEGATIVE_OR_NEUTRAL, TerminalRole.POSITIVE_OR_LIVE};
    }

    @Override
    public boolean hasScrewsOnLid() {
        return true;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return CreativeLoadElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, CreativeLoadBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return CreativeLoadElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        CreativeLoadElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (!isEnabled()) {
            return DeviceFault.NOT_RUNNING;
        }
        return droppedOut ? DeviceFault.UNDERVOLTAGE : DeviceFault.NONE;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return CreativeLoadElement.isActiveSource();
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        double teleV = telemetryCell[CreativeLoadElement.TELE_V];
        LoadMode mode = logic.getMode();
        if (mode != LoadMode.CONSTANT_RESISTANCE) {
            if (!droppedOut && teleV < DROPOUT_VOLTS) {
                droppedOut = true;
            } else if (droppedOut && teleV > PICKUP_VOLTS) {
                droppedOut = false;
            }
        } else {
            droppedOut = false;
        }
        logic.onPowerReceived(telemetryCell[CreativeLoadElement.TELE_V],
            telemetryCell[CreativeLoadElement.TELE_I], GridConstants.DT);
    }

    // ==================== Config hooks (plain methods, no grid role) ====================

    public ElectricalState getElectricalState() {
        return logic.getElectricalState();
    }

    public void setElectricalState(ElectricalState state) {
        logic.setElectricalState(state);
    }

    public double getNominalPowerDemand() {
        return logic.getNominalPowerDemand();
    }

    public double getNominalVoltage() {
        return logic.getNominalVoltage();
    }

    public double getMinOperatingVoltage() {
        return logic.getMinOperatingVoltage();
    }

    public double getMaxOperatingVoltage() {
        return logic.getMaxOperatingVoltage();
    }

    public double getEquivalentResistance() {
        return logic.getEquivalentResistance();
    }

    public void onPowerReceived(double terminalVoltage, double deliveredCurrent, double durationSeconds) {
        logic.onPowerReceived(terminalVoltage, deliveredCurrent, durationSeconds);
    }

    // ==================== Serialization ====================

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        int modeOrdinal = NbtAccess.getInt(view, "mode", 0);
        if (modeOrdinal >= 0 && modeOrdinal < LoadMode.values().length) {
            logic.setMode(LoadMode.values()[modeOrdinal]);
        }
        logic.setTargetValue(NbtAccess.getDouble(view, "target_value", 10.0));
        logic.setEnabled(NbtAccess.getBoolean(view, "enabled", true));
        logic.setTotalEnergyConsumedJoules(NbtAccess.getDouble(view, "total_energy", 0.0));
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        view.putInt("mode", logic.getMode().ordinal());
        view.putDouble("target_value", logic.getTargetValue());
        view.putBoolean("enabled", logic.isEnabled());
        view.putDouble("total_energy", logic.getTotalEnergyConsumedJoules());
    }
}
