package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.entity.switchgear.ProtectionEvents;
import com.ostapyrih.voltcraft.item.PanelModuleItem;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.simulation.electrical.BreakerElement;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.ProtectiveDevice;
import com.ostapyrih.voltcraft.simulation.grid.Selectivity;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The devices on the rails of a modular panel. Those of one chain follow each other; without any the chain is not joined. */
public class ModularPanelBlockEntity extends FixtureBlockEntity implements ProtectiveDevice, ElectricalElement, Adjustable {
    private static final int CHAINS = 1 + ModularPanelBlock.GROUPS;
    private static final int TICKS_PER_SECOND = 20;
    private static final double[] NO_STATE = {};
    private static final String KEY_PLACES = "places";

    /** One place on a rail. */
    static final class Place {
        @Nullable
        private PanelModule module;
        private boolean closed;
        /** Opened by itself. */
        private boolean tripped;
        private double load;
        private int lowVolts = 180;
        private int highVolts = 250;
        private int delaySeconds = 60;
        /** Ticks for which a relay has seen a good voltage. */
        private int goodTicks;
        private int shownVolts;

        @Nullable
        PanelModule module() {
            return module;
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            if (module != null) {
                tag.putString("module", module.name());
                tag.putBoolean("closed", closed);
                tag.putBoolean("tripped", tripped);
                if (module == PanelModule.VOLTAGE_RELAY) {
                    tag.putInt("low", lowVolts);
                    tag.putInt("high", highVolts);
                    tag.putInt("delay", delaySeconds);
                    tag.putInt("good", goodTicks);
                    tag.putInt("volts", shownVolts);
                }
            }
            return tag;
        }

        private static Place load(CompoundTag tag) {
            Place place = new Place();
            place.module = Arrays.stream(PanelModule.values()).filter(module -> module.name().equals(tag.getString("module"))).findFirst().orElse(null);
            place.closed = tag.getBoolean("closed");
            place.tripped = tag.getBoolean("tripped");
            if (place.module == PanelModule.VOLTAGE_RELAY) {
                place.lowVolts = tag.getInt("low");
                place.highVolts = tag.getInt("high");
                place.delaySeconds = tag.getInt("delay");
                place.goodTicks = tag.getInt("good");
                place.shownVolts = tag.getInt("volts");
            }
            return place;
        }
    }

    private final Place[] places;
    private final double[] amps = new double[CHAINS];
    /** Resistance of each chain; infinite while it is open or empty. */
    private final double[] ohms = new double[CHAINS];
    private final Selectivity selectivity = new Selectivity(CHAINS);

    public ModularPanelBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.MODULAR_PANEL, pos, state);
        places = new Place[panel().places()];
        Arrays.setAll(places, i -> new Place());
        joinChains();
    }

    private void joinChains() {
        Arrays.fill(ohms, Double.POSITIVE_INFINITY);
        for (int i = 0; i < CHAINS; i++) {
            List<Place> devices = chain(i);
            if (!devices.isEmpty() && devices.stream().allMatch(device -> device.closed)) {
                ohms[i] = BreakerElement.R_CLOSED_OHM * devices.size();
            }
        }
    }

    public ModularPanelBlock panel() {
        return (ModularPanelBlock) block();
    }

    @Nullable
    public PanelModule module(int place) {
        return places[place].module;
    }

    public boolean isClosed(int place) {
        return places[place].closed;
    }

    public boolean isTripped(int place) {
        return places[place].tripped;
    }

    /** What the window of a relay shows: the voltage, or the seconds until it closes. */
    public String display(int place) {
        Place relay = places[place];
        return relay.closed || relay.goodTicks == 0 ? Integer.toString(relay.shownVolts) : "-" + secondsLeft(relay);
    }

    /** Seconds until the relay closes; 0 while it is closed or the voltage is bad. */
    public int secondsLeft(int place) {
        return places[place].closed || places[place].goodTicks == 0 ? 0 : secondsLeft(places[place]);
    }

    private static int secondsLeft(Place relay) {
        return (relay.delaySeconds * TICKS_PER_SECOND - relay.goodTicks + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
    }

    public int shownVolts(int place) {
        return places[place].shownVolts;
    }

    /** Current through the main devices (0) or a group (1 to 3). */
    public double amps(int chain) {
        return amps[chain];
    }

    /** Puts a device on the rail, switched on; a relay looks at the voltage first. */
    public boolean insert(int place, PanelModule module) {
        if (places[place].module != null) {
            return false;
        }
        places[place] = new Place();
        places[place].module = module;
        places[place].closed = module != PanelModule.VOLTAGE_RELAY;
        changed();
        return true;
    }

    @Nullable
    public PanelModule take(int place) {
        PanelModule module = places[place].module;
        places[place] = new Place();
        changed();
        return module;
    }

    List<Place> takeAll() {
        List<Place> out = List.of(places.clone());
        Arrays.setAll(places, i -> new Place());
        joinChains();
        return out;
    }

    /** Devices of the smaller panel that hung here go to the first places of the same chain. */
    void takeOver(List<Place> devices) {
        int columns = devices.size() / 2;
        for (int i = 0; i < devices.size(); i++) {
            int target = i < columns ? i : panel().columns() + (i - columns) * (panel().columns() / columns);
            places[target] = devices.get(i);
        }
        changed();
    }

    public void toggle(int place) {
        Place device = places[place];
        device.closed = !device.closed;
        device.load = 0.0;
        if (device.tripped) {
            device.tripped = false;
            ProtectionEvents.post(level, worldPosition, false);
        }
        changed();
    }

    private void changed() {
        joinChains();
        setChanged();
        if (level instanceof ServerLevel world) {
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private List<Place> chain(int chain) {
        List<Place> out = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            if (places[i].module != null && panel().chainOf(i) == chain) {
                out.add(places[i]);
            }
        }
        return out;
    }

    private boolean isChainClosed(int chain) {
        return ohms[chain] < Double.POSITIVE_INFINITY;
    }

    /** Whether a device of the main rail has opened by itself. */
    public boolean isMainTripped() {
        return chain(0).stream().anyMatch(device -> device.tripped);
    }

    @Override
    public ElectricalElement getElement() {
        return this;
    }

    /** The last pair only touches the neutral, so that relays can measure against it. */
    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos[] out = new BlockPos[2 * CHAINS + 2];
        for (int i = 0; i < CHAINS; i++) {
            out[2 * i] = WireNodes.host(worldPosition, i == 0 ? PanelBlock.SUPPLY : PanelBlock.BUS);
            out[2 * i + 1] = WireNodes.host(worldPosition, i == 0 ? PanelBlock.BUS : PanelBlock.GROUPS + i - 1);
        }
        out[2 * CHAINS] = WireNodes.host(worldPosition, PanelBlock.NEUTRAL);
        out[2 * CHAINS + 1] = out[2 * CHAINS];
        return out;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        TerminalRole[] roles = new TerminalRole[2 * CHAINS + 2];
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
        return first / 2 < CHAINS && !isChainClosed(first / 2);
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
        return 2 * CHAINS + 2;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        for (int i = 0; i < CHAINS; i++) {
            if (isChainClosed(i)) {
                Stamps.admittance(y, terminals[2 * i], terminals[2 * i + 1], new Complex(1.0 / ohms[i], 0.0));
            }
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        for (int i = 0; i < CHAINS; i++) {
            amps[i] = isChainClosed(i) ? vt[2 * i].sub(vt[2 * i + 1]).magnitude() / ohms[i] : 0.0;
        }
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        for (int i = 0; i < CHAINS; i++) {
            List<Place> devices = chain(i);
            Place first = firstToTrip(devices, amps[i]);
            for (Place device : devices) {
                device.load = device.closed ? device.module.nextLoad(device.load, amps[i], GridConstants.DT) : 0.0;
            }
            if (first != null && isChainClosed(i) && !selectivity.waits(world, this, i)) {
                trip(world, first);
            }
            tickRelays(world, devices, i);
        }
    }

    /** The device of a chain that opens at this current: of several the one that needs the least. */
    @Nullable
    private static Place firstToTrip(List<Place> devices, double amps) {
        Place first = null;
        for (Place device : devices) {
            if (device.module.trips(device.module.nextLoad(device.load, amps, GridConstants.DT), amps)
                && (first == null || device.module.instantAmps() < first.module.instantAmps())) {
                first = device;
            }
        }
        return first;
    }

    private void trip(ServerLevel world, Place device) {
        device.closed = false;
        device.tripped = true;
        VoltcraftSounds.play(world, worldPosition, VoltcraftSounds.BREAKER_TRIP);
        ProtectionEvents.post(world, worldPosition, true);
        changed();
    }

    /** A relay sees the voltage as long as nothing before it on the rail is open. */
    private void tickRelays(ServerLevel world, List<Place> devices, int chain) {
        IslandContext island = GridManager.get(world).getIslandOf(this);
        if (island == null || !island.isSolved()) {
            // The network is being built anew: nothing is measured, but the waiting goes on.
            devices.stream().filter(relay -> relay.goodTicks > 0 && relay.goodTicks < relay.delaySeconds * TICKS_PER_SECOND - 1)
                .forEach(relay -> relay.goodTicks++);
            return;
        }
        boolean fed = true;
        for (Place relay : devices) {
            if (relay.module == PanelModule.VOLTAGE_RELAY) {
                tickRelay(world, relay, fed ? volts(island, chain) : 0.0);
            }
            fed &= relay.closed;
        }
    }

    private void tickRelay(ServerLevel world, Place relay, double volts) {
        int secondsBefore = secondsLeft(relay);
        boolean good = volts >= relay.lowVolts && volts <= relay.highVolts;
        boolean wasGood = relay.goodTicks > 0;
        relay.goodTicks = good ? Math.min(relay.goodTicks + 1, relay.delaySeconds * TICKS_PER_SECOND) : 0;
        if (relay.closed && !good) {
            relay.shownVolts = (int) Math.round(volts);
            trip(world, relay);
        } else if (!relay.closed && good && relay.goodTicks >= relay.delaySeconds * TICKS_PER_SECOND) {
            relay.closed = true;
            relay.tripped = false;
            VoltcraftSounds.play(world, worldPosition, VoltcraftSounds.BREAKER_SWITCH);
            ProtectionEvents.post(world, worldPosition, false);
            changed();
        } else if (wasGood != good || !relay.closed && good && secondsLeft(relay) != secondsBefore
            || world.getGameTime() % TICKS_PER_SECOND == 0 && relay.shownVolts != (int) Math.round(volts)) {
            relay.shownVolts = (int) Math.round(volts);
            changed();
        }
    }

    /** Between the beginning of a chain and the neutral; 0 while no wire leads to the neutral bar. */
    private double volts(IslandContext island, int chain) {
        double volts = island.voltsAcross(WireNodes.host(worldPosition, chain == 0 ? PanelBlock.SUPPLY : PanelBlock.BUS),
            WireNodes.host(worldPosition, PanelBlock.NEUTRAL));
        return Double.isNaN(volts) ? 0.0 : volts;
    }

    @Override
    public boolean wantsToTrip(int pair) {
        return pair < CHAINS && firstToTrip(chain(pair), amps[pair]) != null;
    }

    @Override
    public double leakageLimit(int pair) {
        return pair >= CHAINS ? 0.0 : chain(pair).stream().filter(device -> device.closed)
            .mapToDouble(device -> device.module.leakageAmps()).filter(limit -> limit > 0.0).min().orElse(0.0);
    }

    @Override
    public void tripByLeakage(ServerLevel world, int pair) {
        double limit = leakageLimit(pair);
        chain(pair).stream().filter(device -> device.closed && device.module.leakageAmps() > 0.0 && device.module.leakageAmps() == limit)
            .findFirst().ifPresent(device -> trip(world, device));
    }

    private static Component line(String key) {
        return Component.translatable("voltcraft.voltage_relay." + key);
    }

    @Override
    public Component settingsTitle(int part) {
        return Component.translatable(PanelModuleItem.of(PanelModule.VOLTAGE_RELAY).getDescriptionId());
    }

    @Override
    public List<Setting> settings(int part) {
        if (part < 0 || part >= places.length || places[part].module != PanelModule.VOLTAGE_RELAY) {
            return List.of();
        }
        Place relay = places[part];
        return List.of(new Setting(line("low"), Component.literal(relay.lowVolts + " V")),
            new Setting(line("high"), Component.literal(relay.highVolts + " V")),
            new Setting(line("delay"), Component.literal(relay.delaySeconds + " s")));
    }

    @Override
    public void adjust(int part, int setting, int steps) {
        Place relay = places[part];
        switch (setting) {
            case 0 -> relay.lowVolts = Math.clamp(relay.lowVolts + steps, 80, 210);
            case 1 -> relay.highVolts = Math.clamp(relay.highVolts + steps, 220, 300);
            default -> relay.delaySeconds = Math.clamp(relay.delaySeconds + 5L * steps, 5, 600);
        }
        changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Place place : places) {
            list.add(place.save());
        }
        tag.put(KEY_PLACES, list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ListTag list = tag.getList(KEY_PLACES, Tag.TAG_COMPOUND);
        for (int i = 0; i < places.length; i++) {
            places[i] = Place.load(list.getCompound(i));
        }
        joinChains();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }
}
