package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.item.CordItem;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/** Cords are crafted: a device has none until the player joins it to a socket, and keeps the type they used. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class CordGameTests {
    private static final BlockPos SOCKET = new BlockPos(3, 1, 6);
    private static final BlockPos DEVICE = new BlockPos(3, 1, 4);

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void room(GameTestHelper context, Appliance kind) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 || pos.getZ() == 7 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
        context.setBlock(SOCKET, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        device(context, DEVICE, kind);
    }

    private static ApplianceBlockEntity device(GameTestHelper context, BlockPos pos, Appliance kind) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.NORTH));
        return entity(context, pos);
    }

    @SuppressWarnings("removal")
    private static void withPlayer(GameTestHelper context, Consumer<ServerPlayer> what) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.moveTo(Vec3.atBottomCenterOf(context.absolutePos(new BlockPos(2, 1, 5))));
            what.accept(player);
        } finally {
            player.discard();
            context.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static void click(GameTestHelper context, ServerPlayer player, BlockPos pos) {
        BlockPos target = context.absolutePos(pos);
        player.gameMode.useItemOn(player, context.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(target), Direction.NORTH, target, false));
    }

    private static void hold(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
    }

    private static void sneakClick(GameTestHelper context, ServerPlayer player, BlockPos pos) {
        player.setShiftKeyDown(true);
        click(context, player, pos);
        player.setShiftKeyDown(false);
    }

    /** Either end first; the cord leaves the hand, and comes back when it is pulled at either end. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testCordIsUsedUpAndComesBack(GameTestHelper context) {
        room(context, Appliance.KETTLE);
        OutletBlockEntity socket = entity(context, SOCKET);
        BlockPos kettle = context.absolutePos(DEVICE);
        withPlayer(context, player -> {
            hold(player, null);
            sneakClick(context, player, DEVICE);
            click(context, player, SOCKET);
            context.assertTrue(socket.plug(0) == null && player.getInventory().isEmpty(), "no cord out of nothing");

            for (boolean deviceFirst : new boolean[]{true, false}) {
                hold(player, VoltcraftItems.CORD_SCHUKO);
                click(context, player, deviceFirst ? DEVICE : SOCKET);
                context.assertTrue(socket.plug(0) == null && !player.getMainHandItem().isEmpty(), "one end is not enough");
                click(context, player, deviceFirst ? SOCKET : DEVICE);
                context.assertTrue(kettle.equals(socket.plug(0)) && socket.outletBank().type(0) == PlugType.SCHUKO, "plugged in");
                context.assertTrue(player.getInventory().isEmpty(), "the cord is used");
                if (deviceFirst) {
                    click(context, player, SOCKET);
                } else {
                    sneakClick(context, player, DEVICE);
                }
                context.assertTrue(socket.plug(0) == null, "pulled out");
                context.assertTrue(player.getInventory().countItem(VoltcraftItems.CORD_SCHUKO) == 1, "the cord comes back once");
                player.getInventory().clearContent();
            }
        });
        context.succeed();
    }

    /** A device may ask for one type of cord; {@code plug()} takes any for one line. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testDeviceRefusesAnotherCord(GameTestHelper context) {
        room(context, Appliance.RADIO);
        OutletBlockEntity socket = entity(context, SOCKET);
        withPlayer(context, player -> {
            hold(player, VoltcraftItems.CORD_SCHUKO);
            click(context, player, DEVICE);
            click(context, player, SOCKET);
            click(context, player, DEVICE);
            context.assertTrue(socket.plug(0) == null && !player.getMainHandItem().isEmpty(), "the radio asks for a flat plug");
            hold(player, VoltcraftItems.CORD_CEE_16);
            click(context, player, SOCKET);
            context.assertTrue(socket.plug(0) == null, "a red plug does not fit");
            hold(player, VoltcraftItems.CORD_EURO);
            click(context, player, SOCKET);
            click(context, player, DEVICE);
            context.assertTrue(socket.outletBank().type(0) == PlugType.EURO, "the right cord fits");
        });
        String wrong = Plugs.plugIn(context.getLevel(), socket, 0, context.absolutePos(DEVICE), PlugType.SCHUKO);
        context.assertTrue(wrong != null, "nor without a player");
        context.succeed();
    }

    /** The type is saved; a world from before cords were crafted keeps its plugs. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testCordTypeIsSaved(GameTestHelper context) {
        room(context, Appliance.KETTLE);
        OutletBlockEntity socket = entity(context, SOCKET);
        String problem = Plugs.plugIn(context.getLevel(), socket, 0, context.absolutePos(DEVICE), PlugType.EURO);
        context.assertTrue(problem == null, "a thin cord fits the kettle, got " + problem);
        var registries = context.getLevel().registryAccess();
        CompoundTag saved = socket.saveWithoutMetadata(registries);
        for (boolean old : new boolean[]{false, true}) {
            if (old) {
                saved.remove("cord0");
            }
            OutletBlockEntity copy = new OutletBlockEntity(socket.getBlockPos(), socket.getBlockState());
            copy.setLevel(context.getLevel());
            copy.loadWithComponents(saved, registries);
            PlugType expected = old ? PlugType.SCHUKO : PlugType.EURO;
            context.assertTrue(copy.outletBank().type(0) == expected && copy.outletBank().cords().getFirst().type() == expected,
                "expected " + expected + ", got " + copy.outletBank().type(0));
        }
        context.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testCordDropsWithEitherEnd(GameTestHelper context) {
        room(context, Appliance.KETTLE);
        OutletBlockEntity socket = entity(context, SOCKET);
        Plugs.plugIn(context.getLevel(), socket, 0, context.absolutePos(DEVICE), PlugType.SCHUKO);
        context.setBlock(DEVICE, Blocks.AIR);
        context.runAfterDelay(10, () -> {
            context.assertTrue(socket.plug(0) == null, "no cord without its device");
            context.assertItemEntityCountIs(VoltcraftItems.CORD_SCHUKO, SOCKET, 3.0, 1);
            device(context, DEVICE, Appliance.KETTLE);
            Plugs.plugIn(context.getLevel(), socket, 0, context.absolutePos(DEVICE), PlugType.EURO);
            context.setBlock(SOCKET, Blocks.AIR);
        });
        context.runAfterDelay(20, () -> {
            context.assertItemEntityCountIs(CordItem.of(PlugType.EURO), SOCKET, 3.0, 1);
            context.assertItemEntityCountIs(VoltcraftItems.CORD_SCHUKO, SOCKET, 3.0, 1);
            context.succeed();
        });
    }
}
