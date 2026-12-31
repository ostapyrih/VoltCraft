package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.simulation.generation.PanelShade;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.device.SupplyPart;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.electrical.SolarElement;
import com.ostapyrih.voltcraft.simulation.generation.SolarIrradianceSimulation;
import com.ostapyrih.voltcraft.simulation.generation.SolarPanelType;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Monocrystalline cells for 18 V, and a small converter that makes 5 V of them for two USB ports. What the ports
 * take, the lead for a power station cannot give.
 */
public class FoldingPanelBlockEntity extends BlockEntity implements KernelAttachedBlock, OutletHost {
    private static final int PORTS = 2;
    private static final double PORT_AMPS = 2.4;
    private static final double USB_EFFICIENCY = 0.90;
    private static final double USB_VOLTS = 5.1;
    /** Too little light for the converter to run on. */
    private static final double LEAST_WATTS = 0.5;
    private static final SolarPanelType CELLS = SolarPanelType.MONOCRYSTALLINE_PERC;
    /** Fewer cells in series than in the large panel. */
    private static final double VOLTS_SHARE = 18.0 / CELLS.getVmp();

    private final int ratedWatts;
    private final double halfWidth;
    private final double halfLength;
    private final boolean hasLead;
    private final OutletBank outlets = new OutletBank(this, PORTS);
    private final SupplyPart usb;
    private final double[] state = SolarElement.newStateArray();
    private final double[] measured = new double[2];
    private final ElectricalElement element;
    private double irradiance;
    private double openVolts;
    private double ohms = 1.0;
    private double shortAmps;
    /** Lies flat on the ground. */
    private final PanelShade.Surface surface;
    private final PanelShade shade = new PanelShade();
    private double peakWatts;

    public FoldingPanelBlockEntity(BlockPos pos, BlockState blockState) {
        super(VoltcraftBlockEntityTypes.FOLDING_PANEL, pos, blockState);
        FoldingPanelBlock block = (FoldingPanelBlock) blockState.getBlock();
        ratedWatts = block.watts();
        halfWidth = block.halfWidth();
        halfLength = block.halfLength();
        hasLead = block.hasLead();
        surface = new PanelShade.Surface(Direction.NORTH, 0.0, FoldingPanelBlock.LEAF, Math.min(halfWidth, halfLength));
        element = new SolarElement(() -> openVolts, () -> ohms, this::leadAmps, () -> irradiance, measured);
        usb = SupplyPart.output(pos, 0, OutputSpec.dc(() -> usbWatts() > LEAST_WATTS ? USB_VOLTS : 0.0,
            () -> Math.min(PORTS * PORT_AMPS, usbWatts() / USB_VOLTS)).internalResistance(0.05).ripple(0.03));
    }

    private double usbWatts() {
        return peakWatts * USB_EFFICIENCY;
    }

    /** Short-circuit current that the USB ports leave for the lead. */
    private double leadAmps() {
        double used = peakWatts > 0.0 && isUsbUsed() ? usb.watts() / USB_EFFICIENCY / peakWatts : 0.0;
        return shortAmps * Math.max(0.0, 1.0 - used);
    }

    private boolean isUsbUsed() {
        return outlets.plug(0) != null || outlets.plug(1) != null;
    }

    /** What the sun lets it give now. */
    public double peakWatts() {
        return peakWatts;
    }

    public double leadWatts() {
        return Math.max(0.0, measured[SolarElement.TELE_V] * measured[SolarElement.TELE_I]);
    }

    public SupplyPart usb() {
        return usb;
    }

    public Component status() {
        return Component.translatable("block.voltcraft.solar_panel_folding.status", String.format(Locale.ROOT, "%.1f", peakWatts),
            String.format(Locale.ROOT, "%.1f", (isUsbUsed() ? usb.watts() : 0.0) + leadWatts()));
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        irradiance = SolarIrradianceSimulation.calculateIrradiance(world, worldPosition, CELLS, surface, shade);
        SolarIrradianceSimulation.SolarOutput sun = SolarIrradianceSimulation.computeSolarOutput(CELLS, irradiance, state[SolarElement.STATE_TEMP]);
        double ampsShare = ratedWatts / CELLS.getPeakPowerWatts() / VOLTS_SHARE;
        openVolts = sun.electromotiveForce() * VOLTS_SHARE;
        ohms = sun.internalResistanceOhms() * VOLTS_SHARE / ampsShare;
        shortAmps = sun.maxCurrentAmps() * ampsShare * CELLS.getIsc() / CELLS.getImp();
        peakWatts = sun.peakPowerAvailableWatts() * VOLTS_SHARE * ampsShare;
        if (!isUsbUsed()) {
            usb.clear();
        }
        if (!isLeadUsed(world)) {
            measured[SolarElement.TELE_V] = 0.0;
            measured[SolarElement.TELE_I] = 0.0;
        }
    }

    private boolean isLeadUsed(ServerLevel world) {
        return hasLead && GridManager.get(world).outletOf(worldPosition) != null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).removeAttachedBlock(this);
        }
    }

    // ==================== KernelAttachedBlock ====================

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos getBlockPos() {
        return worldPosition;
    }

    /** Minus and plus of the lead: the pins of its plug, the other way round. */
    @Override
    public BlockPos[] getTerminalPositions() {
        return new BlockPos[]{WireNodes.host(worldPosition, 1), WireNodes.host(worldPosition, 0)};
    }

    @Override
    public PlugType plugType() {
        return hasLead ? PlugType.SOLAR : null;
    }

    @Override
    public Set<PlugType> cordTypes() {
        return hasLead ? Set.of(PlugType.SOLAR) : Set.of();
    }

    @Override
    public Inlet inlet() {
        return new Inlet(DeviceAdapter.modelPoint(facing(), 8.0 - halfWidth + 1.2, FoldingPanelBlock.POCKET / 2.0, 8.0 - halfLength), facing());
    }

    @Override
    public OutletHost outlets() {
        return this;
    }

    @Override
    public double[] getStateArray() {
        return SolarElement.snapshotState(state);
    }

    @Override
    public void setStateArray(double[] newState) {
        SolarElement.assignState(state, newState);
    }

    @Override
    public double getTemperatureCelsius() {
        return state[SolarElement.STATE_TEMP];
    }

    @Override
    public boolean isActiveSource() {
        return SolarElement.isActiveSource(openVolts);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return peakWatts <= 0.0 ? DeviceFault.NOT_RUNNING : DeviceFault.NONE;
    }

    // ==================== OutletHost ====================

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    private Direction facing() {
        return getBlockState().getValue(FoldingPanelBlock.FACING);
    }

    @Override
    public Direction outletSide() {
        return facing();
    }

    @Override
    public boolean isClickedFromAnySide() {
        return true;
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return DeviceAdapter.modelPoint(facing(), 8.0 + halfWidth - 1.2 - 1.6 * outlet, FoldingPanelBlock.POCKET / 2.0, 8.0 - halfLength);
    }

    @Override
    public double outletRadius(int outlet) {
        return 0.5 / 16.0;
    }

    @Override
    public PlugType outletType(int outlet) {
        return PlugType.USB;
    }

    @Override
    public List<? extends KernelAttachedBlock> parts() {
        return isUsbUsed() ? List.of(usb) : List.of();
    }

    @Override
    public BlockPos partPin(int outlet, int pin) {
        return usb.getTerminalPositions()[pin];
    }

    // ==================== Saving ====================

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        outlets.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        outlets.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
