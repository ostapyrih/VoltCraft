package com.ostapyrih.voltcraft.gametest;

import com.ostapyrih.voltcraft.gametest.command.VoltcraftSimulationTestCommand;
import net.minecraft.commands.Commands;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Entry point of the voltcrafttest environment.
 * Registers test-only commands so they never exist in production jars.
 */
@Mod("voltcrafttest")
public class VoltcraftGameTestMod {

    public VoltcraftGameTestMod() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> event.getDispatcher().register(
            Commands.literal("voltcraft").then(VoltcraftSimulationTestCommand.register())));
    }
}
