package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Counts what goes from the supply to the house. Energy fed back is not counted, and nothing takes the total back. */
public class EnergyMeterBlockEntity extends FixtureBlockEntity implements KernelAttachedBlock, ElectricalElement {
    private static final double CONTACT_OHMS = 0.001;
    private static final int SYNC_TICKS = 20;
    private static final String KEY_TOTAL = "wattHours";
    private static final double[] NO_STATE = {};

    private double wattHours;
    /** What the clients were last told. */
    private double shownWattHours;
    private double volts;
    private double amps;
    private double watts;
    /** Whether the circuit was calculated since the last count; without wires nothing is. */
    private boolean measured;

    public EnergyMeterBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.ENERGY_METER, pos, state);
    }

    public double wattHours() {
        return wattHours;
    }

    /** Active power to the house, negative while it feeds the supply. */
    public double watts() {
        return watts;
    }

    public double volts() {
        return volts;
    }

    public double amps() {
        return amps;
    }

    @Override
    public ElectricalElement getElement() {
        return this;
    }

    /** The live goes through; the neutral is only touched, which makes a port that begins and ends in one place. */
    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos neutral = WireNodes.host(worldPosition, EnergyMeterBlock.NEUTRAL);
        return new BlockPos[]{WireNodes.host(worldPosition, EnergyMeterBlock.SUPPLY),
            WireNodes.host(worldPosition, EnergyMeterBlock.HOUSE), neutral, neutral};
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        TerminalRole[] roles = new TerminalRole[4];
        Arrays.fill(roles, TerminalRole.CONTACT);
        return roles;
    }

    @Override
    public boolean isSeriesDevice() {
        return true;
    }

    @Override
    public int outputTerminal() {
        return 0;
    }

    @Override
    public boolean isPairOpen(int first) {
        return false;
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return DeviceFault.NONE;
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        Stamps.admittance(y, terminals[0], terminals[1], new Complex(1.0 / CONTACT_OHMS, 0.0));
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        Complex across = vt[1].sub(vt[2]);
        Complex drop = vt[0].sub(vt[1]);
        volts = across.magnitude();
        amps = drop.magnitude() / CONTACT_OHMS;
        watts = (across.re * drop.re + across.im * drop.im) / CONTACT_OHMS;
        measured = true;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        if (!measured) {
            volts = 0.0;
            amps = 0.0;
            watts = 0.0;
        }
        measured = false;
        if (watts > 0.0 && Double.isFinite(watts)) {
            wattHours += VoltcraftApi.wattHoursPerTick(watts);
        }
        if (wattHours != shownWattHours && (world.getGameTime() + worldPosition.hashCode()) % SYNC_TICKS == 0) {
            shownWattHours = wattHours;
            setChanged();
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble(KEY_TOTAL, wattHours);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        wattHours = tag.getDouble(KEY_TOTAL);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The dial keeps its number when the meter is taken off the wall. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (wattHours > 0.0) {
            components.set(VoltcraftDataComponents.METERED_WATT_HOURS, wattHours);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        wattHours = input.getOrDefault(VoltcraftDataComponents.METERED_WATT_HOURS, 0.0);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(KEY_TOTAL);
    }
}
