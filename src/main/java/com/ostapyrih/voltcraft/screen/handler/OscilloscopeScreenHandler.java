package com.ostapyrih.voltcraft.screen.handler;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.item.tool.OscilloscopeItem;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Sends a {@link ScopeReading} to the screen four times a second. */
public class OscilloscopeScreenHandler extends AbstractContainerMenu {
    public static final int DRAIN_TICKS = 20;
    private static final int SAMPLE_TICKS = 5;
    private static final int COUNT = 0;
    private static final int AMPS = 1;
    private static final int LAG = 2;
    private static final int HZ = 3;
    private static final int DISTORTION = 4;
    private static final int CREST = 5;
    private static final int RIPPLE = 6;
    private static final int VOLTS = 7;
    private static final int ANGLES = 10;
    private static final int TEMPERATURE = 13;
    private static final int VALUES = 14;

    /** A slot carries 16 bits, so every value takes two. */
    private final ContainerData data = new SimpleContainerData(2 * VALUES);
    @Nullable
    private final Supplier<ScopeReading> probe;
    private final ItemStack tool;
    private final Player player;
    private int ticks;
    private boolean on = true;

    public OscilloscopeScreenHandler(int syncId, Inventory inventory) {
        this(syncId, inventory, null, ItemStack.EMPTY);
    }

    public OscilloscopeScreenHandler(int syncId, Inventory inventory, @Nullable Supplier<ScopeReading> probe, ItemStack tool) {
        super(VoltcraftScreenHandlers.OSCILLOSCOPE_SCREEN_HANDLER, syncId);
        this.probe = probe;
        this.tool = tool;
        this.player = inventory.player;
        addDataSlots(data);
    }

    @Override
    public void broadcastChanges() {
        if (probe != null) {
            if (ticks % DRAIN_TICKS == 0 && tool.getItem() instanceof OscilloscopeItem scope) {
                on = scope.run(player, tool, DRAIN_TICKS);
            }
            if (ticks++ % SAMPLE_TICKS == 0) {
                ScopeReading reading = probe.get();
                on &= reading != null;
                if (reading != null) {
                    show(reading);
                }
            }
        }
        super.broadcastChanges();
    }

    private void show(ScopeReading reading) {
        set(COUNT, reading.volts().size());
        set(AMPS, reading.amps().magnitude());
        set(LAG, reading.lag());
        set(HZ, reading.frequencyHz());
        set(DISTORTION, reading.waveform().distortion());
        set(CREST, reading.waveform().crestFactor());
        set(RIPPLE, reading.waveform().ripple());
        set(TEMPERATURE, reading.temperatureC());
        Complex first = reading.volts().getFirst();
        for (int i = 0; i < reading.volts().size(); i++) {
            Complex volts = reading.volts().get(i);
            boolean dc = reading.frequencyHz() <= 0.0;
            set(VOLTS + i, dc ? volts.re : volts.magnitude());
            set(ANGLES + i, dc ? 0.0 : volts.phase() - first.phase());
        }
    }

    private void set(int index, double value) {
        int bits = Float.floatToIntBits((float) value);
        data.set(2 * index, bits >> 16);
        data.set(2 * index + 1, (short) bits);
    }

    private double get(int index) {
        return Float.intBitsToFloat(data.get(2 * index) << 16 | data.get(2 * index + 1) & 0xFFFF);
    }

    /** What the screen draws; null before the first sample arrives. The first voltage has angle 0. */
    @Nullable
    public ScopeReading reading() {
        int count = (int) get(COUNT);
        if (count < 1 || count > 3) {
            return null;
        }
        List<Complex> volts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            volts.add(get(HZ) > 0.0 ? Complex.polar(get(VOLTS + i), get(ANGLES + i)) : new Complex(get(VOLTS + i), 0.0));
        }
        return new ScopeReading(volts, Complex.polar(get(AMPS), -get(LAG)), get(HZ), new Waveform(get(DISTORTION), get(CREST), get(RIPPLE)),
            get(TEMPERATURE));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return on && (player.getMainHandItem() == tool || player.getOffhandItem() == tool);
    }
}
