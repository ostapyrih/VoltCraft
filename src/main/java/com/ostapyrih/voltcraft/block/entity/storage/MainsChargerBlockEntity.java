package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Smart charger for battery blocks on 230 V: constant current up to its rating, then the full voltage of the
 * pack until the current has tapered off, then the float voltage. It reads the kind of pack from its BMS and
 * the number of packs in series from the voltage it finds, so there is nothing to set.
 */
public class MainsChargerBlockEntity extends ElectricalBlockEntity {
    public static final double MAX_WATTS = 1500.0;
    public static final double MAX_AMPS = 50.0;
    /** Four full lead-acid blocks in series need 57.6 V. */
    public static final double MAX_VOLTS = 60.0;
    public static final double EFFICIENCY = 0.92;
    public static final double IDLE_WATTS = 5.0;
    private static final double OUTPUT_OHMS = 0.05;
    /** Below 1 the voltage at the pack never exceeds the setpoint, so the current tapers to zero. */
    private static final double DROP_COMPENSATION = 0.8;
    /** Soft start, so that a generator can follow. */
    private static final double AMPS_PER_TICK = 1.0;
    private static final double DEAD_VOLTS = 1.0;
    private static final double RIPPLE = 0.02;
    private static final double FULL = 0.999;
    private static final double RECHARGE = 0.95;
    private static final int SHORT_PAUSE_TICKS = 40;

    public enum Status { NO_SUPPLY, NO_BATTERY, REVERSED, TOO_MANY_VOLTS, SHORT_CIRCUIT, CHARGING, FULL }

    private Status status = Status.NO_SUPPLY;
    private double volts;
    private double amps;
    private double charge;
    private boolean floating;
    private int shortTicks;

    public MainsChargerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.MAINS_CHARGER_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.constantPower(230.0, this::inputWatts).ac().range(180.0, 253.0).plug(PlugType.SCHUKO).cordAt(8.0, 4.0, DeviceOutlines.CHARGER_BACK));
        device.output(OutputSpec.dc(() -> volts, () -> amps).internalResistance(OUTPUT_OHMS).ripple(RIPPLE)
            .terminals(RelativeSide.FRONT, RelativeSide.FRONT));
    }

    private double inputWatts() {
        return IDLE_WATTS + output().watts() / EFFICIENCY;
    }

    public PortReading output() {
        return getElectricalDevice().output().reading();
    }

    public Status status() {
        return status;
    }

    /** Charge of the emptiest pack in [0, 1]. */
    public double charge() {
        return charge;
    }

    @Override
    protected void electricalTick() {
        status = nextStatus();
        if (status == Status.CHARGING || status == Status.FULL) {
            double limit = Math.min(MAX_AMPS, MAX_WATTS / Math.max(DEAD_VOLTS, output().volts()));
            amps = Math.min(limit, amps + AMPS_PER_TICK);
        } else {
            volts = amps = 0.0;
        }
    }

    private Status nextStatus() {
        ElectricalDevice device = getElectricalDevice();
        if (device.output().isLatched()) {
            if (++shortTicks < SHORT_PAUSE_TICKS) {
                return Status.SHORT_CIRCUIT;
            }
            device.output().reset();
        }
        shortTicks = 0;
        if (!device.input().isPowered()) {
            return Status.NO_SUPPLY;
        }
        double found = output().volts();
        double full = Double.POSITIVE_INFINITY;
        double hold = Double.POSITIVE_INFINITY;
        charge = 1.0;
        IslandContext island = level instanceof ServerLevel server
            ? GridManager.get(server).getIslandOf((KernelAttachedBlock) device) : null;
        if (island != null) {
            for (KernelAttachedBlock block : island.blocksInOutputCircuit(worldPosition)) {
                if (block instanceof StorageBank bank && bank.getNominalPackVoltage() > 0.0) {
                    double own = Math.abs(bank.getLastTerminalVoltage());
                    long stacked = own > DEAD_VOLTS ? Math.max(1, Math.round(found / own)) : 1;
                    // Of several packs the most delicate sets the voltage and the emptiest decides whether to go on.
                    full = Math.min(full, stacked * bank.getFullPackVoltage());
                    hold = Math.min(hold, stacked * bank.getFloatPackVoltage());
                    charge = Math.min(charge, bank.getStateOfCharge());
                }
            }
        }
        if (Double.isInfinite(full)) {
            return Status.NO_BATTERY;
        }
        if (found < -DEAD_VOLTS) {
            return Status.REVERSED;
        }
        if (full > MAX_VOLTS || found > MAX_VOLTS) {
            return Status.TOO_MANY_VOLTS;
        }
        floating = charge >= FULL || floating && charge >= RECHARGE;
        volts = (floating ? hold : full) + DROP_COMPENSATION * OUTPUT_OHMS * output().amps();
        return floating ? Status.FULL : Status.CHARGING;
    }
}
