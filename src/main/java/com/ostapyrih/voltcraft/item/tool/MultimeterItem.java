package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.block.wiring.FixtureBlockEntity;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.api.item.CellSize;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Right-click measures a wire or a device, sneak + right-click opens the battery compartment. */
public class MultimeterItem extends InstrumentItem {
    /** A handheld meter measured at 3.5 mA from 2.6 V; it draws more current as the cells run down. */
    private static final double SUPPLY_WATTS = 0.0091;
    /** Runs on until the pair is nearly spent, about 1 V per cell. */
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.AA, 2, SUPPLY_WATTS, 2.0);
    /** The meter switches itself off 15 minutes of game time after the last measurement. */
    public static final double ON_SECONDS = 900.0;
    /** Input rating of a CAT III meter; above it the display shows OL. */
    private static final double MAX_VOLTS = 1000.0;

    public MultimeterItem(Properties settings) {
        super(settings, BAY);
    }

    @Override
    protected InteractionResult measureAt(ItemStack stack, UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!isMeasurable(level, pos)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world) {
            List<Component> lines = measure(world, player, stack, pos, context.getClickLocation());
            player.displayClientMessage(lines.getFirst(), true);
            lines.stream().skip(1).forEach(line -> player.displayClientMessage(line, false));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    static boolean isMeasurable(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof AbstractGridBlock || level.getBlockState(pos).getBlock() instanceof GroundRodBlock
            || level.getBlockEntity(pos) instanceof WireHost || GridDevices.of(level.getBlockEntity(pos)) != null;
    }

    /** First line for the display of the meter, the others explain what is wrong. Drains the cells. */
    public static List<Component> measure(ServerLevel world, Player player, ItemStack meter, BlockPos pos) {
        return measure(world, player, meter, pos, null);
    }

    public static List<Component> measure(ServerLevel world, Player player, ItemStack meter, BlockPos pos, @Nullable Vec3 hit) {
        List<ItemStack> cells = BatteryBay.cells(meter);
        BatteryBaySpec.Status status = BatteryBay.status(cells, BAY, SUPPLY_WATTS, ON_SECONDS);
        if (status != BatteryBaySpec.Status.READY) {
            return List.of(Component.translatable(KEY + "bay." + status.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.RED));
        }
        Long last = meter.get(VoltcraftDataComponents.TOOL_USED_AT);
        double idle = last == null ? ON_SECONDS
            : Math.max(0.0, (world.getGameTime() - last) * GridConstants.DT * GridConstants.STORAGE_TIME_SCALE);
        // A measurement keeps the meter on for longer; a meter still on is not switched on again.
        BatteryBay.drain(meter, SUPPLY_WATTS, Math.min(ON_SECONDS, idle));
        meter.set(VoltcraftDataComponents.TOOL_USED_AT, world.getGameTime());
        GridManager grid = GridManager.get(world);
        KernelAttachedBlock device = world.getBlockEntity(pos) instanceof WireHost ? null : GridDevices.of(world.getBlockEntity(pos));
        if (device != null) {
            List<Component> lines = device(grid, device);
            addOpenSwitch(lines, grid, world, CircuitProbe.device(grid, device).stream().map(CircuitProbe.PortReading::fault).toList(), device.getTerminalPositions());
            lines.addAll(caseLines(world, pos));
            return lines;
        }
        CircuitProbe.Probe probe = CircuitProbe.probe(grid, world, pos, hit);
        List<Component> lines = new ArrayList<>(wire(grid, meter, probe));
        CircuitProbe.WireReading reading = CircuitProbe.wire(grid, probe);
        if (reading != null) {
            addOpenSwitch(lines, grid, world, List.of(reading.fault()), probe.node());
        }
        if (world.getBlockEntity(pos) instanceof FixtureBlockEntity) {
            addWetCase(lines, world, pos);
        }
        double ohms = world.getBlockEntity(pos) instanceof WiringBlockEntity wiring && wiring.runAt(hit) != null
            ? Earthing.ohms(grid, world, pos, wiring.runAt(hit)) : Earthing.ohms(grid, world, pos);
        if (ohms < Double.POSITIVE_INFINITY) {
            if (CircuitProbe.wire(grid, probe) == null) {
                lines.clear();
            }
            lines.add(earth(ohms));
        }
        return lines;
    }

    private static List<Component> wire(GridManager grid, ItemStack meter, @Nullable CircuitProbe.Probe probe) {
        CircuitProbe.WireReading wire = CircuitProbe.wire(grid, probe);
        if (wire == null) {
            return List.of(Component.translatable(KEY + "nothing").withStyle(ChatFormatting.GRAY));
        }
        PointReading point = wire.point();
        MutableComponent line = Component.literal(String.format(Locale.ROOT, "%s %s | %s A | %.0f \u00b0C",
            volts(wire.volts()), kind(point.frequencyHz(), wire.volts()), number(point.currentAmps()), point.temperatureC()));
        if (point.waveform().ripple() >= 0.0005) {
            line.append(" | ").append(Component.translatable(KEY + "ripple",
                String.format(Locale.ROOT, "%.1f", point.waveform().ripple() * 100.0)));
        }
        IslandContext island = grid.getIslandAt(probe.node());
        double toEarth = island != null ? island.voltsToSoil(island.nodeIndex().get(probe.node())) : Double.NaN;
        if (!Double.isNaN(toEarth)) {
            line.append(" | ").append(Component.translatable(KEY + "to_earth", volts(toEarth)));
        }
        BlockPos last = meter.get(VoltcraftDataComponents.PROBE_POINT);
        PointReading before = last != null && !last.equals(probe.node()) ? grid.readingAt(last) : null;
        if (before != null && before.circuit().equals(point.circuit())) {
            line.append(" | ").append(Component.translatable(KEY + "from_last", volts(point.voltsTo(before))));
        }
        meter.set(VoltcraftDataComponents.PROBE_POINT, probe.node());
        List<Component> lines = new ArrayList<>();
        lines.add(line.withStyle(ChatFormatting.AQUA));
        if (wire.fault() != DeviceFault.NONE) {
            lines.add(explain(wire.fault()));
        }
        return lines;
    }

    private static List<Component> device(GridManager grid, KernelAttachedBlock block) {
        List<CircuitProbe.PortReading> ports = CircuitProbe.device(grid, block);
        MutableComponent line = Component.empty();
        List<Component> faults = new ArrayList<>();
        for (int i = 0; i < ports.size(); i++) {
            CircuitProbe.PortReading port = ports.get(i);
            if (i > 0) {
                line.append(block.isTransformer() ? " \u2194 " : 2 * i == block.outputTerminal() ? " \u2192 " : " / ");
            }
            line.append(String.format(Locale.ROOT, "%s %s | %s A | ",
                volts(port.volts()), kind(port.frequencyHz(), port.volts()), number(port.amps())));
            line.append(Component.translatable(KEY + (port.watts() < -0.05 ? "gives" : "takes"), number(Math.abs(port.watts()))));
            if (port.fault() == DeviceFault.NONE) {
                continue;
            }
            Component reason = explain(port.fault());
            if (port.looseEnd() >= 0 && block.hasPlug()) {
                reason = Component.translatable(KEY + "unplugged").withStyle(ChatFormatting.GOLD);
            } else if (port.looseEnd() >= 0) {
                BlockPos d = block.getTerminalPositions()[port.looseEnd()].subtract(block.getBlockPos());
                Direction side = Direction.getNearest(d.getX(), d.getY(), d.getZ());
                reason = Component.translatable(KEY + "loose_end",
                    block.getTerminalRoles()[port.looseEnd()].text(), Component.translatable(KEY + "side." + side.getName()))
                    .withStyle(ChatFormatting.GOLD);
            }
            boolean threePhase = ports.size() > 2;
            faults.add(ports.size() < 2 ? reason
                : threePhase ? Component.literal("L" + (i % 3 + 1) + ": ").append(reason).withStyle(ChatFormatting.GOLD)
                : Component.translatable(KEY + (i == 0 ? "input" : "output"), reason).withStyle(ChatFormatting.GOLD));
        }
        double celsius = block.getTemperatureCelsius();
        if (!Double.isNaN(celsius)) {
            line.append(String.format(Locale.ROOT, " | %.0f \u00b0C", celsius));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(line.withStyle(ChatFormatting.AQUA));
        lines.addAll(faults);
        return lines;
    }

    private static Component earth(double ohms) {
        return Component.translatable(KEY + "earth", String.format(Locale.ROOT, "%.0f", ohms)).withStyle(ChatFormatting.GREEN);
    }

    private static void addWetCase(List<Component> lines, ServerLevel world, BlockPos pos) {
        ShockHazard.CaseFault fault = ShockHazard.caseFault(world, pos);
        if (fault != null) {
            lines.add((Double.isNaN(fault.volts()) ? Component.translatable(KEY + "wet_floating")
                : Component.translatable(KEY + "wet_case", volts(fault.volts()))).withStyle(ChatFormatting.GOLD));
        }
    }

    /** Where nothing flows, an open switch on the way is most often the reason. */
    private static void addOpenSwitch(List<Component> lines, GridManager grid, ServerLevel world, List<DeviceFault> faults, BlockPos... nodes) {
        if (faults.stream().noneMatch(fault -> fault == DeviceFault.NO_RETURN_PATH || fault == DeviceFault.NO_VOLTAGE)) {
            return;
        }
        for (BlockPos node : nodes) {
            BlockPos open = CircuitProbe.openSwitch(grid, world, node);
            if (open != null) {
                lines.add(Component.translatable(KEY + "open_switch", world.getBlockState(open).getBlock().getName(),
                    open.getX() + " " + open.getY() + " " + open.getZ()).withStyle(ChatFormatting.GOLD));
                return;
            }
        }
    }

    private static List<Component> caseLines(ServerLevel world, BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        double ohms = Earthing.ohms(GridManager.get(world), world, pos);
        if (ohms < Double.POSITIVE_INFINITY) {
            lines.add(earth(ohms));
        }
        addWetCase(lines, world, pos);
        KernelAttachedBlock device = GridDevices.of(world.getBlockEntity(pos));
        if (device != null && device.bondedTerminal() >= 0 && ohms == Double.POSITIVE_INFINITY) {
            lines.add(Component.translatable(KEY + "floating").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Component explain(DeviceFault fault) {
        return Component.translatable(KEY + "fault." + fault.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GOLD);
    }

    private static String kind(double frequencyHz, double volts) {
        return frequencyHz > 0.0 ? String.format(Locale.ROOT, "AC %.0f Hz", frequencyHz) : volts > 0.0 ? "DC" : "";
    }

    private static String volts(double volts) {
        return volts > MAX_VOLTS ? "OL V" : number(volts) + " V";
    }

    /** Four digits, like the display of a 6000-count meter. */
    public static String number(double value) {
        int decimals = value < 9.9995 ? 3 : value < 99.995 ? 2 : value < 999.95 ? 1 : 0;
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
