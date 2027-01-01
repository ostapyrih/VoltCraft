package com.ostapyrih.voltcraft.datagen;

import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.data.loot.BlockLootSubProvider;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import java.util.Set;

/**
 * Generates loot tables so all VoltCraft blocks drop themselves or appropriate raw ores when mined.
 */
public class VoltcraftBlockLootTableGenerator extends BlockLootSubProvider {

    private static final float SILVER_CHANCE = 0.25f;

    public VoltcraftBlockLootTableGenerator(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return VoltcraftBlocks.ALL_BLOCKS.values();
    }

    /** Galena is the main ore of silver too: one ore in four also yields a silver nugget. */
    private LootTable.Builder createGalenaDrop(Block block) {
        return createOreDrop(block, VoltcraftItems.RAW_GALENA).withPool(LootPool.lootPool()
            .when(hasSilkTouch().invert())
            .when(LootItemRandomChanceCondition.randomChance(SILVER_CHANCE))
            .add(applyExplosionDecay(block, LootItem.lootTableItem(VoltcraftItems.SILVER_NUGGET))));
    }

    /** The pack in the player's hand is as full and as worn as it was on the ground. */
    private void dropPack(Block block) {
        add(block, b -> LootTable.lootTable().withPool(applyExplosionCondition(b, LootPool.lootPool()
            .add(LootItem.lootTableItem(b).apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(VoltcraftDataComponents.BATTERY_CHARGE)
                .include(VoltcraftDataComponents.BATTERY_HEALTH)
                .include(VoltcraftDataComponents.BATTERY_TEMPERATURE))))));
    }

    @Override
    protected void generate() {
        // Ores drop raw ore items (with Silk Touch dropping the ore block)
        add(VoltcraftBlocks.ORE_BAUXITE, block -> createOreDrop(block, VoltcraftItems.RAW_BAUXITE));
        add(VoltcraftBlocks.DEEPSLATE_ORE_BAUXITE, block -> createOreDrop(block, VoltcraftItems.RAW_BAUXITE));
        add(VoltcraftBlocks.ORE_GALENA, this::createGalenaDrop);
        add(VoltcraftBlocks.DEEPSLATE_ORE_GALENA, this::createGalenaDrop);
        add(VoltcraftBlocks.ORE_SPHALERITE, block -> createOreDrop(block, VoltcraftItems.RAW_SPHALERITE));
        add(VoltcraftBlocks.DEEPSLATE_ORE_SPHALERITE, block -> createOreDrop(block, VoltcraftItems.RAW_SPHALERITE));
        add(VoltcraftBlocks.ORE_SPODUMENE, block -> createOreDrop(block, VoltcraftItems.RAW_SPODUMENE));
        add(VoltcraftBlocks.DEEPSLATE_ORE_SPODUMENE, block -> createOreDrop(block, VoltcraftItems.RAW_SPODUMENE));
        add(VoltcraftBlocks.ORE_PENTLANDITE, block -> createOreDrop(block, VoltcraftItems.RAW_PENTLANDITE));
        add(VoltcraftBlocks.DEEPSLATE_ORE_PENTLANDITE, block -> createOreDrop(block, VoltcraftItems.RAW_PENTLANDITE));
        add(VoltcraftBlocks.ORE_HIGH_PURITY_QUARTZ, block -> createOreDrop(block, VoltcraftItems.PURE_SILICA_DUST));
        add(VoltcraftBlocks.DEEPSLATE_ORE_QUARTZ, block -> createOreDrop(block, VoltcraftItems.PURE_SILICA_DUST));

        // Cables drop themselves
        dropSelf(VoltcraftBlocks.CABLE_COPPER_BARE);
        dropSelf(VoltcraftBlocks.CABLE_ALUMINUM_TRANSMISSION);
        dropSelf(VoltcraftBlocks.CABLE_STEEL_FENCE);
        dropSelf(VoltcraftBlocks.CABLE_NICHROME_HEATING);
        dropSelf(VoltcraftBlocks.CONDUIT_SUPERCONDUCTOR);

        // Switchgear drop themselves
        dropSelf(VoltcraftBlocks.COPPER_BUSBAR);
        dropSelf(VoltcraftBlocks.JUNCTION_BOX);
        dropSelf(VoltcraftBlocks.LIGHT_SWITCH);
        dropSelf(VoltcraftBlocks.WALL_GLAND);
        dropSelf(VoltcraftBlocks.SOCKET_SINGLE);
        dropSelf(VoltcraftBlocks.SOCKET_DOUBLE);
        dropSelf(VoltcraftBlocks.SOCKET_USB);
        dropSelf(VoltcraftBlocks.SOCKET_USB_DC);
        dropSelf(VoltcraftBlocks.DC_TERMINAL);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_FOLDING_25);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_FOLDING_50);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_FOLDING_100);
        dropPack(VoltcraftBlocks.POWER_BANK_37);
        dropPack(VoltcraftBlocks.POWER_BANK_74);
        dropPack(VoltcraftBlocks.POWER_STATION_256);
        dropPack(VoltcraftBlocks.POWER_STATION_1024);
        dropPack(VoltcraftBlocks.POWER_STATION_3600);
        dropSelf(VoltcraftBlocks.SOCKET_CEE_16);
        dropSelf(VoltcraftBlocks.SOCKET_CEE_32);
        dropSelf(VoltcraftBlocks.EXTENSION_LEAD_5);
        dropSelf(VoltcraftBlocks.EXTENSION_LEAD_10);
        add(VoltcraftBlocks.ENERGY_METER, meter -> LootTable.lootTable().withPool(applyExplosionCondition(meter, LootPool.lootPool()
            .add(LootItem.lootTableItem(meter).apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(VoltcraftDataComponents.METERED_WATT_HOURS))))));
        dropSelf(VoltcraftBlocks.DISTRIBUTION_PANEL);
        dropSelf(VoltcraftBlocks.JUNCTION_BOX_OUTDOOR);
        dropSelf(VoltcraftBlocks.SWITCH_TWO_WAY);
        dropSelf(VoltcraftBlocks.SWITCH_CROSSOVER);
        dropSelf(VoltcraftBlocks.DIMMER);
        dropSelf(VoltcraftBlocks.TIMER_SWITCH);
        dropSelf(VoltcraftBlocks.SOCKET_OUTDOOR);
        dropSelf(VoltcraftBlocks.SOCKET_METER);
        dropSelf(VoltcraftBlocks.MODULAR_PANEL_6);
        dropSelf(VoltcraftBlocks.MODULAR_PANEL_12);
        dropSelf(VoltcraftBlocks.KNIFE_SWITCH);
        dropSelf(VoltcraftBlocks.CIRCUIT_BREAKER);
        dropSelf(VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        dropSelf(VoltcraftBlocks.FUSE_BOX);
        dropSelf(VoltcraftBlocks.CONTACTOR_RELAY);

        // Stationary BESS blocks drop themselves
        dropPack(VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
        dropPack(VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID);
        dropPack(VoltcraftBlocks.BATTERY_BLOCK_LTO);
        dropSelf(VoltcraftBlocks.BATTERY_RACK_MODULAR);
        dropSelf(VoltcraftBlocks.BATTERY_CHARGER);
        dropSelf(VoltcraftBlocks.BATTERY_CHARGER_MAINS);
        dropSelf(VoltcraftBlocks.BATTERY_BENCH);
        dropSelf(VoltcraftBlocks.CAPACITOR_BANK);
        dropPack(VoltcraftBlocks.BATTERY_BLOCK_NIMH);
        dropPack(VoltcraftBlocks.BATTERY_BLOCK_NICD);

        // Power Conversion blocks drop themselves
        dropSelf(VoltcraftBlocks.CONVERTER_DC_BUCK);
        dropSelf(VoltcraftBlocks.CONVERTER_DC_BOOST);
        dropSelf(VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST);
        dropSelf(VoltcraftBlocks.REGULATOR_LINEAR_LDO);

        dropSelf(VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN);
        dropSelf(VoltcraftBlocks.TRANSFORMER_AC_STEP_UP);

        dropSelf(VoltcraftBlocks.RECTIFIER_BRIDGE);
        dropSelf(VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS);
        dropSelf(VoltcraftBlocks.RECTIFIER_THREE_PHASE);

        dropSelf(VoltcraftBlocks.INVERTER_SQUARE_WAVE);
        dropSelf(VoltcraftBlocks.INVERTER_MODIFIED_SINE);
        dropSelf(VoltcraftBlocks.INVERTER_PURE_SINE);
        dropSelf(VoltcraftBlocks.INVERTER_GRID_TIE);
        dropSelf(VoltcraftBlocks.INVERTER_HYBRID_ESS);

        dropSelf(VoltcraftBlocks.CONVERTER_EU);
        dropSelf(VoltcraftBlocks.CONVERTER_FE);

        // Power Generation & Renewable Systems drop themselves
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_POLYCRYSTALLINE);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_THIN_FILM);
        dropSelf(VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR);
        dropSelf(VoltcraftBlocks.CHARGE_CONTROLLER_MPPT);
        dropSelf(VoltcraftBlocks.GENERATOR_HAND_CRANK);
        dropSelf(VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER);
        dropSelf(VoltcraftBlocks.GENERATOR_THREE_PHASE);

        // Creative Testing blocks drop themselves
        dropSelf(VoltcraftBlocks.CREATIVE_GENERATOR);
        dropSelf(VoltcraftBlocks.CREATIVE_LOAD);
    }
}
