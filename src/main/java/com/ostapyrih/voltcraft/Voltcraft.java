package com.ostapyrih.voltcraft;

import com.ostapyrih.voltcraft.block.entity.conversion.FeInverterBlockEntity;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.command.VoltcraftCreativeCommands;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.VoltcraftItemGroups;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.network.VoltcraftNetworking;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Voltcraft.MOD_ID)
public class Voltcraft {
    public static final String MOD_ID = "voltcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public Voltcraft(IEventBus modBus) {
        modBus.addListener(RegisterEvent.class, Voltcraft::registerContent);
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(
            Capabilities.EnergyStorage.BLOCK, VoltcraftBlockEntityTypes.EU_CONVERTER_BLOCK_ENTITY,
            (bridge, side) -> bridge.getEnergyStorage(side)));
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(
            Capabilities.EnergyStorage.BLOCK, VoltcraftBlockEntityTypes.FE_INVERTER, FeInverterBlockEntity::energyInput));
        modBus.addListener(VoltcraftNetworking::register);

        GridManager.register(NeoForge.EVENT_BUS);
        CellCare.register(NeoForge.EVENT_BUS);
        Plugs.register(NeoForge.EVENT_BUS);
        WireLeading.register(NeoForge.EVENT_BUS);
        ShockHazard.register(NeoForge.EVENT_BUS);
        VoltcraftCreativeCommands.register(NeoForge.EVENT_BUS);
    }

    /**
     * Content classes register from their static initialisers, so each one may only be
     * loaded once its own registry is open.
     */
    private static void registerContent(RegisterEvent event) {
        ResourceKey<?> registry = event.getRegistryKey();
        if (registry.equals(Registries.DATA_COMPONENT_TYPE)) {
            VoltcraftDataComponents.initialize();
        } else if (registry.equals(Registries.BLOCK)) {
            VoltcraftBlocks.initialize();
        } else if (registry.equals(Registries.ITEM)) {
            VoltcraftItems.initialize();
        } else if (registry.equals(Registries.BLOCK_ENTITY_TYPE)) {
            VoltcraftBlockEntityTypes.initialize();
        } else if (registry.equals(Registries.MENU)) {
            VoltcraftScreenHandlers.initialize();
        } else if (registry.equals(Registries.SOUND_EVENT)) {
            VoltcraftSounds.initialize();
        } else if (registry.equals(Registries.CREATIVE_MODE_TAB)) {
            VoltcraftItemGroups.initialize();
        }
    }
}
