package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.item.tool.MultimeterItem;
import com.ostapyrih.voltcraft.screen.handler.OscilloscopeScreenHandler;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.electrical.WaveShape;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Two periods of the voltage, up to three lines, and of the current, with the figures below. */
public class OscilloscopeScreen extends VoltcraftHandledScreen<OscilloscopeScreenHandler> {
    private static final String KEY = "item.voltcraft.oscilloscope_tablet.";
    private static final int PLOT_X = 10;
    private static final int PLOT_Y = 20;
    private static final int PLOT_WIDTH = 220;
    private static final int PLOT_HEIGHT = 100;
    private static final double PERIODS = 2.0;
    private static final int[] VOLT_COLORS = {0xFFFFD33D, 0xFF7EE787, 0xFFFF7B72};
    private static final int AMP_COLOR = 0xFF79C0FF;

    public OscilloscopeScreen(OscilloscopeScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 240;
        this.imageHeight = 162;
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        renderSlotWindow(context);
        int left = leftPos + PLOT_X;
        int top = topPos + PLOT_Y;
        context.fill(left, top, left + PLOT_WIDTH, top + PLOT_HEIGHT, 0xFF05080A);
        for (int i = 0; i <= 8; i++) {
            int x = left + i * (PLOT_WIDTH - 1) / 8;
            context.fill(x, top, x + 1, top + PLOT_HEIGHT, i == 0 ? 0xFF38404A : 0xFF16202A);
        }
        for (int i = 0; i <= 4; i++) {
            int y = top + i * (PLOT_HEIGHT - 1) / 4;
            context.fill(left, y, left + PLOT_WIDTH, y + 1, i == 2 ? 0xFF38404A : 0xFF16202A);
        }
        ScopeReading reading = menu.reading();
        if (reading == null) {
            return;
        }
        boolean ac = reading.frequencyHz() > 0.0;
        double crest = Math.max(Math.sqrt(2.0), reading.waveform().crestFactor());
        if (reading.amps().magnitude() > 0.005) {
            // Current of a resistive load has the shape of the voltage; it only comes later.
            double scale = scale(reading.amps().magnitude() * (ac ? crest : 1.0));
            plot(context, AMP_COLOR, turn -> ac
                ? reading.amps().magnitude() * WaveShape.ac(reading.waveform(), turn - reading.lag() / (2.0 * Math.PI)) / scale
                : reading.amps().magnitude() / scale);
        }
        double peak = 0.0;
        for (Complex volts : reading.volts()) {
            peak = Math.max(peak, volts.magnitude() * (ac ? crest : 1.0 + reading.waveform().ripple() / 2.0));
        }
        double scale = scale(peak);
        for (int line = 0; line < reading.volts().size(); line++) {
            Complex volts = reading.volts().get(line);
            double angle = volts.phase() / (2.0 * Math.PI);
            plot(context, VOLT_COLORS[line], turn -> (ac ? volts.magnitude() * WaveShape.ac(reading.waveform(), turn + angle)
                : volts.re * (1.0 + reading.waveform().ripple() * WaveShape.ripple(turn))) / scale);
        }
    }

    /** Full height of half the screen: the next of 1, 2, 5, 10, 20... above the peak. */
    private static double scale(double peak) {
        double decade = Math.pow(10.0, Math.floor(Math.log10(Math.max(peak, 1.0e-3))));
        for (double step : new double[]{1.0, 2.0, 5.0}) {
            if (peak <= step * decade) {
                return step * decade;
            }
        }
        return 10.0 * decade;
    }

    /** @param curve value from -1 to 1 at a time in periods */
    private void plot(GuiGraphics context, int color, DoubleUnaryOperator curve) {
        int left = leftPos + PLOT_X;
        int middle = topPos + PLOT_Y + PLOT_HEIGHT / 2;
        int last = 0;
        for (int x = 0; x < PLOT_WIDTH; x++) {
            double value = Math.clamp(curve.applyAsDouble(x * PERIODS / PLOT_WIDTH), -1.0, 1.0);
            int y = middle - (int) Math.round(value * (PLOT_HEIGHT / 2.0 - 2.0));
            int from = x == 0 ? y : last;
            context.fill(left + x, Math.min(from, y), left + x + 1, Math.max(from, y) + 1, color);
            last = y;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        context.drawString(font, title, 10, 7, 0xFFFFD700, false);
        ScopeReading reading = menu.reading();
        if (reading == null) {
            return;
        }
        boolean ac = reading.frequencyHz() > 0.0;
        List<Complex> volts = reading.volts();
        for (int line = 0; line < volts.size(); line++) {
            String value = MultimeterItem.number(ac ? volts.get(line).magnitude() : volts.get(line).re) + " V" + (ac ? " AC" : " DC");
            context.drawString(font, volts.size() > 1 ? "L" + (line + 1) + " " + value : value, 10 + line * 76, 126, VOLT_COLORS[line], false);
        }
        context.drawString(font, MultimeterItem.number(reading.amps().magnitude()) + " A", 10, 137, AMP_COLOR, false);
        if (!Double.isNaN(reading.temperatureC())) {
            text(context, 162, 148, Component.literal(String.format(Locale.ROOT, "%.1f \u00b0C", reading.temperatureC())));
        }
        if (!ac) {
            text(context, 86, 137, Component.translatable(KEY + "ripple", percent(reading.waveform().ripple())));
            return;
        }
        text(context, 86, 137, Component.literal(String.format(Locale.ROOT, "%.1f Hz", reading.frequencyHz())));
        text(context, 162, 137, Component.literal(String.format(Locale.ROOT, "\u03c6 %.0f\u00b0", Math.abs(Math.toDegrees(reading.lag())))));
        text(context, 10, 148, Component.translatable(KEY + "distortion", percent(reading.waveform().distortion())));
        text(context, 86, 148, Component.translatable(KEY + "crest",
            String.format(Locale.ROOT, "%.0f", volts.getFirst().magnitude() * reading.waveform().crestFactor())));
    }

    private static String percent(double share) {
        return String.format(Locale.ROOT, "%.1f", share * 100.0);
    }

    private void text(GuiGraphics context, int x, int y, Component text) {
        context.drawString(font, text, x, y, 0xFFE6EDF3, false);
    }
}
