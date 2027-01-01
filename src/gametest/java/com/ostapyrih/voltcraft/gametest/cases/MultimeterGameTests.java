package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.item.tool.MultimeterItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryBayScreenHandler;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The multimeter: true figures, a reason when nothing flows, and a battery compartment that keeps its cells. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class MultimeterGameTests {
    static final BlockPos SOURCE = new BlockPos(1, 1, 3);
    static final BlockPos LOAD = new BlockPos(6, 1, 3);
    static final BlockPos MINUS_WIRE = new BlockPos(3, 1, 2);
    static final BlockPos PLUS_WIRE = new BlockPos(3, 1, 4);

    /** Source and load between two bare wires, minus on z = 2 and plus on z = 4. */
    static void circuit(GameTestHelper context, double volts, double hz, double ohms) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int x = 1; x <= 6; x++) {
            context.setBlock(new BlockPos(x, 1, 2), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(x, 1, 4), VoltcraftGameTestMod.bareCable);
        }
        context.setBlock(SOURCE, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        var source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE));
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(0.001);
        source.setEnabled(true);
        context.setBlock(LOAD, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(LOAD));
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        load.setEnabled(true);
    }

    private static CircuitProbe.PortReading device(GameTestHelper context, BlockPos pos) {
        return CircuitProbe.device(GridManager.get(context.getLevel()),
            (KernelAttachedBlock) context.getLevel().getBlockEntity(context.absolutePos(pos))).getFirst();
    }

    private static CircuitProbe.WireReading wire(GameTestHelper context, BlockPos pos) {
        return CircuitProbe.wire(GridManager.get(context.getLevel()), context.absolutePos(pos));
    }

    private static void near(GameTestHelper context, double expected, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= 0.01 * expected, what + ": expected " + expected + ", got " + actual);
    }

    private static void fault(GameTestHelper context, DeviceFault expected, DeviceFault actual, String what) {
        context.assertTrue(expected == actual, what + ": expected " + expected + ", got " + actual);
    }

    static ItemStack meter(Item cell, int count, double charge) {
        ItemStack meter = new ItemStack(VoltcraftItems.MULTIMETER);
        List<ItemStack> cells = BatteryBay.cells(meter);
        for (int i = 0; i < count; i++) {
            ItemStack stack = new ItemStack(cell);
            BatteryCellItem.setCharge(stack, charge);
            cells.set(i, stack);
        }
        BatteryBay.setCells(meter, cells);
        return meter;
    }

    private static boolean says(List<Component> lines, String key) {
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t
            && t.getKey().equals("item.voltcraft.multimeter." + key));
    }

    private static List<Component> measure(GameTestHelper context, Player player, ItemStack meter, BlockPos pos) {
        return MultimeterItem.measure(context.getLevel(), player, meter, context.absolutePos(pos));
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testMeterReadsDirectCurrent(GameTestHelper context) {
        circuit(context, 48.0, 0.0, 10.0);
        context.runAfterDelay(10, () -> {
            near(context, 48.0, device(context, SOURCE).volts(), "source volts");
            near(context, 4.8, device(context, LOAD).amps(), "load amps");
            // The wires drop a little voltage, so the known figure is what the load itself reports.
            var known = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(LOAD));
            near(context, known.getLastDeliveredCurrent(), device(context, LOAD).amps(), "load amps against the load itself");
            near(context, known.getLastDeliveredPower(), device(context, LOAD).watts(), "load takes power");
            near(context, 48.0 * device(context, SOURCE).amps(), -device(context, SOURCE).watts(), "source gives power");
            near(context, 48.0, wire(context, PLUS_WIRE).volts(), "wire to the other rail");
            near(context, 4.8, wire(context, PLUS_WIRE).point().currentAmps(), "wire amps");
            fault(context, DeviceFault.NONE, wire(context, PLUS_WIRE).fault(), "wire");
            fault(context, DeviceFault.NONE, device(context, LOAD).fault(), "load");
            fault(context, DeviceFault.NONE, device(context, SOURCE).fault(), "source");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testMeterReadsAlternatingCurrent(GameTestHelper context) {
        circuit(context, 230.0, 50.0, 46.0);
        context.runAfterDelay(10, () -> {
            near(context, 230.0, device(context, LOAD).volts(), "volts of " + device(context, LOAD) + " from " + device(context, SOURCE));
            near(context, 5.0, device(context, LOAD).amps(), "amps");
            near(context, 50.0, device(context, LOAD).frequencyHz(), "frequency");
            near(context, 230.0, wire(context, MINUS_WIRE).volts(), "wire volts");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testMeterNamesTheReason(GameTestHelper context) {
        circuit(context, 48.0, 0.0, 10.0);
        context.setBlock(MINUS_WIRE, Blocks.AIR);
        context.runAfterDelay(10, () -> {
            fault(context, DeviceFault.NO_RETURN_PATH, device(context, LOAD).fault(), "load with a cut wire");
            fault(context, DeviceFault.NO_RETURN_PATH, device(context, SOURCE).fault(), "source with a cut wire");
            fault(context, DeviceFault.NO_RETURN_PATH, wire(context, PLUS_WIRE).fault(), "wire of a cut circuit");
            near(context, 48.0, device(context, SOURCE).volts(), "open source keeps its voltage");
            context.setBlock(MINUS_WIRE, VoltcraftBlocks.CIRCUIT_BREAKER.defaultBlockState()
                .setValue(CircuitBreakerBlock.FACING, Direction.EAST));
        });
        context.runAfterDelay(20, () -> {
            fault(context, DeviceFault.NONE, device(context, LOAD).fault(), "load behind a closed breaker");
            fault(context, DeviceFault.NONE, device(context, MINUS_WIRE).fault(), "closed breaker");
            near(context, 4.8, device(context, MINUS_WIRE).amps(), "breaker amps");
            var source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE));
            var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(LOAD));
            load.setTargetValue(0.05);
            source.setVoltage(48.0);
        });
        context.runAfterDelay(30, () -> {
            fault(context, DeviceFault.TRIPPED, device(context, MINUS_WIRE).fault(), "breaker after a short");
            fault(context, DeviceFault.PROTECTION_OPEN, device(context, LOAD).fault(), "load behind a tripped breaker");
            fault(context, DeviceFault.PROTECTION_OPEN, wire(context, PLUS_WIRE).fault(), "wire behind a tripped breaker");
            context.setBlock(MINUS_WIRE, VoltcraftGameTestMod.bareCable);
            ((CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(LOAD))).setTargetValue(10.0);
            ((CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE))).setEnabled(false);
        });
        context.runAfterDelay(40, () -> {
            fault(context, DeviceFault.NOT_RUNNING, device(context, SOURCE).fault(), "source switched off");
            fault(context, DeviceFault.NO_VOLTAGE, device(context, LOAD).fault(), "load on a dead source");
            fault(context, DeviceFault.NO_VOLTAGE, wire(context, PLUS_WIRE).fault(), "wire on a dead source");
            context.setBlock(new BlockPos(6, 1, 2), Blocks.AIR);
        });
        context.runAfterDelay(50, () -> {
            CircuitProbe.PortReading load = device(context, LOAD);
            context.assertTrue(load.looseEnd() == 0,
                "the bare terminal is named, got " + load);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testMeterRunsOnTwoAaCells(GameTestHelper context) {
        circuit(context, 48.0, 0.0, 10.0);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        context.runAfterDelay(10, () -> {
            for (Item cell : List.of(VoltcraftItems.BATTERY_CELL_ALKALINE, VoltcraftItems.BATTERY_CELL_ZINC_CARBON,
                VoltcraftItems.BATTERY_CELL_NIMH, VoltcraftItems.BATTERY_CELL_NICD)) {
                int count = 2;
                ItemStack meter = meter(cell, count, 1.0);
                String amps = String.format(java.util.Locale.ROOT, "%.3f A", wire(context, PLUS_WIRE).point().currentAmps());
                String display = measure(context, player, meter, PLUS_WIRE).getFirst().getString();
                context.assertTrue(display.contains(amps), cell + " must power the meter, got " + display);
                for (int i = 0; i < count; i++) {
                    double charge = BatteryCellItem.getCharge(BatteryBay.cells(meter).get(i));
                    context.assertTrue(charge < 1.0 && charge > 0.97, "every cell gives a little, got " + charge);
                }
                context.assertTrue(says(measure(context, player, meter(cell, count, 0.0), PLUS_WIRE), "bay.flat"), cell + " is flat");
                context.assertTrue(says(measure(context, player, meter(cell, 1, 1.0), PLUS_WIRE), "bay.incomplete"),
                    cell + " needs two");
            }
            // 3.5 mA from two 2 Ah cells: a pair lasts about 500 hours, as a real pocket meter promises.
            ItemStack alkaline = meter(VoltcraftItems.BATTERY_CELL_ALKALINE, 2, 0.5);
            measure(context, player, alkaline, PLUS_WIRE);
            double left = BatteryCellItem.getCharge(BatteryBay.cells(alkaline).getFirst());
            double hours = MultimeterItem.ON_SECONDS / 3600.0 / (0.5 - left);
            context.assertTrue(hours > 450.0 && hours < 650.0, "hours on one pair: " + hours);
            measure(context, player, alkaline, PLUS_WIRE);
            context.assertTrue(BatteryCellItem.getCharge(BatteryBay.cells(alkaline).getFirst()) == left,
                "a meter that is on already is not switched on again");
            context.assertTrue(says(measure(context, player, new ItemStack(VoltcraftItems.MULTIMETER), PLUS_WIRE), "bay.no_cells"),
                "an empty meter reads nothing");
            player.getAbilities().instabuild = true;
            context.assertTrue(says(measure(context, player, new ItemStack(VoltcraftItems.MULTIMETER), PLUS_WIRE), "bay.no_cells"),
                "nor in creative mode");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testMeterReadsInsteadOfOpeningTheDevice(GameTestHelper context) {
        circuit(context, 48.0, 0.0, 10.0);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        ItemStack meter = meter(VoltcraftItems.BATTERY_CELL_NIMH, 2, 1.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, meter);
        context.runAfterDelay(10, () -> {
            BlockPos abs = context.absolutePos(LOAD);
            var use = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
            context.assertTrue(meter.onItemUseFirst(use).consumesAction(), "the meter takes the click");
            context.assertTrue(BatteryCellItem.getCharge(BatteryBay.cells(meter).getFirst()) < 1.0, "and has measured");
            BlockPos stone = context.absolutePos(new BlockPos(0, 0, 0));
            var other = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false));
            context.assertTrue(meter.onItemUseFirst(other) == InteractionResult.PASS, "ordinary blocks are left alone");
            List<Component> first = measure(context, player, meter, PLUS_WIRE);
            List<Component> second = measure(context, player, meter, MINUS_WIRE);
            context.assertTrue(!first.getFirst().getSiblings().isEmpty() || !second.getFirst().getSiblings().isEmpty(),
                "the second point is compared with the first");
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testBatteryBayMovesCellsWithoutLosingOrCopyingThem(GameTestHelper context) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoltcraftItems.MULTIMETER));
        ItemStack stock = new ItemStack(VoltcraftItems.BATTERY_CELL_NIMH, 5);
        BatteryCellItem.setCharge(stock, 0.8);
        player.getInventory().setItem(9, stock);
        player.getInventory().setItem(10, new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE, 2));
        player.getInventory().setItem(11, new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION));
        BatteryBayScreenHandler menu = new BatteryBayScreenHandler(1, player.getInventory(), InteractionHand.MAIN_HAND);
        menu.clicked(2, 0, ClickType.QUICK_MOVE, player);
        ItemStack meter = player.getMainHandItem();
        int inBay = BatteryBay.cells(meter).stream().mapToInt(ItemStack::getCount).sum();
        context.assertTrue(inBay == 2 && player.getInventory().getItem(9).getCount() == 3, "two cells in, three left, got " + inBay);
        menu.clicked(3, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(4, 0, ClickType.QUICK_MOVE, player);
        context.assertTrue(player.getInventory().getItem(10).getCount() == 2 && player.getInventory().getItem(11).getCount() == 1,
            "other kinds stay out");
        menu.clicked(2 + 27, 0, ClickType.PICKUP, player);
        menu.clicked(3, 0, ClickType.SWAP, player);
        context.assertTrue(player.getMainHandItem() == meter && menu.getCarried().isEmpty(), "the open meter stays in the hand");

        ItemStack saved = ItemStack.parseOptional(context.getLevel().registryAccess(),
            (net.minecraft.nbt.CompoundTag) meter.save(context.getLevel().registryAccess()));
        context.assertTrue(BatteryBay.cells(saved).stream().allMatch(c -> BatteryCellItem.getCharge(c) == 0.8), "cells survive a reload");

        menu.clicked(0, 0, ClickType.PICKUP, player);
        context.assertTrue(menu.getCarried().getCount() == 1, "one cell taken out");
        context.assertTrue(BatteryBay.cells(meter).stream().filter(c -> !c.isEmpty()).count() == 1, "and gone from the meter");
        context.succeed();
    }
}
