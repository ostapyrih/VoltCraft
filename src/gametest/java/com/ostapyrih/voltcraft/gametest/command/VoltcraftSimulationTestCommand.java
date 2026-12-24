package com.ostapyrih.voltcraft.gametest.command;

import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import static com.ostapyrih.voltcraft.block.cable.ConductorType.HEAVY_COPPER;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ChargeControllerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * Live in-world integration test for full Solar -> MPPT -> Battery -> Load circuit.
 */
public class VoltcraftSimulationTestCommand {

    public static final BlockPos ORIGIN = new BlockPos(100, 64, 100);

    public static final BlockPos SOLAR_POS = ORIGIN.offset(0, 0, 0);       // (100, 64, 100)
    public static final BlockPos MPPT_POS = ORIGIN.offset(0, 0, 6);        // (100, 64, 106)
    public static final BlockPos BATTERY_POS = ORIGIN.offset(0, 0, 12);    // (100, 64, 112)
    public static final BlockPos LOAD_POS = ORIGIN.offset(4, 0, 12);       // (104, 64, 112)

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("test")
            .then(Commands.literal("setup")
                .executes(ctx -> {
                    ServerLevel world = ctx.getSource().getLevel();
                    buildCircuit(world, msg -> ctx.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GREEN), false));
                    return 1;
                })
            )
            .then(Commands.literal("clear")
                .executes(ctx -> {
                    ServerLevel world = ctx.getSource().getLevel();
                    clearCircuit(world, msg -> ctx.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.YELLOW), false));
                    return 1;
                })
            )
            .then(Commands.literal("status")
                .executes(ctx -> {
                    ServerLevel world = ctx.getSource().getLevel();
                    printStatus(world, msg -> ctx.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.AQUA), false));
                    return 1;
                })
            )
            .then(Commands.literal("load")
                .then(Commands.argument("watts", DoubleArgumentType.doubleArg(0.0, 100_000.0))
                    .executes(ctx -> {
                        double watts = DoubleArgumentType.getDouble(ctx, "watts");
                        ServerLevel world = ctx.getSource().getLevel();
                        setLoad(world, watts, msg -> ctx.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GREEN), false));
                        return 1;
                    })
                )
            )
            .then(Commands.literal("run")
                .executes(ctx -> executeSuite(ctx.getSource(), "all"))
                .then(Commands.literal("all").executes(ctx -> executeSuite(ctx.getSource(), "all")))
                .then(Commands.literal("baseline").executes(ctx -> executeSuite(ctx.getSource(), "baseline")))
                .then(Commands.literal("cases").executes(ctx -> executeSuite(ctx.getSource(), "cases")))
            )
            .then(Commands.literal("suite")
                .executes(ctx -> executeSuite(ctx.getSource(), "all"))
            )
            .then(Commands.literal("case")
                .then(Commands.literal("solar_cutoff").executes(ctx -> executeCase(ctx.getSource(), 1)))
                .then(Commands.literal("load_disconnect").executes(ctx -> executeCase(ctx.getSource(), 2)))
                .then(Commands.literal("mppt_recovery").executes(ctx -> executeCase(ctx.getSource(), 3)))
                .then(Commands.literal("battery_swap").executes(ctx -> executeCase(ctx.getSource(), 4)))
                .then(Commands.literal("mppt_swap").executes(ctx -> executeCase(ctx.getSource(), 5)))
                .then(Commands.literal("solar_swap").executes(ctx -> executeCase(ctx.getSource(), 6)))
                .then(Commands.literal("heavy_load").executes(ctx -> executeCase(ctx.getSource(), 7)))
                .then(Commands.literal("cable_churn").executes(ctx -> executeCase(ctx.getSource(), 8)))
                .then(Commands.literal("all").executes(ctx -> executeSuite(ctx.getSource(), "cases")))
            )
            // Backward compatibility alias for 'bugs'
            .then(Commands.literal("bugs")
                .executes(ctx -> executeSuite(ctx.getSource(), "cases"))
            );
    }

    private static int executeSuite(CommandSourceStack source, String type) {
        ServerLevel world = source.getLevel();
        Consumer<String> log = msg -> {
            System.out.println("[VoltcraftTest] " + msg);
            source.sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GOLD), false);
        };
        if ("baseline".equalsIgnoreCase(type)) {
            runFullAutomatedTest(world, log);
        } else if ("cases".equalsIgnoreCase(type)) {
            runAllTestCases(world, log);
        } else {
            runFullAutomatedTest(world, log);
            runAllTestCases(world, log);
        }
        return 1;
    }

    private static int executeCase(CommandSourceStack source, int caseNum) {
        ServerLevel world = source.getLevel();
        Consumer<String> log = msg -> {
            System.out.println("[VoltcraftTest] " + msg);
            source.sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GOLD), false);
        };
        switch (caseNum) {
            case 1 -> runTestCaseSolarCutoff(world, log);
            case 2 -> runTestCaseLoadCableDisconnect(world, log);
            case 3 -> runTestCaseMpptRecovery(world, log);
            case 4 -> runTestCaseBatteryHotSwap(world, log);
            case 5 -> runTestCaseMpptHotSwap(world, log);
            case 6 -> runTestCaseSolarHotSwap(world, log);
            case 7 -> runTestCaseHeavyLoadRampAndColdStart(world, log);
            case 8 -> runTestCaseCableChurn(world, log);
            default -> runAllTestCases(world, log);
        }
        return 1;
    }

    public static void buildCircuit(ServerLevel world, Consumer<String> log) {
        // Force load chunk (6, 6) containing (100, 100)
        world.setChunkForced(ORIGIN.getX() >> 4, ORIGIN.getZ() >> 4, true);
        world.setChunkForced((ORIGIN.getX() + 16) >> 4, (ORIGIN.getZ() + 16) >> 4, true);

        // Clear platform
        for (int x = ORIGIN.getX() - 5; x <= ORIGIN.getX() + 10; x++) {
            for (int z = ORIGIN.getZ() - 5; z <= ORIGIN.getZ() + 20; z++) {
                world.setBlock(new BlockPos(x, ORIGIN.getY() - 1, z), Blocks.BEDROCK.defaultBlockState(), 3);
                for (int y = ORIGIN.getY(); y <= ORIGIN.getY() + 3; y++) {
                    world.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // Set daytime and clear weather for 100% solar irradiance
        world.setDayTime(6000);
        world.setWeatherParameters(0, 100000, false, false);

        // 1. Solar Panel at (100, 64, 100) facing NORTH
        world.setBlock(SOLAR_POS, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(SolarPanelBlock.FACING, Direction.NORTH), 3);

        // 2. MPPT at (100, 64, 106) facing SOUTH
        world.setBlock(MPPT_POS, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH), 3);
        if (world.getBlockEntity(MPPT_POS) instanceof ChargeControllerBlockEntity mppt) {
            mppt.setTargetOutputVoltage(12.0); // 12V rail
        }

        // 3. Battery at (100, 64, 112) facing NORTH (12V Lead-Acid)
        world.setBlock(BATTERY_POS, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID.defaultBlockState()
            .setValue(BatteryBlock.FACING, Direction.NORTH), 3);

        // 4. Creative Load at (104, 64, 112) facing NORTH
        world.setBlock(LOAD_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH), 3);
        if (world.getBlockEntity(LOAD_POS) instanceof CreativeLoadBlockEntity load) {
            load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
            load.setTargetValue(0.0);
            load.setEnabled(false);
        }

        // Cable routing:
        // A. Solar(+) at (100, 64, 101) towards the input screws of the MPPT at (100, 64, 105)
        for (int z = 101; z <= 104; z++) {
            setCable(world, new BlockPos(100, 64, z));
        }

        // B. Solar(-) at (100, 64, 99) round to (103, 64, 105)
        for (int x = 100; x <= 103; x++) setCable(world, new BlockPos(x, 64, 99));
        for (int z = 99; z <= 105; z++) setCable(world, new BlockPos(103, 64, z));

        // C. Minus from (98, 64, 107) -> Bat(-) at (100, 64, 111) and Load(-) at (104, 64, 111)
        for (int z = 107; z <= 111; z++) setCable(world, new BlockPos(98, 64, z));
        for (int x = 98; x <= 104; x++) setCable(world, new BlockPos(x, 64, 111));

        // D. Plus from (100, 64, 108) -> Bat(+) at (100, 64, 113) and Load(+) at (104, 64, 113)
        for (int x = 100; x <= 106; x++) setCable(world, new BlockPos(x, 64, 108));
        for (int z = 108; z <= 113; z++) setCable(world, new BlockPos(106, 64, z));
        for (int x = 100; x <= 106; x++) setCable(world, new BlockPos(x, 64, 113));
        wireMppt(world);

        // Rebuild islands
        GridManager.get(world).markTopologyDirty();
        log.accept("Built live test circuit at " + ORIGIN.toShortString());
    }

    /** Input screws at (100, 64, 105), output screws at (100, 64, 107). */
    private static void wireMppt(ServerLevel world) {
        BlockPos in = MPPT_POS.north();
        BlockPos out = MPPT_POS.south();
        TestWires.lead(world, HEAVY_COPPER, MPPT_POS, 0, in, in.north());
        TestWires.lead(world, HEAVY_COPPER, MPPT_POS, 1, in, in.east(), in.east(2), in.east(3));
        TestWires.lead(world, HEAVY_COPPER, MPPT_POS, 2, out, out.south());
        TestWires.lead(world, HEAVY_COPPER, MPPT_POS, 3, out, out.west(), out.west(2));
    }

    private static void setCable(ServerLevel world, BlockPos pos) {
        world.setBlock(pos, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState(), 3);
        GridManager.get(world).onConductorPlaced(world, pos, HEAVY_COPPER);
    }

    public static void clearCircuit(ServerLevel world, Consumer<String> log) {
        for (int x = ORIGIN.getX() - 5; x <= ORIGIN.getX() + 10; x++) {
            for (int z = ORIGIN.getZ() - 5; z <= ORIGIN.getZ() + 20; z++) {
                for (int y = ORIGIN.getY(); y <= ORIGIN.getY() + 3; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    world.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    GridManager.get(world).removeCable(p);
                    GridManager.get(world).removeAttachedBlock(p);
                }
            }
        }
        GridManager.get(world).markTopologyDirty();
        log.accept("Cleared test circuit.");
    }

    public static void setLoad(ServerLevel world, double watts, Consumer<String> log) {
        if (world.getBlockEntity(LOAD_POS) instanceof CreativeLoadBlockEntity load) {
            if (watts <= 0.0) {
                load.setEnabled(false);
                load.setTargetValue(0.0);
            } else {
                load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
                load.setTargetValue(watts);
                load.setEnabled(true);
            }
            log.accept("Creative Load set to " + watts + " W (enabled=" + load.isEnabled() + ")");
        } else {
            log.accept("No Creative Load found at " + LOAD_POS.toShortString());
        }
    }

    public static void printStatus(ServerLevel world, Consumer<String> log) {
        // Step tick once to ensure latest state
        GridManager.get(world).tick(world);

        SolarPanelBlockEntity solar = world.getBlockEntity(SOLAR_POS) instanceof SolarPanelBlockEntity sp ? sp : null;
        ChargeControllerBlockEntity mppt = world.getBlockEntity(MPPT_POS) instanceof ChargeControllerBlockEntity cc ? cc : null;
        BatteryBlockEntity bat = world.getBlockEntity(BATTERY_POS) instanceof BatteryBlockEntity bb ? bb : null;
        CreativeLoadBlockEntity load = world.getBlockEntity(LOAD_POS) instanceof CreativeLoadBlockEntity cl ? cl : null;

        log.accept("=== VoltCraft Live Circuit Telemetry ===");
        if (solar != null) {
            log.accept(String.format("SOLAR: Peak=%.1fW, EMF=%.2fV, I=%.2fA",
                solar.getPeakPowerAvailable(), solar.getElectromotiveForce(), solar.getLastDrawnCurrent()));
        } else {
            log.accept("SOLAR: Not found");
        }
        if (mppt != null) {
            log.accept(String.format("MPPT: Vin=%.2fV, Iin=%.2fA, Pin=%.1fW | Vout=%.2fV, Iout=%.2fA, Pout=%.1fW | Tripped=%b",
                mppt.getInputVoltage(), mppt.getInputVoltage() > 1.0 ? mppt.getInputPowerWatts() / mppt.getInputVoltage() : 0.0,
                mppt.getInputPowerWatts(), mppt.getOutputVoltage(), mppt.getOutputCurrentAmps(), mppt.getOutputPowerWatts(), mppt.isTripped()));
        } else {
            log.accept("MPPT: Not found");
        }
        if (bat != null) {
            log.accept(String.format("BATTERY: V=%.2fV, I=%.2fA, EMF=%.2fV, SoC=%.1f%%, Temp=%.1fC, BMSOpen=%b, Chem=%s",
                bat.getLastTerminalVoltage(), bat.getLastCurrentAmps(), bat.getElectromotiveForce(),
                bat.getStateOfCharge() * 100.0, bat.getTemperatureCelsius(), bat.isBmsOpen(), bat.getChemistry().getDisplayName()));
        } else {
            log.accept("BATTERY: Not found");
        }
        if (load != null) {
            log.accept(String.format("LOAD: Mode=%s, Target=%.1f, Enabled=%b, MeasuredV=%.2fV, DeliveredP=%.1fW",
                load.getMode().name(), load.getTargetValue(), load.isEnabled(), load.getLastMeasuredVoltage(), load.getLastDeliveredPower()));
        } else {
            log.accept("LOAD: Not found");
        }
    }

    public static void runFullAutomatedTest(ServerLevel world, Consumer<String> log) {
        log.accept("=== STARTING IN-GAME INTEGRATION TEST ===");
        buildCircuit(world, log);

        // Step 1: Baseline charging (Load OFF)
        stepTicks(world, 10);
        log.accept("--- Step 1: Baseline Charging (Load OFF) ---");
        printStatus(world, log);

        // Step 2: 50W Load
        setLoad(world, 50.0, log);
        stepTicks(world, 10);
        log.accept("--- Step 2: 50W Load Active ---");
        printStatus(world, log);

        // Step 3: 300W Load
        setLoad(world, 300.0, log);
        stepTicks(world, 10);
        log.accept("--- Step 3: 300W Load Active ---");
        printStatus(world, log);

        // Step 4: 2500W Heavy Load (Battery + MPPT together)
        setLoad(world, 2500.0, log);
        stepTicks(world, 10);
        log.accept("--- Step 4: 2500W Heavy Load Active ---");
        printStatus(world, log);

        // Step 5: Toggle Load OFF
        setLoad(world, 0.0, log);
        stepTicks(world, 10);
        log.accept("--- Step 5: Load Toggled OFF ---");
        printStatus(world, log);

        // Step 6: Disconnect Solar (+) cable
        BlockPos solarPlusCable = new BlockPos(100, 64, 101);
        world.setBlock(solarPlusCable, Blocks.AIR.defaultBlockState(), 3);
        GridManager.get(world).removeCable(solarPlusCable);
        stepTicks(world, 10);
        log.accept("--- Step 6: Solar (+) Disconnected ---");
        printStatus(world, log);

        // Reconnect Solar (+)
        setCable(world, solarPlusCable);
        stepTicks(world, 10);
        log.accept("--- Step 7: Solar (+) Reconnected ---");
        printStatus(world, log);

        log.accept("=== IN-GAME INTEGRATION TEST COMPLETED SUCCESSFULLY ===");
    }

    public static void runTestCaseSolarCutoff(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 1: Solar Panel Break & Charging Cutoff ===");
        buildCircuit(world, log);
        stepTicks(world, 10);
        log.accept("Initial charging state:");
        printStatus(world, log);

        log.accept("Breaking Solar Panel block at " + SOLAR_POS.toShortString() + " with world.breakBlock...");
        world.destroyBlock(SOLAR_POS, false);
        stepTicks(world, 10);
        log.accept("Status after Solar Panel block broken (expect: Vin=0, Pin=0, Pout=0, no phantom charge):");
        printStatus(world, log);
    }

    public static void runTestCaseLoadCableDisconnect(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 2: Load Cable Disconnect & Stale Telemetry Check ===");
        buildCircuit(world, log);
        setLoad(world, 500.0, log);
        stepTicks(world, 10);
        log.accept("Status with 500W load active:");
        printStatus(world, log);

        BlockPos loadCablePos = new BlockPos(104, 64, 111);
        log.accept("Breaking load cable at " + loadCablePos.toShortString() + " with world.breakBlock...");
        world.destroyBlock(loadCablePos, false);
        stepTicks(world, 10);
        log.accept("Status after load cable broken (expect: load power drops to 0W, not frozen at 500W):");
        printStatus(world, log);

        log.accept("Reconnecting load cable at " + loadCablePos.toShortString() + " with setBlockState...");
        world.setBlock(loadCablePos, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState(), 3);
        stepTicks(world, 10);
        log.accept("Status after load cable reconnected (expect: load resumes 500W, MPPT healthy):");
        printStatus(world, log);
    }

    public static void runTestCaseMpptRecovery(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 3: MPPT Cable Disconnect & Auto-Recovery ===");
        buildCircuit(world, log);
        stepTicks(world, 10);
        BlockPos mpptCablePos = new BlockPos(100, 64, 105);
        log.accept("Breaking MPPT input cable at " + mpptCablePos.toShortString() + "...");
        world.destroyBlock(mpptCablePos, false);
        stepTicks(world, 10);
        log.accept("Status after MPPT input cable broken:");
        printStatus(world, log);

        log.accept("Reconnecting MPPT input cable at " + mpptCablePos.toShortString() + "...");
        world.setBlock(mpptCablePos, VoltcraftBlocks.COPPER_BUSBAR.defaultBlockState(), 3);
        stepTicks(world, 10);
        log.accept("Status after MPPT input cable reconnected (expect: MPPT auto-recovers, Tripped=false):");
        printStatus(world, log);
    }

    public static void runTestCaseBatteryHotSwap(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 4: Battery Hot-Swap Under 500W Load ===");
        buildCircuit(world, log);
        setLoad(world, 500.0, log);
        stepTicks(world, 10);
        log.accept("Status before battery broken:");
        printStatus(world, log);

        log.accept("Breaking Battery block with world.breakBlock...");
        world.destroyBlock(BATTERY_POS, false);
        stepTicks(world, 10);
        log.accept("Status after Battery block broken (MPPT alone under 500W load, expect no over-unity):");
        printStatus(world, log);

        log.accept("Placing new Battery block with setBlockState...");
        world.setBlock(BATTERY_POS, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID.defaultBlockState()
            .setValue(BatteryBlock.FACING, Direction.NORTH), 3);
        stepTicks(world, 10);
        log.accept("Status after Battery placed back (expect: MPPT resumes charging, Tripped=false):");
        printStatus(world, log);
    }

    public static void runTestCaseMpptHotSwap(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 5: MPPT Hot-Swap While Live ===");
        buildCircuit(world, log);
        stepTicks(world, 10);
        log.accept("Breaking MPPT block with world.breakBlock...");
        world.destroyBlock(MPPT_POS, false);
        stepTicks(world, 10);
        log.accept("Placing new MPPT block with setBlockState...");
        world.setBlock(MPPT_POS, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH), 3);
        wireMppt(world);
        if (world.getBlockEntity(MPPT_POS) instanceof ChargeControllerBlockEntity cc) {
            cc.setTargetOutputVoltage(12.0);
        }
        stepTicks(world, 10);
        log.accept("Status after new MPPT placed (expect: discovers solar and charges battery):");
        printStatus(world, log);
    }

    public static void runTestCaseSolarHotSwap(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 6: Solar Panel Hot-Swap While Live ===");
        buildCircuit(world, log);
        stepTicks(world, 10);
        log.accept("Breaking Solar Panel block with world.breakBlock...");
        world.destroyBlock(SOLAR_POS, false);
        stepTicks(world, 10);
        log.accept("Status with Solar Panel broken:");
        printStatus(world, log);

        log.accept("Placing new Solar Panel with setBlockState...");
        world.setBlock(SOLAR_POS, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(SolarPanelBlock.FACING, Direction.NORTH), 3);
        stepTicks(world, 10);
        log.accept("Status after new Solar Panel placed (expect: solar charging resumes):");
        printStatus(world, log);
    }

    public static void runTestCaseHeavyLoadRampAndColdStart(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 7: Heavy Load Soft-Start Ramp vs Cold-Start (100W -> 1000W -> 2500W) ===");
        buildCircuit(world, log);
        stepTicks(world, 10);
        log.accept("Soft-starting load at 100W...");
        setLoad(world, 100.0, log);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("Ramping load to 1000W...");
        setLoad(world, 1000.0, log);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("Testing Cold Start directly at 2500W...");
        buildCircuit(world, log);
        setLoad(world, 2500.0, log);
        stepTicks(world, 10);
        log.accept("Status after Cold Start at 2500W (did Battery trip into protection?):");
        printStatus(world, log);
    }

    public static void runTestCaseCableChurn(ServerLevel world, Consumer<String> log) {
        log.accept("=== TEST CASE 8: Active Circuit Cable Churn (Disconnect/Reconnect Across Working Circuit) ===");
        buildCircuit(world, log);
        setLoad(world, 500.0, log);
        stepTicks(world, 10);
        log.accept("--- 1. Baseline state with 500W load active ---");
        printStatus(world, log);

        // A. MPPT Out(+) disconnect & reconnect
        BlockPos mpptOutPlus = new BlockPos(100, 64, 108);
        log.accept("--- 2. Disconnecting MPPT Out(+) cable at " + mpptOutPlus.toShortString() + " (Battery should carry load alone) ---");
        world.destroyBlock(mpptOutPlus, false);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("--- 3. Reconnecting MPPT Out(+) cable at " + mpptOutPlus.toShortString() + " ---");
        setCable(world, mpptOutPlus);
        stepTicks(world, 10);
        printStatus(world, log);

        // B. MPPT Out(-) disconnect & reconnect
        BlockPos mpptOutMinus = new BlockPos(98, 64, 107);
        log.accept("--- 4. Disconnecting MPPT Out(-) cable at " + mpptOutMinus.toShortString() + " ---");
        world.destroyBlock(mpptOutMinus, false);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("--- 5. Reconnecting MPPT Out(-) cable at " + mpptOutMinus.toShortString() + " ---");
        setCable(world, mpptOutMinus);
        stepTicks(world, 10);
        printStatus(world, log);

        // C. Bus segment between Battery and Load (splits into 2 islands)
        BlockPos busMidPlus = new BlockPos(102, 64, 113);
        log.accept("--- 6. Disconnecting Bus (+) cable between Battery and Load at " + busMidPlus.toShortString() + " ---");
        world.destroyBlock(busMidPlus, false);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("--- 7. Reconnecting Bus (+) cable at " + busMidPlus.toShortString() + " ---");
        setCable(world, busMidPlus);
        stepTicks(world, 10);
        printStatus(world, log);

        // D. Battery(+) disconnect & reconnect under 500W load
        BlockPos batPlusCable = new BlockPos(100, 64, 113);
        log.accept("--- 8. Disconnecting Battery (+) cable at " + batPlusCable.toShortString() + " under 500W load ---");
        world.destroyBlock(batPlusCable, false);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("--- 9. Reconnecting Battery (+) cable at " + batPlusCable.toShortString() + " ---");
        setCable(world, batPlusCable);
        stepTicks(world, 10);
        printStatus(world, log);

        // E. Solar(+) disconnect & reconnect under 500W load
        BlockPos solarPlusCable = new BlockPos(100, 64, 103);
        log.accept("--- 10. Disconnecting Solar (+) cable at " + solarPlusCable.toShortString() + " ---");
        world.destroyBlock(solarPlusCable, false);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("--- 11. Reconnecting Solar (+) cable at " + solarPlusCable.toShortString() + " ---");
        setCable(world, solarPlusCable);
        stepTicks(world, 10);
        printStatus(world, log);

        log.accept("=== TEST CASE 8 FINISHED ===");
    }

    public static void runAllTestCases(ServerLevel world, Consumer<String> log) {
        log.accept("=== RUNNING FULL VOLTCRAFT SIMULATION TEST SUITE ===");
        runTestCaseSolarCutoff(world, log);
        runTestCaseLoadCableDisconnect(world, log);
        runTestCaseMpptRecovery(world, log);
        runTestCaseBatteryHotSwap(world, log);
        runTestCaseMpptHotSwap(world, log);
        runTestCaseSolarHotSwap(world, log);
        runTestCaseHeavyLoadRampAndColdStart(world, log);
        runTestCaseCableChurn(world, log);
        log.accept("=== VOLTCRAFT TEST SUITE EXECUTION FINISHED ===");
    }

    public static void runUserReportedBugsTest(ServerLevel world, Consumer<String> log) {
        runAllTestCases(world, log);
    }

    private static void stepTicks(ServerLevel world, int count) {
        for (int i = 0; i < count; i++) {
            GridManager.get(world).tick(world);
        }
    }
}
