package com.ostapyrih.voltcraft.block.entity.generation;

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

public class ThreePhaseGeneratorBlockEntity extends ElectricalBlockEntity {
    public static final double LINE_VOLTS = 230.0;
    public static final double RATED_WATTS = 6000.0;
    /** Per line, 20% above rating. */
    public static final double MAX_AMPS = 1.2 * RATED_WATTS / (3.0 * LINE_VOLTS);
    /** A bigger engine wastes less than the 18% of the portable set. */
    private static final double EFFICIENCY = 0.25;
    private static final double IDLE_SHARE = 0.25;
    /** One coal burns 1600 ticks in a furnace and holds 27.9 MJ. */
    private static final double JOULES_PER_BURN_TICK = 27.9e6 / 1600.0;

    /** Seconds of game time left at full load. */
    private double fuelSeconds;

    public ThreePhaseGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.THREE_PHASE_GENERATOR_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.output(OutputSpec.ac(() -> isRunning() ? LINE_VOLTS : 0.0, () -> MAX_AMPS).internalResistance(0.15)
            .threePhase(RelativeSide.BACK, RelativeSide.LEFT, RelativeSide.RIGHT, RelativeSide.FRONT));
    }

    @Override
    protected void electricalTick() {
        boolean wasRunning = isRunning();
        if (wasRunning) {
            double load = Math.min(1.0, getElectricalDevice().output().reading().watts() / RATED_WATTS);
            fuelSeconds = Math.max(0.0, fuelSeconds - (IDLE_SHARE + (1.0 - IDLE_SHARE) * load) * VoltcraftApi.TICK_SECONDS);
            setChanged();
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
        return fuelSeconds > 0.0;
    }

    public String describeState() {
        List<PortReading> lines = getElectricalDevice().output().lines();
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "Generator %s | Fuel: %.0fs | %.0f W / %.0f W",
            isRunning() ? "RUNNING" : "STOPPED (EMPTY)", fuelSeconds, getElectricalDevice().output().reading().watts(), RATED_WATTS));
        for (int i = 0; i < lines.size(); i++) {
            text.append(String.format(Locale.ROOT, " | L%d %.1f A", i + 1, lines.get(i).amps()));
        }
        return text.toString();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("fuel_seconds", fuelSeconds);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuelSeconds = tag.getDouble("fuel_seconds");
    }
}
