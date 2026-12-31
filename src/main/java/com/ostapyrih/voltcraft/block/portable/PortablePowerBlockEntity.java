package com.ostapyrih.voltcraft.block.portable;

import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.device.SupplyPart;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.simulation.chemistry.CellPack;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.generation.SunInput;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A power bank or power station that stands somewhere: a battery with its charger, solar input, inverter and
 * ports in one case. While it hangs on the mains, its sockets run on the mains and the battery only fills up;
 * when they fail, nothing behind it notices.
 */
public class PortablePowerBlockEntity extends ElectricalBlockEntity implements OutletHost {
    private static final double CHARGER_EFFICIENCY = 0.92;
    private static final double SUN_EFFICIENCY = 0.95;
    private static final double OUTPUT_EFFICIENCY = 0.90;
    /** What the inverter of a station takes while something is plugged into its sockets. */
    private static final double INVERTER_IDLE_WATTS = 8.0;
    /** What one cord may carry. */
    private static final double MAX_MAINS_WATTS = 3600.0;
    /** An empty pack must fill this far before its outputs come on again. */
    private static final double RESTART_CHARGE = 0.02;
    private static final double SUN_NOMINAL_VOLTS = 12.0;
    private static final double USB_SIMPLE_WATTS = 9.0;
    private static final double USB_C_FROM_VOLTS = 7.0;
    private static final int STEP_TICKS = 10;
    private static final int SHOW_TICKS = 20;
    private static final int AGING_TICKS = 100;

    private final PortablePower model;
    private final OutletBank outlets;
    private final CellPack pack;
    private final Map<PlugType, SupplyPart> parts = new EnumMap<>(PlugType.class);
    @Nullable
    private final SunInput sun;
    private double sunSiemens;
    private boolean on;
    /** Energy that is still to go into the pack (positive) or out of it. */
    private double joules;
    private double chargeWanted;
    private double wattsIn;
    private double wattsOut;
    private int ticks;
    private long agedAt = -1L;
    private int shownCharge = -1;
    private int shownIn;
    private int shownOut;

    public PortablePowerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.PORTABLE_POWER, pos, state);
        this.model = ((PortablePowerBlock) state.getBlock()).model();
        this.outlets = new OutletBank(this, model.ports().size());
        this.pack = new CellPack(model.chemistry(), model.wattHours());
        this.sun = model.sun() == null ? null
            : new SunInput(model.sun().minVolts(), model.sun().maxVolts(), model.sun().maxAmps(), model.sun().maxWatts());
        for (PortablePower.Port port : model.ports()) {
            parts.computeIfAbsent(port.type(), type -> part(pos, type));
        }
    }

    private SupplyPart part(BlockPos pos, PlugType type) {
        int index = parts.size();
        return switch (type) {
            case SCHUKO -> SupplyPart.output(pos, index, OutputSpec.ac(() -> on ? PortablePower.MAINS_VOLTS : 0.0,
                () -> model.acWatts() / PortablePower.MAINS_VOLTS).internalResistance(0.1));
            case USB -> SupplyPart.output(pos, index, OutputSpec.dc(() -> on ? PortablePower.USB_VOLTS : 0.0, model::usbAmps)
                .internalResistance(0.05).ripple(0.02));
            case USB_C -> SupplyPart.output(pos, index, OutputSpec.dc(this::usbCVolts, () -> model.usbCAmps(Math.max(5.0, usbCVolts())))
                .internalResistance(0.05).ripple(0.02));
            case DC_12 -> SupplyPart.output(pos, index, OutputSpec.dc(() -> on ? PortablePower.CAR_VOLTS : 0.0, model::carAmps)
                .internalResistance(0.05).ripple(0.02));
            case SOLAR -> SupplyPart.input(pos, index, InputSpec.resistive(SUN_NOMINAL_VOLTS,
                () -> sunSiemens * SUN_NOMINAL_VOLTS * SUN_NOMINAL_VOLTS).dc());
            default -> throw new IllegalArgumentException("No such port: " + type);
        };
    }

    private double usbCVolts() {
        return on ? PowerAdapter.usbC(Math.min(model.usbCVolts(), outlets.wantedVolts(portOf(PlugType.USB_C)))) : 0.0;
    }

    private int portOf(PlugType type) {
        for (int i = 0; i < model.ports().size(); i++) {
            if (model.ports().get(i).type() == type) {
                return i;
            }
        }
        throw new IllegalArgumentException("No port " + type);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        double back = model.to()[2];
        InputSpec input = model.isStation()
            ? InputSpec.constantPower(PortablePower.MAINS_VOLTS, this::mainsDemand).ac().range(100.0, 250.0).plug(PlugType.SCHUKO).cordAt(11.0, 3.0, back)
            : InputSpec.constantPower(model.usbCVolts(), this::usbDemand).dc().range(4.3, 21.0).plug(PlugType.USB_C, PlugType.USB)
                .cordAt(8.0, 0.5 * model.to()[1], back);
        device.input(input).temperature(pack()::temperatureC);
    }

    /** The builder runs while the super constructor may still be busy, so the pack is asked for late. */
    private CellPack pack() {
        return pack;
    }

    public PortablePower model() {
        return model;
    }

    public CellPack battery() {
        return pack;
    }

    @Nullable
    public SupplyPart port(PlugType type) {
        return parts.get(type);
    }

    public double wattsIn() {
        return wattsIn;
    }

    public double wattsOut() {
        return wattsOut;
    }

    private boolean isUsed(PlugType type) {
        for (int i = 0; i < outlets.size(); i++) {
            if (model.ports().get(i).type() == type && (outlets.plug(i) != null || outlets.adapter(i) != null)) {
                return true;
            }
        }
        return false;
    }

    private double watts(PlugType type) {
        SupplyPart part = parts.get(type);
        return part != null && isUsed(type) ? part.watts() : 0.0;
    }

    /** What the outputs besides the sockets, and the inverter itself, take from the pack. */
    private double innerWatts() {
        return (watts(PlugType.USB) + watts(PlugType.USB_C) + watts(PlugType.DC_12)) / OUTPUT_EFFICIENCY
            + (isUsed(PlugType.SCHUKO) ? INVERTER_IDLE_WATTS : 0.0);
    }

    private double mainsDemand() {
        double rest = Math.max(0.0, innerWatts() + chargeWanted - watts(PlugType.SOLAR) * SUN_EFFICIENCY);
        return Math.min(MAX_MAINS_WATTS, watts(PlugType.SCHUKO) + Math.min(model.chargeWatts(), rest / CHARGER_EFFICIENCY));
    }

    private double usbDemand() {
        double most = getElectricalDevice().input().reading().volts() > USB_C_FROM_VOLTS ? model.chargeWatts() : USB_SIMPLE_WATTS;
        return Math.min(most, (innerWatts() + chargeWanted) / CHARGER_EFFICIENCY);
    }

    @Override
    protected void electricalTick() {
        if (!(level instanceof ServerLevel world)) {
            return;
        }
        parts.forEach((type, part) -> {
            if (!isUsed(type)) {
                part.clear();
            }
        });
        boolean powered = getElectricalDevice().input().isPowered();
        double supplied = powered ? getElectricalDevice().input().reading().watts() : 0.0;
        double sunWatts = watts(PlugType.SOLAR);
        double sockets = watts(PlugType.SCHUKO);
        // The mains feed the sockets directly; what is left goes through the charger.
        double through = Math.min(supplied, sockets);
        double in = (supplied - through) * CHARGER_EFFICIENCY + sunWatts * SUN_EFFICIENCY;
        double out = (sockets - through) / OUTPUT_EFFICIENCY + innerWatts();
        joules += (in - out) * GridConstants.DT;
        wattsIn = supplied + sunWatts;
        wattsOut = sockets + watts(PlugType.USB) + watts(PlugType.USB_C) + watts(PlugType.DC_12);
        if (sun != null) {
            SupplyPart lead = parts.get(PlugType.SOLAR);
            sunSiemens = isUsed(PlugType.SOLAR) ? sun.next(lead.volts(), lead.amps(), (chargeWanted + out) / SUN_EFFICIENCY) : 0.0;
        }
        if (++ticks % STEP_TICKS == 0) {
            step(world);
            on = powered || !pack.isFrozen() && pack.charge() > (on ? 0.0 : RESTART_CHARGE);
        }
        if (ticks % SHOW_TICKS == 0) {
            show(world);
        }
        if (ticks % AGING_TICKS == 0) {
            age(world.getGameTime());
        }
    }

    private void step(ServerLevel world) {
        double seconds = STEP_TICKS * GridConstants.DT;
        double air = AmbientTemperature.now(world, worldPosition);
        double limit = model.chargeWatts() + (model.sun() != null ? model.sun().maxWatts() : 0.0);
        if (joules >= 0.0) {
            pack.charge(joules, seconds, limit, air);
            joules = 0.0;
        } else {
            // What an empty pack could not give is paid back before it fills up again.
            joules = -pack.discharge(-joules, seconds, air);
        }
        chargeWanted = pack.wantedWatts(limit);
        setChanged();
    }

    private void age(long now) {
        if (agedAt >= 0L && agedAt <= now) {
            pack.selfDischarge(CellCare.kept(model.chemistry(), now - agedAt));
        }
        agedAt = now;
    }

    /** Tells players nearby what the display shows, when that changed. */
    private void show(ServerLevel world) {
        int charge = (int) Math.round(pack.charge() * 100.0);
        int in = (int) Math.round(wattsIn);
        int out = (int) Math.round(wattsOut);
        if (charge != shownCharge || in != shownIn || out != shownOut) {
            shownCharge = charge;
            shownIn = in;
            shownOut = out;
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** What the display shows, in percent and watts. */
    public int shownCharge() {
        return Math.max(0, shownCharge);
    }

    public int shownIn() {
        return shownIn;
    }

    public int shownOut() {
        return shownOut;
    }

    /** Closes the breaker of the sockets again. False when it was closed. */
    public boolean resetSockets() {
        SupplyPart sockets = parts.get(PlugType.SCHUKO);
        if (sockets == null || !sockets.isTripped()) {
            return false;
        }
        sockets.reset();
        setChanged();
        return true;
    }

    public Component status() {
        MutableComponent text = Component.translatable("block.voltcraft.portable_power.status", percent(pack.charge()),
            whole(pack.wattHours()), whole(wattsIn), whole(wattsOut));
        SupplyPart lead = parts.get(PlugType.SOLAR);
        String trouble = pack.isTooColdToCharge() ? "cold" : lead == null || !isUsed(PlugType.SOLAR) ? null
            : lead.volts() > sun.maxVolts() ? "sun_volts" : lead.volts() < -1.0 ? "sun_reversed" : null;
        trouble = parts.containsKey(PlugType.SCHUKO) && parts.get(PlugType.SCHUKO).isTripped() ? "tripped" : trouble;
        return trouble == null ? text : text.append(" ").append(Component.translatable("block.voltcraft.portable_power." + trouble));
    }

    static String percent(double share) {
        return whole(100.0 * share);
    }

    private static String whole(double value) {
        return String.format(Locale.ROOT, "%.0f", value);
    }

    // ==================== OutletHost ====================

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    private Direction facing() {
        return getBlockState().getValue(PortablePowerBlock.FACING);
    }

    @Override
    public Direction outletSide() {
        return facing();
    }

    @Override
    public Direction outletSide(int outlet) {
        return model.ports().get(outlet).isBehind() ? facing().getOpposite() : facing();
    }

    @Override
    public boolean isClickedFromAnySide() {
        return !model.isStation();
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        PortablePower.Port port = model.ports().get(outlet);
        return DeviceAdapter.modelPoint(facing(), port.x(), port.y(), port.isBehind() ? model.to()[2] : model.from()[2]);
    }

    @Override
    public double outletRadius(int outlet) {
        return model.ports().get(outlet).radius() / 16.0;
    }

    @Override
    public PlugType outletType(int outlet) {
        return model.ports().get(outlet).type();
    }

    @Override
    public List<? extends KernelAttachedBlock> parts() {
        return parts.entrySet().stream().filter(entry -> isUsed(entry.getKey())).map(Map.Entry::getValue).toList();
    }

    @Override
    public BlockPos partPin(int outlet, int pin) {
        return parts.get(outletType(outlet)).getTerminalPositions()[pin];
    }

    // ==================== Saving ====================

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        outlets.save(tag);
        tag.putDouble("charge", pack.charge());
        tag.putDouble("health", pack.health());
        tag.putDouble("temperature", pack.temperatureC());
        tag.putDouble("joules", joules);
        tag.putBoolean("on", on);
        tag.putLong("aged_at", agedAt);
        tag.putBoolean("sockets_tripped", parts.containsKey(PlugType.SCHUKO) && parts.get(PlugType.SCHUKO).isTripped());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        outlets.load(tag);
        if (tag.contains("charge")) {
            pack.set(tag.getDouble("charge"), tag.getDouble("health"), tag.getDouble("temperature"));
            joules = tag.getDouble("joules");
            on = tag.getBoolean("on");
            agedAt = tag.getLong("aged_at");
        }
        if (parts.containsKey(PlugType.SCHUKO)) {
            parts.get(PlugType.SCHUKO).setTripped(tag.getBoolean("sockets_tripped"));
        }
        if (tag.contains("shown")) {
            int[] shown = tag.getIntArray("shown");
            shownCharge = shown[0];
            shownIn = shown[1];
            shownOut = shown[2];
        }
    }

    /** Taken up and put down again, it is as full, as worn and as warm as before. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(VoltcraftDataComponents.BATTERY_CHARGE, pack.charge());
        components.set(VoltcraftDataComponents.BATTERY_HEALTH, pack.health());
        components.set(VoltcraftDataComponents.BATTERY_TEMPERATURE, pack.temperatureC());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        pack.set(input.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE, model.chemistry().getFactoryCharge()),
            input.getOrDefault(VoltcraftDataComponents.BATTERY_HEALTH, 1.0),
            input.getOrDefault(VoltcraftDataComponents.BATTERY_TEMPERATURE, GridConstants.AMBIENT_C));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putIntArray("shown", new int[]{(int) Math.round(pack.charge() * 100.0), shownIn, shownOut});
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
