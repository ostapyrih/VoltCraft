package com.ostapyrih.voltcraft.gametest.cases;

import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.at;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.entity;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.fixture;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.line;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.mains;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.near;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.place;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.plug;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.room;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.source;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.watts;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlockEntity;
import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.api.grid.ElectricalGrid;
import com.ostapyrih.voltcraft.api.grid.EnergyMeterReading;
import com.ostapyrih.voltcraft.api.grid.ProtectionEvent;
import com.ostapyrih.voltcraft.api.grid.SwitchState;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.conversion.EuConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.conversion.FeInverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.FuseBoxBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What other mods lean on: common tags, positions of switches, trips, the energy bridge and the household meter. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class IntegrationGameTests {
    private static SwitchState state(GameTestHelper context, BlockPos pos) {
        return ElectricalGrid.switchState(context.getLevel(), context.absolutePos(pos)).orElse(null);
    }

    private static void is(GameTestHelper context, Object expected, Object actual, String what) {
        context.assertTrue(expected.equals(actual), what + ": expected " + expected + ", got " + actual);
    }

    /** A recipe of another mod that asks for the common tag takes our metal. */
    @GameTest(template = "empty")
    public void testMetalsHaveCommonTags(GameTestHelper context) {
        Map<String, Item> metals = Map.of("ingots/lead", VoltcraftItems.LEAD_INGOT, "ingots/nickel", VoltcraftItems.NICKEL_INGOT,
            "ingots/silver", VoltcraftItems.SILVER_INGOT, "ingots/zinc", VoltcraftItems.ZINC_INGOT,
            "ingots/aluminum", VoltcraftItems.ALUMINUM_INGOT, "ingots/lithium", VoltcraftItems.LITHIUM_INGOT,
            "nuggets/silver", VoltcraftItems.SILVER_NUGGET);
        metals.forEach((path, item) -> {
            Ingredient ingredient = Ingredient.of(ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", path)));
            ItemStack stack = new ItemStack(item);
            context.assertTrue(ingredient.test(stack), "c:" + path + " must take " + item);
            context.assertTrue(stack.is(path.startsWith("ingots") ? Tags.Items.INGOTS : Tags.Items.NUGGETS), item + " in the general tag");
        });
        context.succeed();
    }

    /** An open contactor is not a tripped breaker, and each trip and reset is told once. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testSwitchStatesAndTrips(GameTestHelper context) {
        BlockPos contactor = at(1, 1, 1);
        BlockPos breaker = at(3, 1, 1);
        BlockPos fuse = at(5, 1, 1);
        context.setBlock(contactor, VoltcraftBlocks.CONTACTOR_RELAY.defaultBlockState().setValue(ContactorRelayBlock.CLOSED, false));
        context.setBlock(breaker, VoltcraftBlocks.CIRCUIT_BREAKER);
        context.setBlock(fuse, VoltcraftBlocks.FUSE_BOX.defaultBlockState().setValue(FuseBoxBlock.HAS_FUSE, false));
        List<String> told = new ArrayList<>();
        Consumer<ProtectionEvent> listener = event -> {
            if (event.level() == context.getLevel()) {
                if (event.pos().equals(context.absolutePos(breaker))) {
                    told.add("breaker " + event.kind());
                } else if (event.pos().equals(context.absolutePos(fuse))) {
                    told.add("fuse " + event.kind());
                }
            }
        };
        NeoForge.EVENT_BUS.addListener(ProtectionEvent.class, listener);
        CircuitBreakerBlockEntity device = entity(context, breaker, CircuitBreakerBlockEntity.class);
        context.startSequence().thenIdle(2).thenExecute(() -> {
            is(context, SwitchState.OPEN, state(context, contactor), "contactor without a signal");
            is(context, SwitchState.CLOSED, state(context, breaker), "new breaker");
            context.assertTrue(state(context, at(1, 3, 1)) == null, "nothing in the air");
            is(context, SwitchState.OPEN, state(context, fuse), "fuse box without a cartridge");
            entity(context, fuse, FuseBoxBlockEntity.class).fitFuse(16);
            context.setBlock(fuse, context.getBlockState(fuse).setValue(FuseBoxBlock.HAS_FUSE, true));
            device.trip(context.getLevel());
            device.trip(context.getLevel());
            context.assertTrue(told.isEmpty(), "told only after the calculation");
        }).thenIdle(5).thenExecute(() -> {
            is(context, SwitchState.TRIPPED, state(context, breaker), "tripped breaker");
            is(context, SwitchState.CLOSED, state(context, fuse), "fuse box with a cartridge");
            context.useBlock(breaker);
        }).thenIdle(5).thenExecute(() -> {
            NeoForge.EVENT_BUS.unregister(listener);
            is(context, SwitchState.CLOSED, state(context, breaker), "breaker after the reset");
            is(context, List.of("breaker TRIPPED", "breaker RESET"), told, "events");
        }).thenSucceed();
    }

    /** What a machine pulls out counts as output, 5 % turns into heat, and the bridge stays in its limits. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public void testBridgeLosesFivePercent(GameTestHelper context) {
        room(context);
        source(context, at(3, 1, 1), 230.0, 50.0);
        BlockPos pos = at(3, 1, 3);
        context.setBlock(pos, VoltcraftBlocks.CONVERTER_EU.defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        line(context, mains(), Direction.DOWN, at(3, 1, 2));
        EuConverterBlockEntity bridge = entity(context, pos, EuConverterBlockEntity.class);
        double[] sum = new double[3];
        context.onEachTick(() -> {
            if (context.getTick() > 20) {
                bridge.energyStorage.extractEnergy(25, false);
            }
            if (context.getTick() > 300 && context.getTick() <= 400) {
                sum[0] += bridge.getInputPowerWatts();
                sum[1] += bridge.logic.getLossWatts();
            }
            if (context.getTick() == 300 || context.getTick() == 400) {
                sum[2] = bridge.getTotalEuGenerated() - sum[2];
            }
        });
        context.runAtTickTime(420, () -> {
            var reading = ElectricalGrid.energyBridge(context.getLevel(), context.absolutePos(pos)).orElseThrow();
            near(context, 25.0, reading.fePerTick(), "FE a tick");
            near(context, 32.0, reading.maxFePerTick(), "most FE a tick");
            double input = sum[0] / 100.0;
            context.assertTrue(Math.abs((input - 5.0) * 0.95 - sum[2] / 100.0 * 100.0) < 60.0, "input " + input + " W for " + sum[2] / 100.0 + " FE a tick");
            context.assertTrue(Math.abs(input * 0.05 + 4.75 - sum[1] / 100.0) < 5.0, "loss " + sum[1] / 100.0 + " W of " + input);
            context.assertTrue(!bridge.isTripped() && bridge.logic.getTemperatureCelsius() < 110.0, "hot: " + bridge.logic.getTemperatureCelsius());
            context.succeed();
        });
    }

    /** 230 V to FE and back: each way loses 5 %, the load runs, and the sockets are live. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public void testPowerThroughBothBridges(GameTestHelper context) {
        room(context);
        source(context, at(1, 1, 1), 230.0, 50.0);
        line(context, mains(), Direction.DOWN, at(1, 1, 2));
        EuConverterBlockEntity toFe = bridge(context, VoltcraftBlocks.CONVERTER_EU, at(1, 1, 3), EuConverterBlockEntity.class);
        FeInverterBlockEntity toGrid = bridge(context, VoltcraftBlocks.CONVERTER_FE, at(2, 1, 3), FeInverterBlockEntity.class);
        ApplianceBlockEntity kettle = place(context, at(2, 1, 5), Appliance.KETTLE, Direction.NORTH);
        plug(context, at(2, 1, 3), 0, at(2, 1, 5), null);
        double[] sum = new double[2];
        context.onEachTick(() -> {
            if (context.getTick() > 280 && context.getTick() <= 380) {
                sum[0] += toFe.getInputPowerWatts() / 100.0;
                sum[1] += watts(kettle) / 100.0;
            }
        });
        context.runAtTickTime(385, () -> {
            near(context, 1970.0, sum[1], "kettle on the bridge");
            var reading = ElectricalGrid.energyBridge(context.getLevel(), context.absolutePos(at(2, 1, 3))).orElseThrow();
            context.assertTrue(reading.toGrid(), "this one feeds the grid");
            near(context, (watts(kettle) / 0.95 + 5.0) / 100.0, reading.fePerTick(), "FE a tick");
            context.assertTrue(toGrid.isOn() && sum[1] < 0.92 * sum[0], "out " + sum[1] + " W of " + sum[0] + " W");
            context.succeed();
        });
    }

    /** The two bridges feeding each other run down: energy cannot be made by going round. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public void testBridgesInACircleRunDown(GameTestHelper context) {
        room(context);
        EuConverterBlockEntity toFe = bridge(context, VoltcraftBlocks.CONVERTER_EU, at(3, 1, 3), EuConverterBlockEntity.class);
        FeInverterBlockEntity toGrid = bridge(context, VoltcraftBlocks.CONVERTER_FE, at(4, 1, 3), FeInverterBlockEntity.class);
        line(context, mains(), Direction.DOWN, at(3, 1, 2), at(4, 1, 2));
        while (toGrid.stored() < FeInverterBlockEntity.CAPACITY) {
            toGrid.energyInput(null).receiveEnergy(128, false);
        }
        long[] most = new long[1];
        context.onEachTick(() -> most[0] = Math.max(most[0], toFe.energyStorage.amount + toGrid.stored()));
        context.runAtTickTime(650, () -> {
            long left = toFe.energyStorage.amount + toGrid.stored();
            context.assertTrue(toFe.getTotalEuGenerated() > 500, "it must have gone round, got " + toFe.getTotalEuGenerated());
            context.assertTrue(most[0] <= FeInverterBlockEntity.CAPACITY, "never more than at the start: " + most[0]);
            context.assertTrue(left < 0.97 * FeInverterBlockEntity.CAPACITY, "left " + left);
            context.succeed();
        });
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T bridge(GameTestHelper context, Block block, BlockPos pos, Class<T> type) {
        context.setBlock(pos, block.defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        return entity(context, pos, type);
    }

    /** The meter lets the power through, counts it, and keeps its number when it is taken down. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testEnergyMeterCounts(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos meter = at(2, 2, 6);
        BlockPos socket = at(4, 2, 6);
        fixture(context, VoltcraftBlocks.ENERGY_METER, meter, Direction.NORTH);
        fixture(context, VoltcraftBlocks.SOCKET_SINGLE, socket, Direction.NORTH);
        ApplianceBlockEntity kettle = place(context, at(4, 1, 4), Appliance.KETTLE, Direction.NORTH);
        line(context, mains(), Direction.DOWN, at(0, 1, 6));
        line(context, mains(), Direction.SOUTH, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(1, 3, 6), at(2, 3, 6), at(2, 1, 6), at(3, 1, 6), at(4, 1, 6));
        double[] before = new double[1];
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 0.0, read(context, meter).wattHours(), "nothing used yet");
            plug(context, socket, 0, at(4, 1, 4), null);
        }).thenIdle(20).thenExecute(() -> {
            EnergyMeterReading reading = read(context, meter);
            near(context, watts(kettle), reading.watts(), "watts of the kettle");
            near(context, 230.0, reading.volts(), "volts");
            near(context, 8.6, reading.amps(), "amps");
            before[0] = reading.wattHours();
        }).thenIdle(100).thenExecute(() -> {
            double used = read(context, meter).wattHours() - before[0];
            double expected = 100.0 * VoltcraftApi.wattHoursPerTick(watts(kettle));
            context.assertTrue(Math.abs(used - expected) < 0.02 * expected, "counted " + used + " Wh, the kettle used " + expected);
            BlockPos real = context.absolutePos(meter);
            double total = read(context, meter).wattHours();
            List<ItemStack> drops = Block.getDrops(context.getLevel().getBlockState(real), context.getLevel(), real, context.getLevel().getBlockEntity(real));
            context.assertTrue(drops.size() == 1 && Double.valueOf(total).equals(drops.get(0).get(VoltcraftDataComponents.METERED_WATT_HOURS)),
                "the dropped meter must keep " + total + " Wh: " + drops);
        }).thenSucceed();
    }

    private static EnergyMeterReading read(GameTestHelper context, BlockPos pos) {
        return ElectricalGrid.energyMeter(context.getLevel(), context.absolutePos(pos)).orElseThrow();
    }
}
