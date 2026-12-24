package com.ostapyrih.voltcraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Commands for configuring targeted Creative Generator and Creative Load blocks with arbitrary precision.
 */
public class VoltcraftCreativeCommands {

    public static void register(IEventBus bus) {
        bus.addListener(RegisterCommandsEvent.class, event -> registerCommands(event.getDispatcher()));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("voltcraft")
                .then(Commands.literal("generator")
                    .requires(source -> source.isPlayer() && source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.argument("voltage", DoubleArgumentType.doubleArg(0.0, 1_000_000.0))
                        .executes(ctx -> configureGenerator(ctx, DoubleArgumentType.getDouble(ctx, "voltage"), null, null))
                        .then(Commands.argument("max_current", DoubleArgumentType.doubleArg(0.0, 1_000_000.0))
                            .executes(ctx -> configureGenerator(ctx, DoubleArgumentType.getDouble(ctx, "voltage"), DoubleArgumentType.getDouble(ctx, "max_current"), null))
                            .then(Commands.argument("frequency", DoubleArgumentType.doubleArg(0.0, 10_000.0))
                                .executes(ctx -> configureGenerator(ctx, DoubleArgumentType.getDouble(ctx, "voltage"), DoubleArgumentType.getDouble(ctx, "max_current"), DoubleArgumentType.getDouble(ctx, "frequency")))
                            )
                        )
                    )
                )
                .then(Commands.literal("load")
                    .requires(source -> source.isPlayer() && source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("resistance")
                        .then(Commands.argument("ohms", DoubleArgumentType.doubleArg(0.0001, 10_000_000.0))
                            .executes(ctx -> configureLoad(ctx, CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE, DoubleArgumentType.getDouble(ctx, "ohms")))
                        )
                    )
                    .then(Commands.literal("power")
                        .then(Commands.argument("watts", DoubleArgumentType.doubleArg(0.0, 100_000_000.0))
                            .executes(ctx -> configureLoad(ctx, CreativeLoadLogic.LoadMode.CONSTANT_POWER, DoubleArgumentType.getDouble(ctx, "watts")))
                        )
                    )
                    .then(Commands.literal("current")
                        .then(Commands.argument("amps", DoubleArgumentType.doubleArg(0.0, 1_000_000.0))
                            .executes(ctx -> configureLoad(ctx, CreativeLoadLogic.LoadMode.CONSTANT_CURRENT, DoubleArgumentType.getDouble(ctx, "amps")))
                        )
                    )
                )
        );
    }

    private static int configureGenerator(CommandContext<CommandSourceStack> ctx, double voltage, Double maxCurrent, Double frequency) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Command must be run by a player targeting a block."));
            return 0;
        }

        HitResult hit = player.pick(8.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            ctx.getSource().sendFailure(Component.literal("You must be looking at a Creative Generator block!"));
            return 0;
        }

        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
        BlockEntity be = ctx.getSource().getLevel().getBlockEntity(pos);
        if (!(be instanceof CreativeGeneratorBlockEntity gen)) {
            ctx.getSource().sendFailure(Component.literal("Targeted block is not a Creative Generator!"));
            return 0;
        }

        gen.setVoltage(voltage);
        if (maxCurrent != null) {
            gen.setMaxCurrent(maxCurrent);
        }
        if (frequency != null) {
            gen.setFrequency(frequency);
        }

        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
            "Configured Creative Generator at %d, %d, %d -> Voltage: %.2f V, Current Limit: %.1f A, Mode: %s",
            pos.getX(), pos.getY(), pos.getZ(), gen.getVoltage(), gen.getMaxOutputCurrent(), gen.getFrequencyDisplay()
        )).withStyle(ChatFormatting.GREEN), false);

        return 1;
    }

    private static int configureLoad(CommandContext<CommandSourceStack> ctx, CreativeLoadLogic.LoadMode mode, double value) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Command must be run by a player targeting a block."));
            return 0;
        }

        HitResult hit = player.pick(8.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            ctx.getSource().sendFailure(Component.literal("You must be looking at a Creative Load block!"));
            return 0;
        }

        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
        BlockEntity be = ctx.getSource().getLevel().getBlockEntity(pos);
        if (!(be instanceof CreativeLoadBlockEntity load)) {
            ctx.getSource().sendFailure(Component.literal("Targeted block is not a Creative Load!"));
            return 0;
        }

        load.setMode(mode);
        load.setTargetValue(value);

        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
            "Configured Creative Load at %d, %d, %d -> Mode: %s, Setpoint: %s",
            pos.getX(), pos.getY(), pos.getZ(), load.getMode().getDisplayName(), load.getTargetDisplay()
        )).withStyle(ChatFormatting.GREEN), false);

        return 1;
    }
}
