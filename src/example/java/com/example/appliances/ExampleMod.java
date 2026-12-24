package com.example.appliances;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** A mod that knows VoltCraft only through its public API. The build gives it nothing else. */
@Mod("voltcraftexample")
public class ExampleMod {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "voltcraftexample");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "voltcraftexample");
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "voltcraftexample");

    public static final Map<Appliance, Supplier<ApplianceBlock>> APPLIANCES = new EnumMap<>(Appliance.class);
    public static final Supplier<BlockEntityType<ApplianceBlockEntity>> APPLIANCE_ENTITY;
    public static final Supplier<PhoneItem> PHONE = ITEMS.register("phone", PhoneItem::new);
    public static final Supplier<FlashlightItem> FLASHLIGHT = ITEMS.register("flashlight", FlashlightItem::new);

    static {
        for (Appliance kind : Appliance.values()) {
            APPLIANCES.put(kind, BLOCKS.register(kind.name().toLowerCase(java.util.Locale.ROOT),
                () -> new ApplianceBlock(BlockBehaviour.Properties.of(), kind)));
        }
        APPLIANCE_ENTITY = BLOCK_ENTITIES.register("appliance", () -> BlockEntityType.Builder.of(ApplianceBlockEntity::new,
            APPLIANCES.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    }

    public ExampleMod(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
