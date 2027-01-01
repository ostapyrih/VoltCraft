package com.ostapyrih.voltcraft.block.entity.generation;

import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.simulation.electrical.GeneratorElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.8-2.2 kW portable inverter generator kernel adapter (230 V 50 Hz).
 * Running stamps a Thevenin source; dry tank stamps open circuit.
 * Kernel state is {@code [temperatureC, remainingFuelTicks]} with eco-throttle burn;
 * the discrete phase mirrors the RUNNING blockstate and books delivered energy.
 */
public class PortableGeneratorBlockEntity extends BlockEntity implements KernelAttachedBlock, OutletHost, LoopingDevice, Motion.Moving {

    public static final double RATED_POWER_WATTS = 1800.0;
    public static final double SURGE_POWER_WATTS = 2200.0;
    public static final double OUTPUT_VOLTAGE_RMS = 230.0;
    public static final double MIN_LOAD_SHARE = 0.30;



    private static final int BLOCKSTATE_UPDATE_FLAGS = 3; // notify neighbors + sync to client

    private final double[] stateArray = GeneratorElement.newStateArray();
    private final double[] telemetryCell = new double[2];
    private double totalEnergyJoules = 0.0;
    /** Staged output EMF in volts (prime-mover current limit), read by the stamp. */
    private double stagedEmf = OUTPUT_VOLTAGE_RMS;

    /** Output breaker, opened by the frequency relay; the engine runs on without load. */
    private boolean breakerOpen;
    /** The breaker opened on a short circuit, not on another source. */
    private boolean shorted;
    private int shortTicks;

    private final RecoilEngine engine = new RecoilEngine();
    private int loopLevel;

    private final ElectricalElement element;

    private final OutletBank outlets = new OutletBank(this, 2);

    private final Motion motion = new Motion();

    public PortableGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.PORTABLE_GENERATOR_BLOCK_ENTITY, pos, state);
        this.element = new GeneratorElement(this::isActiveSource, this::isRunning, () -> stagedEmf, telemetryCell);
    }

    public void addFuel(int ticks) {
        this.stateArray[GeneratorElement.STATE_FUEL] = Math.max(0.0, this.stateArray[GeneratorElement.STATE_FUEL] + ticks);
        setChanged();
    }

    public double getRemainingFuelTicks() {
        return stateArray[GeneratorElement.STATE_FUEL];
    }

    /** The engine turns; for the first moments after it catches there is no output yet. */
    public boolean isRunning() {
        return engine.isOn() && isFuelled();
    }

    public boolean isFuelled() {
        return stateArray[GeneratorElement.STATE_FUEL] > 0.0;
    }

    public RecoilEngine engine() {
        return engine;
    }

    @Override
    public Loop loop() {
        return Loop.ENGINE;
    }

    @Override
    public int loopLevel() {
        return loopLevel;
    }

    public double getLastDeliveredCurrentAmps() {
        return telemetryCell[GeneratorElement.TELE_I];
    }

    public double getLastDeliveredPowerWatts() {
        return telemetryCell[GeneratorElement.TELE_P];
    }

    public double getTotalEnergyJoules() {
        return totalEnergyJoules;
    }

    public double getTemperatureCelsius() {
        return stateArray[GeneratorElement.STATE_TEMP];
    }

    public Direction getOutputFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(PortableGeneratorBlock.FACING)) {
            return state.getValue(PortableGeneratorBlock.FACING);
        }
        return Direction.NORTH;
    }

    public BlockPos getOutputPos() {
        return worldPosition.relative(getOutputFacing());
    }

    public void tick(ServerLevel world) {
        tickElectrical(world);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.NEUTRAL, TerminalRole.LIVE};
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos back = worldPosition.relative(readFacing().getOpposite());
        return new BlockPos[]{back, back};
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, PortableGeneratorBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return GeneratorElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        GeneratorElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (breakerOpen) {
            return shorted ? DeviceFault.SHORT_CIRCUIT : DeviceFault.TRIPPED;
        }
        return isRunning() ? DeviceFault.NONE : DeviceFault.NOT_RUNNING;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return GeneratorElement.isActiveSource(isRunning() && engine.isUpToSpeed() && !breakerOpen);
    }

    @Override
    public boolean isACSource() {
        return true;
    }

    @Override
    public void onFrequencyClash() {
        breakerOpen = true;
        setChanged();
    }

    public boolean isBreakerOpen() {
        return breakerOpen;
    }

    public boolean isShorted() {
        return shorted;
    }

    public void closeBreaker() {
        breakerOpen = false;
        shorted = false;
        setChanged();
    }

    /** An engine that runs nearly unloaded soots up, so it keeps a share of the load. */
    @Override
    public double headroomWatts() {
        return RATED_POWER_WATTS - getLastDeliveredPowerWatts();
    }

    @Override
    public double spareLoadWatts() {
        return getLastDeliveredPowerWatts() - MIN_LOAD_SHARE * RATED_POWER_WATTS;
    }

    @Override
    public double outputFrequencyHz() {
        return GeneratorElement.OUTPUT_FREQUENCY_HZ;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        if (world != null) {
            engine.tick(world, worldPosition, isFuelled());
        }
        // Stage the prime-mover limit from the previously solved operating
        // point before the kernel builds the next system.
        double teleI = telemetryCell[GeneratorElement.TELE_I];
        double teleP = telemetryCell[GeneratorElement.TELE_P];
        double teleV = teleI > 1e-6 ? teleP / teleI : 0.0;
        boolean running = isRunning();
        if (!breakerOpen && ShortCircuit.across(teleV, teleI, OUTPUT_VOLTAGE_RMS, SURGE_POWER_WATTS / OUTPUT_VOLTAGE_RMS)) {
            if (++shortTicks >= ShortCircuit.CONFIRM_TICKS) {
                breakerOpen = true;
                shorted = true;
                ShortCircuitEffects.spark(world, worldPosition);
                setChanged();
            }
        } else {
            shortTicks = 0;
        }
        stagedEmf = GeneratorElement.stageEmf(isActiveSource(), teleV, teleI);
        if (!isActiveSource()) {
            telemetryCell[GeneratorElement.TELE_I] = 0.0;
            telemetryCell[GeneratorElement.TELE_P] = 0.0;
        } else {
            double p = telemetryCell[GeneratorElement.TELE_P];
            if (p > 0.0) {
                this.totalEnergyJoules += p * GridConstants.DT;
            }
        }
        if (world != null) {
            BlockState cached = getBlockState();
            if (cached.hasProperty(PortableGeneratorBlock.RUNNING)
                    && cached.getValue(PortableGeneratorBlock.RUNNING) != running) {
                world.setBlock(worldPosition, cached.setValue(PortableGeneratorBlock.RUNNING, running),
                    BLOCKSTATE_UPDATE_FLAGS);
            }
            int next = isRunning() && engine.isUpToSpeed()
                ? LoopingDevice.level(telemetryCell[GeneratorElement.TELE_P] / RATED_POWER_WATTS) : 0;
            if (next != loopLevel && (next == 0 || loopLevel == 0 || LoopingDevice.isDue(this))) {
                loopLevel = next;
                LoopingDevice.send(this);
            }
        }
    }

    public void writeStateData(CompoundTag view) {
        engine.save(view);
        view.putInt("loop_level", loopLevel);
        view.putBoolean("breaker_open", breakerOpen);
        view.putBoolean("shorted", shorted);
        GeneratorElement.writeNbt(view, stateArray[GeneratorElement.STATE_TEMP], stateArray[GeneratorElement.STATE_FUEL],
            totalEnergyJoules);
    }

    public void readStateData(CompoundTag view) {
        GeneratorElement.assignState(stateArray, GeneratorElement.readNbtState(view));
        engine.load(view);
        this.loopLevel = view.getInt("loop_level");
        this.breakerOpen = NbtAccess.getBoolean(view, "breaker_open", false);
        this.shorted = NbtAccess.getBoolean(view, "shorted", false);
        this.totalEnergyJoules = GeneratorElement.readNbtTotalEnergy(view);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        outlets.save(view);
        writeStateData(view);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        outlets.load(view);
        readStateData(view);
    }

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    @Override
    public Direction outletSide() {
        return readFacing();
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return DeviceAdapter.modelPoint(outletSide(), outlet == 0 ? 10.1 : 5.9, 3.7, PortableGeneratorBlock.PANEL);
    }

    @Override
    public int outletNode(int outlet, int pin) {
        return 1 - pin;
    }

    @Override
    public OutletHost outlets() {
        return this;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Motion motion() {
        return motion;
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        if (id != Motion.STROKE) {
            return super.triggerEvent(id, parameter);
        }
        if (level != null && level.isClientSide()) {
            motion.stroke(level.getGameTime(), RecoilEngine.PULL_SPEED);
        }
        return true;
    }
}
