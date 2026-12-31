package com.ostapyrih.voltcraft.block.entity.generation;

import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.api.device.PlugType;
import net.minecraft.server.level.ServerLevel;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.generation.ThreePhaseGeneratorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;

public class ThreePhaseGeneratorBlockEntity extends ElectricalBlockEntity implements OutletHost, LoopingDevice, Motion.Moving {
    public static final double LINE_VOLTS = 230.0;
    public static final double RATED_WATTS = 6000.0;
    /** Per line, 20% above rating. */
    public static final double MAX_AMPS = 1.2 * RATED_WATTS / (3.0 * LINE_VOLTS);
    /** A bigger engine wastes less than the 18% of the portable set. */
    private static final double EFFICIENCY = 0.25;
    /** The red socket in the middle. */
    private static final int CEE_OUTLET = 1;
    /** Terminals of L1, neutral, L2 and L3. */
    private static final int[] CEE_NODES = {0, 1, 2, 4};
    private static final double IDLE_SHARE = 0.25;
    /** One coal burns 1600 ticks in a furnace and holds 27.9 MJ. */
    private static final double JOULES_PER_BURN_TICK = 27.9e6 / 1600.0;

    /** Seconds of game time left at full load. */
    private double fuelSeconds;

    private final RecoilEngine engine = new RecoilEngine();
    private int loopLevel;

    /** L1, all three lines, L3. */
    private final OutletBank outlets = new OutletBank(this, 3);

    private final Motion motion = new Motion();

    public ThreePhaseGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.THREE_PHASE_GENERATOR_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.output(OutputSpec.ac(() -> isRunning() && engine.isUpToSpeed() ? LINE_VOLTS : 0.0, () -> MAX_AMPS).internalResistance(0.15)
            .threePhase(RelativeSide.BACK, RelativeSide.BACK, RelativeSide.BACK, RelativeSide.BACK));
    }

    @Override
    protected void electricalTick() {
        double load = Math.min(1.0, getElectricalDevice().output().reading().watts() / RATED_WATTS);
        if (isRunning()) {
            fuelSeconds = Math.max(0.0, fuelSeconds - (IDLE_SHARE + (1.0 - IDLE_SHARE) * load) * VoltcraftApi.TICK_SECONDS);
            setChanged();
        }
        if (level instanceof ServerLevel world) {
            engine.tick(world, worldPosition, isFuelled());
            int next = isRunning() && engine.isUpToSpeed() ? LoopingDevice.level(load) : 0;
            if (next != loopLevel && (next == 0 || loopLevel == 0 || LoopingDevice.isDue(this))) {
                loopLevel = next;
                LoopingDevice.send(this);
            }
        }
        BlockState state = getBlockState();
        if (level != null && state.getValue(ThreePhaseGeneratorBlock.RUNNING) != isRunning()) {
            level.setBlock(worldPosition, state.setValue(ThreePhaseGeneratorBlock.RUNNING, isRunning()), 3);
        }
    }

    /** @return seconds at full load this fuel is worth */
    public double addFuel(int burnTicks) {
        double seconds = burnTicks * JOULES_PER_BURN_TICK * EFFICIENCY / (RATED_WATTS * VoltcraftApi.TIME_SCALE);
        fuelSeconds += seconds;
        setChanged();
        return seconds;
    }

    public boolean isRunning() {
        return engine.isOn() && isFuelled();
    }

    public boolean isFuelled() {
        return fuelSeconds > 0.0;
    }

    public RecoilEngine engine() {
        return engine;
    }

    @Override
    public Loop loop() {
        return Loop.BIG_ENGINE;
    }

    @Override
    public int loopLevel() {
        return loopLevel;
    }

    public String describeState() {
        List<PortReading> lines = getElectricalDevice().output().lines();
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "Generator %s | Fuel: %.0fs | %.0f W / %.0f W",
            isRunning() ? "RUNNING" : isFuelled() ? "STOPPED" : "STOPPED (EMPTY)", fuelSeconds, getElectricalDevice().output().reading().watts(), RATED_WATTS));
        for (int i = 0; i < lines.size(); i++) {
            text.append(String.format(Locale.ROOT, " | L%d %.1f A", i + 1, lines.get(i).amps()));
        }
        return text.toString();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        outlets.save(tag);
        engine.save(tag);
        tag.putInt("loop_level", loopLevel);
        tag.putDouble("fuel_seconds", fuelSeconds);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        outlets.load(tag);
        engine.load(tag);
        loopLevel = tag.getInt("loop_level");
        fuelSeconds = tag.getDouble("fuel_seconds");
    }

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    @Override
    public Direction outletSide() {
        return getBlockState().getValue(ThreePhaseGeneratorBlock.FACING);
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return DeviceAdapter.modelPoint(outletSide(), 12.4 - 4.4 * outlet, 6.8, ThreePhaseGeneratorBlock.PANEL);
    }

    @Override
    public PlugType outletType(int outlet) {
        return outlet == CEE_OUTLET ? PlugType.CEE_16 : PlugType.SCHUKO;
    }

    @Override
    public int outletNode(int outlet, int pin) {
        return outlet == CEE_OUTLET ? CEE_NODES[pin] : 2 * outlet + pin;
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
