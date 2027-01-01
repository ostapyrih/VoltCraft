package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A device for the rail of a modular panel. */
public class PanelModuleItem extends Item {
    private static final Map<PanelModule, Item> ITEMS = new EnumMap<>(PanelModule.class);
    private static final String KEY = "item.voltcraft.panel_module.";
    private final PanelModule module;

    public PanelModuleItem(PanelModule module, Properties settings) {
        super(settings);
        this.module = module;
        ITEMS.put(module, this);
    }

    public PanelModule module() {
        return module;
    }

    public static Item of(PanelModule module) {
        return ITEMS.get(module);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add((module.isBreaker() ? Component.translatable(KEY + "breaker", (int) module.ratedAmps(), (int) module.instantAmps())
            : module == PanelModule.VOLTAGE_RELAY ? Component.translatable(KEY + "relay")
            : Component.translatable(KEY + "residual", (int) Math.round(module.leakageAmps() * 1000.0))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(KEY + "hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
