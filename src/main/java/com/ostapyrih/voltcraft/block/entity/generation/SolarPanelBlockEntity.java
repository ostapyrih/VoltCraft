package com.ostapyrih.voltcraft.block.entity.generation;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.simulation.generation.SolarIrradianceSimulation;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.generation.PanelShade;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.simulation.generation.SolarPanelType;
import com.ostapyrih.voltcraft.simulation.electrical.SolarElement;

/**
 * Photovoltaic solar panel kernel adapter (DC).
 * Daytime stages EMF/resistance from sky irradiance and stamps a Thevenin source;
 * night (EMF 0) stamps open circuit. Kernel state is {@code [temperatureC]}.
 */
public class SolarPanelBlockEntity extends BlockEntity implements KernelAttachedBlock {



    private final SolarPanelType panelType;

    private final double[] stateArray = SolarElement.newStateArray();
    private final double[] telemetryCell = new double[2];

    // Discrete staging inputs: set by tickElectrical, read by the stamp.
    private double currentIrradiance = 0.0;
    private double electromotiveForce = 0.0;
    private double internalResistance = 1.0;
    private double maxOutputCurrent = 0.0;
    private double peakPowerAvailable = 0.0;
    private double totalEnergyGeneratedJoules = 0.0;

    private final PanelShade shade = new PanelShade();
    private final ElectricalElement element;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state, SolarPanelType panelType) {
        super(VoltcraftBlockEntityTypes.SOLAR_PANEL_BLOCK_ENTITY, pos, state);
        this.panelType = panelType;
        this.element = new SolarElement(() -> electromotiveForce, () -> internalResistance,
            this::getShortCircuitCurrent,
            () -> currentIrradiance, telemetryCell);
    }

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        this(
            pos,
            state,
            state.getBlock() instanceof SolarPanelBlock spb ? spb.getPanelType() : SolarPanelType.MONOCRYSTALLINE_PERC
        );
    }

    public SolarPanelType getPanelType() {
        return panelType;
    }

    public double getCurrentIrradiance() {
        return currentIrradiance;
    }

    /** What the sun gives this very moment, and which share of the panel lies in shade, for the player. */
    public Component describeSun(ServerLevel world) {
        PanelShade.Surface surface = PanelShade.Surface.of(getBlockState());
        double light = SolarIrradianceSimulation.calculateIrradiance(world, worldPosition, panelType, surface, shade);
        double shaded = light > 0.0 ? 1.0 - shade.lit(world, worldPosition, surface, SolarIrradianceSimulation.hourAngle(world)) : 0.0;
        return shaded > 0.0 ? Component.translatable("block.voltcraft.solar_panel.shaded", Math.round(light), Math.round(100.0 * shaded))
            : Component.translatable("block.voltcraft.solar_panel.sun", Math.round(light));
    }

    public double getPeakPowerAvailable() {
        return peakPowerAvailable;
    }

    /** Power it gave at its screws in the last tick. */
    public double getDeliveredWatts() {
        return Math.max(0.0, telemetryCell[SolarElement.TELE_V] * telemetryCell[SolarElement.TELE_I]);
    }

    public double getLastDrawnCurrent() {
        return telemetryCell[SolarElement.TELE_I];
    }

    public double getTotalEnergyGeneratedJoules() {
        return totalEnergyGeneratedJoules;
    }

    public double getElectromotiveForce() {
        return electromotiveForce;
    }

    public double getInternalResistance() {
        return internalResistance;
    }

    /** Short-circuit current at the present light; scales with it exactly as the MPP current does. */
    private double getShortCircuitCurrent() {
        return maxOutputCurrent * panelType.getIsc() / panelType.getImp();
    }

    public double getMaxOutputCurrent() {
        return maxOutputCurrent;
    }

    public void tick(ServerLevel world) {
        tickElectrical(world);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return SolarElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, SolarPanelBlock.FACING);
    }

    @Override
    public double getTemperatureCelsius() {
        return stateArray[SolarElement.STATE_TEMP];
    }

    @Override
    public double[] getStateArray() {
        return SolarElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        SolarElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return getPeakPowerAvailable() <= 0.0 ? DeviceFault.NOT_RUNNING : DeviceFault.NONE;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return SolarElement.isActiveSource(electromotiveForce);
    }

    @Override
    public boolean isACSource() {
        return false;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        if (world != null) {
            this.currentIrradiance = SolarIrradianceSimulation.calculateIrradiance(world, worldPosition, panelType,
                PanelShade.Surface.of(getBlockState()), shade);
            SolarIrradianceSimulation.SolarOutput output = SolarIrradianceSimulation.computeSolarOutput(
                panelType, currentIrradiance, stateArray[SolarElement.STATE_TEMP]
            );
            this.electromotiveForce = output.electromotiveForce();
            this.internalResistance = output.internalResistanceOhms();
            this.maxOutputCurrent = output.maxCurrentAmps();
            this.peakPowerAvailable = output.peakPowerAvailableWatts();
        }
        double v = telemetryCell[SolarElement.TELE_V];
        double i = telemetryCell[SolarElement.TELE_I];
        if (v > 0.0 && i > 0.0) {
            this.totalEnergyGeneratedJoules += v * i * GridConstants.DT;
        }
    }

    public void writeStateData(CompoundTag view) {
        SolarElement.writeNbt(view, stateArray[SolarElement.STATE_TEMP], totalEnergyGeneratedJoules);
    }

    public void readStateData(CompoundTag view) {
        SolarElement.assignState(stateArray, SolarElement.readNbtState(view));
        this.totalEnergyGeneratedJoules = SolarElement.readNbtTotalEnergy(view);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        writeStateData(view);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        readStateData(view);
    }
}
