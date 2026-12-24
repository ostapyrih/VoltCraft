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
import com.ostapyrih.voltcraft.screen.handler.CreativeGeneratorScreenHandler;
import com.ostapyrih.voltcraft.simulation.creative.CreativeGeneratorLogic;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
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
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;

import com.ostapyrih.voltcraft.simulation.electrical.CreativeGeneratorElement;

/**
 * Creative-only configurable voltage source (ideal Thevenin, south-positive).
 * Disabled or non-positive EMF stamps open circuit; holds no kernel state.
 * Frequency selects island AC/DC class; the stamp itself is waveform-agnostic.
 */
public class CreativeGeneratorBlockEntity extends BlockEntity implements KernelAttachedBlock, MenuProvider {


    private final CreativeGeneratorLogic logic;
    private final double[] telemetryCell = new double[2];
    private final double[] stateArray = CreativeGeneratorElement.newStateArray();
    private final ElectricalElement element;

    private final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            int v = (int) Math.round(logic.getVoltage() * 10.0);
            int iMax = (int) Math.round(logic.getMaxCurrent() * 10.0);
            int rInt = (int) Math.round(logic.getInternalResistance() * 10000.0);
            int outI = (int) Math.round(logic.getLastDeliveredCurrent() * 100.0);
            int outP = (int) Math.round(logic.getLastDeliveredPower() * 10.0);
            int kJ = (int) Math.round(logic.getTotalEnergyJoules() / 1000.0);

            return switch (index) {
                case CreativeGeneratorScreenHandler.PROP_VOLTAGE_LOW -> CreativeGeneratorScreenHandler.packLow(v);
                case CreativeGeneratorScreenHandler.PROP_VOLTAGE_HIGH -> CreativeGeneratorScreenHandler.packHigh(v);
                case CreativeGeneratorScreenHandler.PROP_CURRENT_LIMIT_LOW -> CreativeGeneratorScreenHandler.packLow(iMax);
                case CreativeGeneratorScreenHandler.PROP_CURRENT_LIMIT_HIGH -> CreativeGeneratorScreenHandler.packHigh(iMax);
                case CreativeGeneratorScreenHandler.PROP_R_INT_LOW -> CreativeGeneratorScreenHandler.packLow(rInt);
                case CreativeGeneratorScreenHandler.PROP_R_INT_HIGH -> CreativeGeneratorScreenHandler.packHigh(rInt);
                case CreativeGeneratorScreenHandler.PROP_FREQUENCY_X10 -> (int) Math.round(logic.getFrequency() * 10.0);
                case CreativeGeneratorScreenHandler.PROP_ENABLED -> logic.isEnabled() ? 1 : 0;
                case CreativeGeneratorScreenHandler.PROP_OUT_CURRENT_LOW -> CreativeGeneratorScreenHandler.packLow(outI);
                case CreativeGeneratorScreenHandler.PROP_OUT_CURRENT_HIGH -> CreativeGeneratorScreenHandler.packHigh(outI);
                case CreativeGeneratorScreenHandler.PROP_OUT_POWER_LOW -> CreativeGeneratorScreenHandler.packLow(outP);
                case CreativeGeneratorScreenHandler.PROP_OUT_POWER_HIGH -> CreativeGeneratorScreenHandler.packHigh(outP);
                case CreativeGeneratorScreenHandler.PROP_ENERGY_LOW -> CreativeGeneratorScreenHandler.packLow(kJ);
                case CreativeGeneratorScreenHandler.PROP_ENERGY_HIGH -> CreativeGeneratorScreenHandler.packHigh(kJ);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return CreativeGeneratorScreenHandler.PROPERTY_COUNT;
        }
    };

    public CreativeGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.CREATIVE_GENERATOR_BLOCK_ENTITY, pos, state);
        this.logic = new CreativeGeneratorLogic(pos);
        this.element = new CreativeGeneratorElement(
            () -> logic.isEnabled(), () -> logic.getElectromotiveForce(),
            () -> logic.getInternalResistance(), () -> logic.getMaxCurrent(), telemetryCell);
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
        return new CreativeGeneratorScreenHandler(syncId, playerInventory, this.worldPosition, this.propertyDelegate);
    }

    public CreativeGeneratorLogic getLogic() {
        return logic;
    }

    public double getVoltage() {
        return logic.getVoltage();
    }

    public void setVoltage(double voltage) {
        logic.setVoltage(voltage);
        setChanged();
    }

    public void setMaxCurrent(double maxCurrent) {
        logic.setMaxCurrent(maxCurrent);
        setChanged();
    }

    public void setInternalResistance(double internalResistance) {
        logic.setInternalResistance(internalResistance);
        setChanged();
    }

    public double getFrequency() {
        return logic.getFrequency();
    }

    public void setFrequency(double frequency) {
        logic.setFrequency(frequency);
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

    public double getLastDeliveredCurrent() {
        return logic.getLastDeliveredCurrent();
    }

    public double getLastDeliveredPower() {
        return logic.getLastDeliveredPower();
    }

    public double getTotalEnergyJoules() {
        return logic.getTotalEnergyJoules();
    }

    public void resetEnergy() {
        logic.resetEnergy();
        setChanged();
    }

    public String getFrequencyDisplay() {
        return logic.getFrequencyDisplay();
    }

    public double cycleVoltage() {
        double v = logic.cycleVoltage();
        setChanged();
        return v;
    }

    public double cycleCurrentLimit() {
        double c = logic.cycleCurrentLimit();
        setChanged();
        return c;
    }

    public double cycleInternalResistance() {
        double r = logic.cycleInternalResistance();
        setChanged();
        return r;
    }

    public double cycleFrequency() {
        double f = logic.cycleFrequency();
        setChanged();
        return f;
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
        return CreativeGeneratorElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, CreativeGeneratorBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return CreativeGeneratorElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        CreativeGeneratorElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return isActiveSource() ? DeviceFault.NONE : DeviceFault.NOT_RUNNING;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return CreativeGeneratorElement.isActiveSource(logic.isEnabled(), logic.getElectromotiveForce());
    }

    @Override
    public boolean isACSource() {
        return CreativeGeneratorElement.isACSource(logic.getFrequency());
    }

    /** Stands in for the public grid, which takes back whatever is fed in. */
    @Override
    public double spareLoadWatts() {
        return Double.POSITIVE_INFINITY;
    }

    @Override
    public double outputFrequencyHz() {
        return logic.getFrequency();
    }

    @Override
    public void onFrequencyClash() {
        setEnabled(false);
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        logic.onPowerDrawn(telemetryCell[CreativeGeneratorElement.TELE_I], GridConstants.DT);
    }

    // ==================== Config hooks (plain methods, no grid role) ====================

    public ElectricalState getElectricalState() {
        return logic.getElectricalState();
    }

    public void setElectricalState(ElectricalState state) {
        logic.setElectricalState(state);
    }

    public double getElectromotiveForce() {
        return logic.getElectromotiveForce();
    }

    public double getInternalResistance() {
        return logic.getInternalResistance();
    }

    public double getMaxOutputCurrent() {
        return logic.getMaxOutputCurrent();
    }

    public void onPowerDrawn(double currentAmps, double durationSeconds) {
        logic.onPowerDrawn(currentAmps, durationSeconds);
    }

    // ==================== Serialization ====================

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        logic.setVoltage(NbtAccess.getDouble(view, "voltage", 230.0));
        logic.setMaxCurrent(NbtAccess.getDouble(view, "max_current", 1000.0));
        logic.setInternalResistance(NbtAccess.getDouble(view, "internal_resistance", 0.001));
        logic.setFrequency(NbtAccess.getDouble(view, "frequency", 0.0));
        logic.setEnabled(NbtAccess.getBoolean(view, "enabled", true));
        logic.setTotalEnergyJoules(NbtAccess.getDouble(view, "total_energy", 0.0));
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        view.putDouble("voltage", logic.getVoltage());
        view.putDouble("max_current", logic.getMaxCurrent());
        view.putDouble("internal_resistance", logic.getInternalResistance());
        view.putDouble("frequency", logic.getFrequency());
        view.putBoolean("enabled", logic.isEnabled());
        view.putDouble("total_energy", logic.getTotalEnergyJoules());
    }
}
