package com.ostapyrih.voltcraft.gametest;

import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.gametest.command.VoltcraftSimulationTestCommand;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Entry point of the voltcrafttest environment.
 * Registers test-only commands so they never exist in production jars.
 */
@Mod("voltcrafttest")
public class VoltcraftGameTestMod {

    /** A whole block of open copper that joins everything it touches: the quickest way to wire a test. */
    public static Block bareCable;

    public VoltcraftGameTestMod(IEventBus modBus) {
        modBus.addListener(RegisterEvent.class, event -> event.register(Registries.BLOCK, helper -> {
            bareCable = new CableBlock(ConductorType.BARE_COPPER, BlockBehaviour.Properties.of().strength(0.5F).noOcclusion().noLootTable());
            helper.register(ResourceLocation.fromNamespaceAndPath("voltcrafttest", "bare_cable"), bareCable);
        }));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> event.getDispatcher().register(
            Commands.literal("voltcraft").then(VoltcraftSimulationTestCommand.register())));
    }
}
