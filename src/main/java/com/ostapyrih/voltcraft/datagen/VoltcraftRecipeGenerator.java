package com.ostapyrih.voltcraft.datagen;

import java.util.Arrays;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.item.PanelModuleItem;
import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.PackOutput;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Generates vanilla furnace, blast furnace, and crafting recipes for all VoltCraft metallurgy, conductors, switchgear, electronics, battery storage, and power conversion.
 */
public class VoltcraftRecipeGenerator extends RecipeProvider {

    public VoltcraftRecipeGenerator(PackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // ==================== 1. ORE SMELTING & BLASTING ====================\
        // Aluminum (Bauxite)
        List<ItemLike> bauxiteInputs = List.of(
            VoltcraftItems.RAW_BAUXITE,
            VoltcraftBlocks.ORE_BAUXITE,
            VoltcraftBlocks.DEEPSLATE_ORE_BAUXITE
        );
        smelting(output, bauxiteInputs, RecipeCategory.MISC, VoltcraftItems.ALUMINUM_INGOT, 0.7f, 200, "aluminum_ingot");
        blasting(output, bauxiteInputs, RecipeCategory.MISC, VoltcraftItems.ALUMINUM_INGOT, 0.7f, 100, "aluminum_ingot");

        // Lead (Galena)
        List<ItemLike> galenaInputs = List.of(
            VoltcraftItems.RAW_GALENA,
            VoltcraftBlocks.ORE_GALENA,
            VoltcraftBlocks.DEEPSLATE_ORE_GALENA
        );
        smelting(output, galenaInputs, RecipeCategory.MISC, VoltcraftItems.LEAD_INGOT, 0.7f, 200, "lead_ingot");
        blasting(output, galenaInputs, RecipeCategory.MISC, VoltcraftItems.LEAD_INGOT, 0.7f, 100, "lead_ingot");

        // Zinc (Sphalerite)
        List<ItemLike> sphaleriteInputs = List.of(
            VoltcraftItems.RAW_SPHALERITE,
            VoltcraftBlocks.ORE_SPHALERITE,
            VoltcraftBlocks.DEEPSLATE_ORE_SPHALERITE
        );
        smelting(output, sphaleriteInputs, RecipeCategory.MISC, VoltcraftItems.ZINC_INGOT, 0.7f, 200, "zinc_ingot");
        blasting(output, sphaleriteInputs, RecipeCategory.MISC, VoltcraftItems.ZINC_INGOT, 0.7f, 100, "zinc_ingot");

        // Lithium (Spodumene)
        List<ItemLike> spodumeneInputs = List.of(
            VoltcraftItems.RAW_SPODUMENE,
            VoltcraftBlocks.ORE_SPODUMENE,
            VoltcraftBlocks.DEEPSLATE_ORE_SPODUMENE
        );
        smelting(output, spodumeneInputs, RecipeCategory.MISC, VoltcraftItems.LITHIUM_INGOT, 0.7f, 200, "lithium_ingot");
        blasting(output, spodumeneInputs, RecipeCategory.MISC, VoltcraftItems.LITHIUM_INGOT, 0.7f, 100, "lithium_ingot");

        // Nickel (Pentlandite)
        List<ItemLike> pentlanditeInputs = List.of(
            VoltcraftItems.RAW_PENTLANDITE,
            VoltcraftBlocks.ORE_PENTLANDITE,
            VoltcraftBlocks.DEEPSLATE_ORE_PENTLANDITE
        );
        smelting(output, pentlanditeInputs, RecipeCategory.MISC, VoltcraftItems.NICKEL_INGOT, 0.7f, 200, "nickel_ingot");
        blasting(output, pentlanditeInputs, RecipeCategory.MISC, VoltcraftItems.NICKEL_INGOT, 0.7f, 100, "nickel_ingot");

        // High-Purity Quartz -> High-Purity Silica Dust
        List<ItemLike> quartzInputs = List.of(
            VoltcraftBlocks.ORE_HIGH_PURITY_QUARTZ,
            VoltcraftBlocks.DEEPSLATE_ORE_QUARTZ
        );
        smelting(output, quartzInputs, RecipeCategory.MISC, VoltcraftItems.PURE_SILICA_DUST, 0.7f, 200, "pure_silica_dust");
        blasting(output, quartzInputs, RecipeCategory.MISC, VoltcraftItems.PURE_SILICA_DUST, 0.7f, 100, "pure_silica_dust");

        // Silver Nugget <-> Silver Ingot
        nineBlockStorageRecipes(output, 
            RecipeCategory.MISC,
            VoltcraftItems.SILVER_NUGGET,
            RecipeCategory.MISC,
            VoltcraftItems.SILVER_INGOT,
            Voltcraft.MOD_ID + ":silver_ingot", null,
            Voltcraft.MOD_ID + ":silver_nugget", null
        );

        // Rubber Sheet Smelting from Slime Ball
        smelting(output, List.of(Items.SLIME_BALL), RecipeCategory.MISC, VoltcraftItems.RUBBER_SHEET, 0.35f, 200, "rubber_sheet");
        blasting(output, List.of(Items.SLIME_BALL), RecipeCategory.MISC, VoltcraftItems.RUBBER_SHEET, 0.35f, 100, "rubber_sheet");

        // ==================== 2. SPECIALIZED ALLOYS ====================\
        // Fuse Alloy Ingot (Lead + Zinc)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.FUSE_ALLOY_INGOT, 2)
            .requires(metal(VoltcraftItems.LEAD_INGOT))
            .requires(metal(VoltcraftItems.ZINC_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.LEAD_INGOT), has(metal(VoltcraftItems.LEAD_INGOT)))
            .unlockedBy(getHasName(VoltcraftItems.ZINC_INGOT), has(metal(VoltcraftItems.ZINC_INGOT)))
            .save(output);

        // Nichrome Ingot (Nickel + Iron)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.NICHROME_INGOT, 2)
            .requires(metal(VoltcraftItems.NICKEL_INGOT))
            .requires(Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.NICKEL_INGOT), has(metal(VoltcraftItems.NICKEL_INGOT)))
            .save(output);

        // Rubber Sheet (Slime + Coal/Charcoal shapeless)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.RUBBER_SHEET, 2)
            .requires(Items.SLIME_BALL)
            .requires(Items.COAL)
            .unlockedBy(getHasName(Items.SLIME_BALL), has(Items.SLIME_BALL))
            .save(output, Voltcraft.MOD_ID + ":rubber_sheet_from_coal");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.RUBBER_SHEET, 2)
            .requires(Items.SLIME_BALL)
            .requires(Items.CHARCOAL)
            .unlockedBy(getHasName(Items.SLIME_BALL), has(Items.SLIME_BALL))
            .save(output, Voltcraft.MOD_ID + ":rubber_sheet_from_charcoal");

        // Dandelion latex is real natural rubber, and does not depend on finding a swamp
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.RUBBER_SHEET, 1)
            .requires(Items.DANDELION, 4)
            .requires(ItemTags.COALS)
            .unlockedBy(getHasName(Items.DANDELION), has(Items.DANDELION))
            .save(output, Voltcraft.MOD_ID + ":rubber_sheet_from_dandelion");

        // ==================== 3. SEMICONDUCTOR CHAIN ====================\
        // Silicon Boule (4x Silica Dust + Coal)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.SILICON_BOULE, 1)
            .requires(VoltcraftItems.PURE_SILICA_DUST)
            .requires(VoltcraftItems.PURE_SILICA_DUST)
            .requires(VoltcraftItems.PURE_SILICA_DUST)
            .requires(VoltcraftItems.PURE_SILICA_DUST)
            .requires(Items.COAL)
            .unlockedBy(getHasName(VoltcraftItems.PURE_SILICA_DUST), has(VoltcraftItems.PURE_SILICA_DUST))
            .save(output);

        // Silicon Wafer (Silicon Boule + Iron Ingot / Shears)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.SILICON_WAFER, 8)
            .requires(VoltcraftItems.SILICON_BOULE)
            .requires(Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.SILICON_BOULE), has(VoltcraftItems.SILICON_BOULE))
            .save(output);

        // Doped P-Wafer (Silicon Wafer + Redstone Dust)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.DOPED_WAFER_P, 1)
            .requires(VoltcraftItems.SILICON_WAFER)
            .requires(Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.SILICON_WAFER), has(VoltcraftItems.SILICON_WAFER))
            .save(output);

        // Doped N-Wafer (Silicon Wafer + Glowstone Dust)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.DOPED_WAFER_N, 1)
            .requires(VoltcraftItems.SILICON_WAFER)
            .requires(Items.GLOWSTONE_DUST)
            .unlockedBy(getHasName(VoltcraftItems.SILICON_WAFER), has(VoltcraftItems.SILICON_WAFER))
            .save(output);

        // Photovoltaic Cell
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.PHOTOVOLTAIC_CELL, 3)
            .pattern("SGS")
            .pattern("NPN")
            .pattern("CAC")
            .define('S', VoltcraftItemTagGenerator.SILVER_NUGGETS)
            .define('G', Items.GLASS_PANE)
            .define('N', VoltcraftItems.DOPED_WAFER_N)
            .define('P', VoltcraftItems.DOPED_WAFER_P)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.DOPED_WAFER_P), has(VoltcraftItems.DOPED_WAFER_P))
            .save(output);

        // ==================== 4. DISCRETE ELECTRONIC COMPONENTS ====================\
        // Multimeter: empty chassis, cells are added by hand
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.MULTIMETER)
            .pattern("RGR")
            .pattern("WMW")
            .pattern("RDR")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('G', Items.GLASS_PANE)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('D', Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.ELECTRICIAN_GLOVES)
            .pattern("R R")
            .pattern("RLR")
            .pattern("RLR")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('L', Items.LEATHER)
            .unlockedBy(getHasName(VoltcraftItems.RUBBER_SHEET), has(VoltcraftItems.RUBBER_SHEET))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.CLAMP_METER)
            .pattern("NTN")
            .pattern("IWI")
            .pattern("CPC")
            .define('N', Items.IRON_NUGGET)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('I', Items.IRON_INGOT)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('P', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.OSCILLOSCOPE_TABLET)
            .pattern("GGG")
            .pattern("WMW")
            .pattern("ABA")
            .define('G', Items.GLASS_PANE)
            .define('W', VoltcraftItems.CABLE_GOLD_BUS)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('B', VoltcraftItems.COPPER_BUSBAR)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // The spyglass gives the lens
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.THERMAL_IMAGING_CAMERA)
            .pattern("LNA")
            .pattern("SMI")
            .pattern("ABA")
            .define('L', Items.SPYGLASS)
            .define('N', Items.GOLD_NUGGET)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftItems.COPPER_BUSBAR)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VoltcraftItems.WIRE_STRIPPER_PLIERS)
            .pattern("IS")
            .pattern("RI")
            .pattern("RR")
            .define('I', Items.IRON_INGOT)
            .define('S', Items.SHEARS)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.RUBBER_SHEET), has(VoltcraftItems.RUBBER_SHEET))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.FUSE_CARTRIDGE_10A, 4)
            .requires(Items.GLASS_PANE)
            .requires(VoltcraftItems.FUSE_ALLOY_INGOT)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.FUSE_ALLOY_INGOT), has(VoltcraftItems.FUSE_ALLOY_INGOT))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.FUSE_CARTRIDGE_16A, 4)
            .requires(Items.GLASS_PANE)
            .requires(VoltcraftItems.FUSE_ALLOY_INGOT)
            .requires(Items.IRON_NUGGET)
            .unlockedBy(getHasName(VoltcraftItems.FUSE_ALLOY_INGOT), has(VoltcraftItems.FUSE_ALLOY_INGOT))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.FUSE_CARTRIDGE_32A, 4)
            .requires(Items.GLASS_PANE)
            .requires(VoltcraftItems.FUSE_ALLOY_INGOT)
            .requires(VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.FUSE_ALLOY_INGOT), has(VoltcraftItems.FUSE_ALLOY_INGOT))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.FUSE_CARTRIDGE_64A, 4)
            .requires(Items.TERRACOTTA)
            .requires(VoltcraftItems.FUSE_ALLOY_INGOT)
            .requires(VoltcraftItemTagGenerator.SILVER_NUGGETS)
            .unlockedBy(getHasName(VoltcraftItems.FUSE_ALLOY_INGOT), has(VoltcraftItems.FUSE_ALLOY_INGOT))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_CHARGER_MAINS)
            .pattern("IRI")
            .pattern("MTM")
            .pattern("CLC")
            .define('I', Items.IRON_INGOT)
            .define('R', VoltcraftBlocks.RECTIFIER_BRIDGE)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('L', VoltcraftItems.BMS_LOGIC_BOARD)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BENCH)
            .pattern("IMI")
            .pattern("VTB")
            .pattern("CLC")
            .define('I', Items.IRON_INGOT)
            .define('M', VoltcraftItems.MULTIMETER)
            .define('V', VoltcraftBlocks.RECTIFIER_BRIDGE)
            .define('T', Items.CRAFTING_TABLE)
            .define('B', VoltcraftBlocks.CONVERTER_DC_BUCK)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('L', VoltcraftItems.BMS_LOGIC_BOARD)
            .unlockedBy(getHasName(VoltcraftItems.MULTIMETER), has(VoltcraftItems.MULTIMETER))
            .save(output);

        // Power MOSFET Transistor
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.MOSFET_POWER_TRANSISTOR, 4)
            .pattern("RIR")
            .pattern("NPN")
            .pattern("CCC")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('I', Items.IRON_NUGGET)
            .define('N', VoltcraftItems.DOPED_WAFER_N)
            .define('P', VoltcraftItems.DOPED_WAFER_P)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.DOPED_WAFER_N), has(VoltcraftItems.DOPED_WAFER_N))
            .save(output);

        // Schottky Diode
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.SCHOTTKY_DIODE, 4)
            .pattern(" G ")
            .pattern("CNC")
            .pattern(" P ")
            .define('G', Items.GOLD_NUGGET)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('N', VoltcraftItems.DOPED_WAFER_N)
            .define('P', Items.GLASS_PANE)
            .unlockedBy(getHasName(VoltcraftItems.DOPED_WAFER_N), has(VoltcraftItems.DOPED_WAFER_N))
            .save(output);

        // Electrolytic Filter Capacitor
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC, 4)
            .pattern("RAR")
            .pattern("PGP")
            .pattern("CAC")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('P', Items.PAPER)
            .define('G', Items.GLOWSTONE_DUST)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.ALUMINUM_INGOT), has(metal(VoltcraftItems.ALUMINUM_INGOT)))
            .save(output);

        // Copper Magnet Wire
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VoltcraftItems.COPPER_MAGNET_WIRE, 8)
            .requires(Items.COPPER_INGOT)
            .requires(Items.REDSTONE)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Laminated Transformer Core
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.TRANSFORMER_CORE_LAMINATED, 2)
            .pattern("ISI")
            .pattern("III")
            .pattern("ISI")
            .define('I', Items.IRON_INGOT)
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .unlockedBy(getHasName(VoltcraftItems.PURE_SILICA_DUST), has(VoltcraftItems.PURE_SILICA_DUST))
            .save(output);

        // BMS Logic Board
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BMS_LOGIC_BOARD, 1)
            .pattern("GMG")
            .pattern("DRS")
            .pattern("CWC")
            .define('G', VoltcraftItems.CABLE_GOLD_BUS)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('R', Items.REPEATER)
            .define('S', VoltcraftItemTagGenerator.SILVER_NUGGETS)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('W', VoltcraftItems.SILICON_WAFER)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // ==================== 5. CABLES & CONDUCTORS ====================\
        // Bare Copper Wire (3 Copper Ingots -> 6 Wire)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CABLE_COPPER_BARE, 6)
            .pattern("CCC")
            .define('C', Items.COPPER_INGOT)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Insulated Copper Cable (Rubber + Bare Copper + Rubber)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_COPPER_INSULATED, 6)
            .pattern("RRR")
            .pattern("CCC")
            .pattern("RRR")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftBlocks.CABLE_COPPER_BARE), has(VoltcraftBlocks.CABLE_COPPER_BARE))
            .save(output);

        // Heavy Industrial Copper Cable
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_COPPER_HEAVY, 6)
            .pattern("IRI")
            .pattern("CCC")
            .pattern("IRI")
            .define('I', Items.IRON_INGOT)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        // Aluminum Overhead Transmission Line
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CABLE_ALUMINUM_TRANSMISSION, 16)
            .pattern("AAA")
            .pattern("ASA")
            .pattern("AAA")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('S', Items.STRING)
            .unlockedBy(getHasName(VoltcraftItems.ALUMINUM_INGOT), has(metal(VoltcraftItems.ALUMINUM_INGOT)))
            .save(output);

        // Silver Precision Wire
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_SILVER_PRECISION, 8)
            .pattern("SSS")
            .pattern("RPR")
            .define('S', metal(VoltcraftItems.SILVER_INGOT))
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('P', Items.PAPER)
            .unlockedBy(getHasName(VoltcraftItems.SILVER_INGOT), has(metal(VoltcraftItems.SILVER_INGOT)))
            .save(output);

        // Gold Bus Cable
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_GOLD_BUS, 8)
            .pattern("GGG")
            .pattern("RPR")
            .define('G', Items.GOLD_INGOT)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('P', Items.GLASS_PANE)
            .unlockedBy(getHasName(Items.GOLD_INGOT), has(Items.GOLD_INGOT))
            .save(output);

        // Steel Security Fence Wire
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CABLE_STEEL_FENCE, 12)
            .pattern("NIN")
            .pattern("IZI")
            .pattern("NIN")
            .define('N', Items.IRON_NUGGET)
            .define('I', Items.IRON_INGOT)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.ZINC_INGOT), has(metal(VoltcraftItems.ZINC_INGOT)))
            .save(output);

        // Nichrome Heating Wire
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CABLE_NICHROME_HEATING, 8)
            .pattern("CNC")
            .pattern("NTN")
            .pattern("CNC")
            .define('C', Items.CLAY_BALL)
            .define('N', VoltcraftItems.NICHROME_INGOT)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(VoltcraftItems.NICHROME_INGOT), has(VoltcraftItems.NICHROME_INGOT))
            .save(output);

        // Superconductor Cryogenic Conduit
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONDUIT_SUPERCONDUCTOR, 4)
            .pattern("AGA")
            .pattern("CSC")
            .pattern("AWA")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('G', Items.GLASS_PANE)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('S', Items.NETHER_STAR)
            .define('W', Items.WATER_BUCKET)
            .unlockedBy(getHasName(Items.NETHER_STAR), has(Items.NETHER_STAR))
            .save(output);

        // ==================== 6. SWITCHGEAR & SAFETY HARDWARE ====================\
        // Copper Busbar
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.COPPER_BUSBAR, 4)
            .pattern("CCC")
            .pattern("CCC")
            .pattern("SSS")
            .define('C', Items.COPPER_INGOT)
            .define('S', Items.SMOOTH_STONE)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Junction Box
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.JUNCTION_BOX, 2)
            .pattern("ICI")
            .pattern("CTC")
            .pattern("ICI")
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(VoltcraftBlocks.CABLE_COPPER_BARE), has(VoltcraftBlocks.CABLE_COPPER_BARE))
            .save(output);

        // Wall gland: two caps and the pipe between them
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.WALL_GLAND, 2)
            .pattern("RIR")
            .pattern("CCC")
            .pattern("RIR")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        // House wiring
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_MAINS, 2)
            .pattern("CRC")
            .pattern("CRC")
            .pattern("CRC")
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        // Mains cords: as many wires as cores, pins of copper
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_EURO, 1)
            .pattern("CWC")
            .pattern(" W ")
            .pattern(" R ")
            .define('C', Items.COPPER_INGOT)
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_USB, 2)
            .pattern("NWN")
            .pattern(" W ")
            .pattern(" R ")
            .define('N', Items.IRON_NUGGET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        // A small switching supply: transistor, tiny transformer, two pins, plastic case
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.ADAPTER_USB, 1)
            .pattern("N N")
            .pattern("RMR")
            .pattern("RWR")
            .define('N', Items.IRON_NUGGET)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // Low voltage: more smoothing for 12 and 24 V, two transistors for USB-C
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.ADAPTER_DC_12, 1)
            .pattern("N N")
            .pattern("RMR")
            .pattern("WCW")
            .define('C', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.ADAPTER_DC_24, 1)
            .pattern("N N")
            .pattern("RMR")
            .pattern("CWC")
            .define('C', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.ADAPTER_USB_C, 1)
            .pattern("N N")
            .pattern("MCM")
            .pattern("RWR")
            .define('C', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_DC_12, 2)
            .pattern("NWN")
            .pattern(" W ")
            .pattern("KR ")
            .define('K', Items.BLACK_DYE)
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_DC_24, 2)
            .pattern("NWN")
            .pattern(" W ")
            .pattern("YR ")
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('Y', Items.YELLOW_DYE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_USB_C, 2)
            .pattern("NWN")
            .pattern("NWN")
            .pattern(" R ")
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CABLE_LOW_VOLTAGE, 4)
            .pattern("WRW")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_USB, 1)
            .pattern("NSN")
            .pattern(" A ")
            .define('A', VoltcraftItems.ADAPTER_USB)
            .define('N', Items.IRON_NUGGET)
            .define('S', VoltcraftBlocks.SOCKET_SINGLE)
            .unlockedBy(getHasName(VoltcraftItems.ADAPTER_USB), has(VoltcraftItems.ADAPTER_USB))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_USB_DC, 1)
            .pattern("NTN")
            .pattern("RMR")
            .pattern("RWR")
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('T', Items.TERRACOTTA)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.DC_TERMINAL, 2)
            .pattern("NTN")
            .pattern("WRW")
            .define('N', Items.IRON_NUGGET)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('T', Items.TERRACOTTA)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_SCHUKO, 1)
            .pattern("CWC")
            .pattern("RWR")
            .pattern(" W ")
            .define('C', Items.COPPER_INGOT)
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_CEE_16, 1)
            .pattern("CWC")
            .pattern("WWW")
            .pattern("DWR")
            .define('C', Items.COPPER_INGOT)
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('D', Items.RED_DYE)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_CEE_32, 1)
            .pattern("CWC")
            .pattern("WWW")
            .pattern("DWR")
            .define('C', Items.COPPER_INGOT)
            .define('W', VoltcraftItems.CABLE_COPPER_HEAVY)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('D', Items.RED_DYE)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_HEAVY), has(VoltcraftItems.CABLE_COPPER_HEAVY))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.LIGHT_SWITCH, 2)
            .pattern("TLT")
            .pattern(" C ")
            .define('T', Items.TERRACOTTA)
            .define('L', Items.LEVER)
            .define('C', Items.COPPER_INGOT)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_SINGLE, 2)
            .pattern("CTC")
            .pattern("RTR")
            .define('C', Items.COPPER_INGOT)
            .define('T', Items.TERRACOTTA)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.RUBBER_SHEET), has(VoltcraftItems.RUBBER_SHEET))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_DOUBLE, 1)
            .pattern("SS")
            .define('S', VoltcraftBlocks.SOCKET_SINGLE)
            .unlockedBy(getHasName(VoltcraftBlocks.SOCKET_SINGLE), has(VoltcraftBlocks.SOCKET_SINGLE))
            .save(output);

        // Five contacts in a red shell.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_CEE_16, 1)
            .pattern("CCC")
            .pattern("CDC")
            .pattern("RRR")
            .define('C', Items.COPPER_INGOT)
            .define('D', Items.RED_DYE)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.RUBBER_SHEET), has(VoltcraftItems.RUBBER_SHEET))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_CEE_32, 1)
            .pattern("CCC")
            .pattern("CSC")
            .pattern("RRR")
            .define('C', Items.COPPER_INGOT)
            .define('S', VoltcraftBlocks.SOCKET_CEE_16)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftBlocks.SOCKET_CEE_16), has(VoltcraftBlocks.SOCKET_CEE_16))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.EXTENSION_LEAD_5, 1)
            .pattern("WWW")
            .pattern("WRW")
            .pattern("S S")
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('S', VoltcraftBlocks.SOCKET_DOUBLE)
            .unlockedBy(getHasName(VoltcraftBlocks.SOCKET_DOUBLE), has(VoltcraftBlocks.SOCKET_DOUBLE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.EXTENSION_LEAD_10, 1)
            .pattern("WWW")
            .pattern("WEW")
            .pattern("RRR")
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('E', VoltcraftBlocks.EXTENSION_LEAD_5)
            .unlockedBy(getHasName(VoltcraftBlocks.EXTENSION_LEAD_5), has(VoltcraftBlocks.EXTENSION_LEAD_5))
            .save(output);

        // Two coils on a core turn an aluminium disc, as in an induction meter.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.ENERGY_METER, 1)
            .pattern("IGI")
            .pattern("WAW")
            .pattern("ICI")
            .define('I', Items.IRON_INGOT)
            .define('G', Items.GLASS_PANE)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('C', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.DISTRIBUTION_PANEL, 1)
            .pattern("IBI")
            .pattern("BUB")
            .pattern("IBI")
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftBlocks.CIRCUIT_BREAKER)
            .define('U', VoltcraftBlocks.COPPER_BUSBAR)
            .unlockedBy(getHasName(VoltcraftBlocks.CIRCUIT_BREAKER), has(VoltcraftBlocks.CIRCUIT_BREAKER))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.JUNCTION_BOX_OUTDOOR, 1)
            .requires(VoltcraftBlocks.JUNCTION_BOX)
            .requires(VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftBlocks.JUNCTION_BOX), has(VoltcraftBlocks.JUNCTION_BOX))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_OUTDOOR, 1)
            .requires(VoltcraftBlocks.SOCKET_SINGLE)
            .requires(VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftBlocks.SOCKET_SINGLE), has(VoltcraftBlocks.SOCKET_SINGLE))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SWITCH_TWO_WAY, 1)
            .requires(VoltcraftBlocks.LIGHT_SWITCH)
            .requires(Items.COPPER_INGOT)
            .unlockedBy(getHasName(VoltcraftBlocks.LIGHT_SWITCH), has(VoltcraftBlocks.LIGHT_SWITCH))
            .save(output);

        // Two changeover contacts on one rocker
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SWITCH_CROSSOVER, 1)
            .requires(VoltcraftBlocks.SWITCH_TWO_WAY)
            .requires(VoltcraftBlocks.SWITCH_TWO_WAY)
            .unlockedBy(getHasName(VoltcraftBlocks.SWITCH_TWO_WAY), has(VoltcraftBlocks.SWITCH_TWO_WAY))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.DIMMER, 1)
            .requires(VoltcraftBlocks.LIGHT_SWITCH)
            .requires(VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftBlocks.LIGHT_SWITCH), has(VoltcraftBlocks.LIGHT_SWITCH))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.TIMER_SWITCH, 1)
            .requires(VoltcraftBlocks.LIGHT_SWITCH)
            .requires(Items.CLOCK)
            .unlockedBy(getHasName(VoltcraftBlocks.LIGHT_SWITCH), has(VoltcraftBlocks.LIGHT_SWITCH))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOCKET_METER, 1)
            .requires(VoltcraftBlocks.SOCKET_SINGLE)
            .requires(VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .requires(Items.GLASS_PANE)
            .unlockedBy(getHasName(VoltcraftBlocks.SOCKET_SINGLE), has(VoltcraftBlocks.SOCKET_SINGLE))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.MODULAR_PANEL_6, 1)
            .pattern("III")
            .pattern("TUT")
            .pattern("III")
            .define('I', Items.IRON_INGOT)
            .define('T', Items.TERRACOTTA)
            .define('U', VoltcraftBlocks.COPPER_BUSBAR)
            .unlockedBy(getHasName(VoltcraftBlocks.COPPER_BUSBAR), has(VoltcraftBlocks.COPPER_BUSBAR))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.MODULAR_PANEL_12, 1)
            .requires(VoltcraftBlocks.MODULAR_PANEL_6)
            .requires(VoltcraftBlocks.MODULAR_PANEL_6)
            .unlockedBy(getHasName(VoltcraftBlocks.MODULAR_PANEL_6), has(VoltcraftBlocks.MODULAR_PANEL_6))
            .save(output);

        // The coil opens it at once, the strip of two metals after a while.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PanelModuleItem.of(PanelModule.B6), 3)
            .pattern("TLT")
            .pattern("WNW")
            .pattern("TCT")
            .define('T', Items.TERRACOTTA)
            .define('L', Items.LEVER)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('N', Items.IRON_INGOT)
            .define('C', Items.COPPER_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        // Alone in the grid a breaker becomes the next one of the row, and the last one the first again.
        List<PanelModule> breakers = Arrays.stream(PanelModule.values()).filter(PanelModule::isBreaker).toList();
        for (int i = 0; i < breakers.size(); i++) {
            Item from = PanelModuleItem.of(breakers.get(i));
            PanelModule to = breakers.get((i + 1) % breakers.size());
            ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, PanelModuleItem.of(to))
                .requires(from)
                .unlockedBy(getHasName(from), has(from))
                .save(output, ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "panel_module_" + to.getSerializedName() + "_from_" + breakers.get(i).getSerializedName()));
        }

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, PanelModuleItem.of(PanelModule.RESIDUAL_30), 1)
            .requires(PanelModuleItem.of(PanelModule.B6))
            .requires(VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(PanelModuleItem.of(PanelModule.B6)), has(PanelModuleItem.of(PanelModule.B6)))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, PanelModuleItem.of(PanelModule.RESIDUAL_100), 1)
            .requires(PanelModuleItem.of(PanelModule.RESIDUAL_30))
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(PanelModuleItem.of(PanelModule.RESIDUAL_30)), has(PanelModuleItem.of(PanelModule.RESIDUAL_30)))
            .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, PanelModuleItem.of(PanelModule.VOLTAGE_RELAY), 1)
            .requires(VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .requires(Items.GLASS_PANE)
            .requires(Items.IRON_INGOT)
            .requires(Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // Manual Knife Switch
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.KNIFE_SWITCH, 1)
            .pattern(" CL")
            .pattern("CCS")
            .pattern("TTT")
            .define('C', Items.COPPER_INGOT)
            .define('L', Items.LEVER)
            .define('S', Items.SMOOTH_STONE)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Cartridge Fuse Box
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.FUSE_BOX, 1)
            .pattern("TGT")
            .pattern("CFC")
            .pattern("TRT")
            .define('T', Items.TERRACOTTA)
            .define('G', Items.GLASS_PANE)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('F', Items.IRON_NUGGET)
            .define('R', Items.REDSTONE)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Resettable Circuit Breaker
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CIRCUIT_BREAKER, 1)
            .pattern("ILI")
            .pattern("WNW")
            .pattern("TRT")
            .define('I', Items.IRON_INGOT)
            .define('L', Items.LEVER)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('N', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('T', Items.TERRACOTTA)
            .define('R', Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // Residual-current breaker: both wires go through one transformer core, whose coil sees only the difference
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER)
            .requires(VoltcraftBlocks.CIRCUIT_BREAKER)
            .requires(VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .requires(VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftBlocks.CIRCUIT_BREAKER), has(VoltcraftBlocks.CIRCUIT_BREAKER))
            .save(output);

        // Copper-bonded ground rod, one section each
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.GROUND_ROD, 3)
            .pattern("C")
            .pattern("I")
            .pattern("I")
            .define('C', Items.COPPER_INGOT)
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
            .save(output);

        // Contactor Relay
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONTACTOR_RELAY, 1)
            .pattern("ICI")
            .pattern("WNW")
            .pattern("TRT")
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('N', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('T', Items.TERRACOTTA)
            .define('R', Items.REPEATER)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        // ==================== 7. PORTABLE BATTERY CELLS ====================\
        // 18650 Li-Ion Cell (2x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_18650_LI_ION, 2)
            .pattern("ACA")
            .pattern("LSK")
            .pattern("AIA")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('C', Items.COPPER_INGOT)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('K', Items.COAL)
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.LITHIUM_INGOT), has(metal(VoltcraftItems.LITHIUM_INGOT)))
            .save(output);

        // 21700 High-Discharge Li-Ion Cell (2x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_21700_HIGH_DRAIN, 2)
            .pattern("NCN")
            .pattern("LSK")
            .pattern("AIA")
            .define('N', metal(VoltcraftItems.NICKEL_INGOT))
            .define('C', Items.COPPER_INGOT)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('K', Items.COAL)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.LITHIUM_INGOT), has(metal(VoltcraftItems.LITHIUM_INGOT)))
            .save(output);

        // Alkaline Cell (4x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_ALKALINE, 4)
            .pattern("NZN")
            .pattern("CRC")
            .pattern("NIN")
            .define('N', Items.IRON_NUGGET)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .define('C', Items.CHARCOAL)
            .define('R', Items.REDSTONE)
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.ZINC_INGOT), has(metal(VoltcraftItems.ZINC_INGOT)))
            .save(output);

        // AAA cells: the same chemistry with less of everything
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_ALKALINE_AAA, 6)
            .pattern("NZN")
            .pattern("CRC")
            .define('N', Items.IRON_NUGGET)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .define('C', Items.CHARCOAL)
            .define('R', Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.ZINC_INGOT), has(metal(VoltcraftItems.ZINC_INGOT)))
            .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_NIMH_AAA, 4)
            .pattern("NKN")
            .pattern("SZS")
            .define('N', Items.IRON_NUGGET)
            .define('K', metal(VoltcraftItems.NICKEL_INGOT))
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.NICKEL_INGOT), has(metal(VoltcraftItems.NICKEL_INGOT)))
            .save(output);

        // Zinc-Carbon Cell (4x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_ZINC_CARBON, 4)
            .pattern("PZP")
            .pattern("KYK")
            .pattern("PUP")
            .define('P', Items.PAPER)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .define('K', Items.CHARCOAL)
            .define('Y', Items.CLAY_BALL)
            .define('U', Items.COPPER_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.ZINC_INGOT), has(metal(VoltcraftItems.ZINC_INGOT)))
            .save(output);

        // CR2032 Lithium Coin Cell (4x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_COIN_CR2032, 4)
            .pattern("NLN")
            .pattern("CGC")
            .define('N', Items.IRON_NUGGET)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('C', Items.COPPER_INGOT)
            .define('G', Items.GLASS_PANE)
            .unlockedBy(getHasName(VoltcraftItems.LITHIUM_INGOT), has(metal(VoltcraftItems.LITHIUM_INGOT)))
            .save(output);

        // Li-SOCl2 Industrial Backup Cell (2x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_LISOCL2, 2)
            .pattern("ILI")
            .pattern("GBG")
            .pattern("INI")
            .define('I', Items.IRON_INGOT)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('G', Items.GLASS_PANE)
            .define('B', Items.BLAZE_POWDER)
            .define('N', Items.GOLD_NUGGET)
            .unlockedBy(getHasName(VoltcraftItems.LITHIUM_INGOT), has(metal(VoltcraftItems.LITHIUM_INGOT)))
            .save(output);

        // NiCd Rechargeable Cell (2x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_NICD, 2)
            .pattern("NKN")
            .pattern("YRY")
            .pattern("NDN")
            .define('N', Items.IRON_NUGGET)
            .define('K', metal(VoltcraftItems.NICKEL_INGOT))
            .define('Y', Items.CLAY_BALL)
            .define('R', Items.REDSTONE)
            .define('D', metal(VoltcraftItems.LEAD_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.NICKEL_INGOT), has(metal(VoltcraftItems.NICKEL_INGOT)))
            .save(output);

        // NiMH Rechargeable Cell (2x)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, VoltcraftItems.BATTERY_CELL_NIMH, 2)
            .pattern("NKN")
            .pattern("ASA")
            .pattern("NZN")
            .define('N', Items.IRON_NUGGET)
            .define('K', metal(VoltcraftItems.NICKEL_INGOT))
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('Z', metal(VoltcraftItems.ZINC_INGOT))
            .unlockedBy(getHasName(VoltcraftItems.NICKEL_INGOT), has(metal(VoltcraftItems.NICKEL_INGOT)))
            .save(output);

        // ==================== 8. STATIONARY BESS STORAGE BLOCKS ====================\
        // LiFePO4 Battery Block
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, 1)
            .pattern("IBI")
            .pattern("LML")
            .pattern("SRS")
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('S', Items.IRON_BLOCK)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // Lead-Acid Battery Bank
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID, 1)
            .pattern("LCL")
            .pattern("LWL")
            .pattern("TTT")
            .define('L', metal(VoltcraftItems.LEAD_INGOT))
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('W', Items.WATER_BUCKET)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(VoltcraftItems.LEAD_INGOT), has(metal(VoltcraftItems.LEAD_INGOT)))
            .save(output);

        // LTO Battery Block
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BLOCK_LTO, 1)
            .pattern("IGI")
            .pattern("LML")
            .pattern("QSQ")
            .define('I', Items.IRON_INGOT)
            .define('G', VoltcraftItems.CABLE_GOLD_BUS)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('Q', Items.QUARTZ)
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // Modular 18650 Battery Rack
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_RACK_MODULAR, 1)
            .pattern("IBI")
            .pattern("CTC")
            .pattern("IMI")
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('T', Items.CHEST)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // Portable power: cells on cloth with a small converter for USB; loose cells with a protection board
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftItems.CORD_SOLAR, 1)
            .pattern("YWY")
            .pattern(" W ")
            .pattern(" R ")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('W', VoltcraftItems.CABLE_COPPER_INSULATED)
            .define('Y', Items.YELLOW_DYE)
            .unlockedBy(getHasName(VoltcraftItems.CABLE_COPPER_INSULATED), has(VoltcraftItems.CABLE_COPPER_INSULATED))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_FOLDING_25, 2)
            .pattern("LPL")
            .pattern("WMW")
            .define('L', ItemTags.WOOL)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_FOLDING_50, 1)
            .pattern("LPL")
            .pattern("WMW")
            .pattern("L L")
            .define('L', ItemTags.WOOL)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_FOLDING_100, 1)
            .pattern("LPL")
            .pattern("WMW")
            .pattern("LPL")
            .define('L', ItemTags.WOOL)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.POWER_BANK_37, 1)
            .pattern("RCR")
            .pattern("CMC")
            .pattern("RCR")
            .define('C', VoltcraftItems.BATTERY_18650_LI_ION)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.POWER_BANK_74, 1)
            .pattern("CCC")
            .pattern("CMC")
            .pattern("CCC")
            .define('C', VoltcraftItems.BATTERY_18650_LI_ION)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // Power stations: battery, inverter and solar input in one case; dearer than the same battery on wires
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.POWER_STATION_256, 1)
            .pattern("AMA")
            .pattern("LBL")
            .pattern("RTR")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.POWER_STATION_1024, 1)
            .pattern("AIA")
            .pattern("LBL")
            .pattern("LXL")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('I', VoltcraftBlocks.INVERTER_PURE_SINE)
            .define('L', metal(VoltcraftItems.LITHIUM_INGOT))
            .define('X', VoltcraftBlocks.CHARGE_CONTROLLER_MPPT)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.POWER_STATION_3600, 1)
            .pattern("AIA")
            .pattern("XFX")
            .pattern("RNR")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('F', VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4)
            .define('I', VoltcraftBlocks.INVERTER_PURE_SINE)
            .define('N', Items.IRON_INGOT)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('X', VoltcraftBlocks.CHARGE_CONTROLLER_MPPT)
            .unlockedBy(getHasName(VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4), has(VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4))
            .save(output);

        // Charger for loose cells on USB: a small converter behind four spring-loaded bays
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_CHARGER, 1)
            .pattern("NNN")
            .pattern("MBW")
            .pattern("RIR")
            .define('N', Items.IRON_NUGGET)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // NiMH Battery Pack Block
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BLOCK_NIMH, 1)
            .pattern("IBI")
            .pattern("NMN")
            .pattern("ARA")
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .define('N', VoltcraftItems.BATTERY_CELL_NIMH)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.BATTERY_CELL_NIMH), has(VoltcraftItems.BATTERY_CELL_NIMH))
            .save(output);

        // NiCd Battery Pack Block
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.BATTERY_BLOCK_NICD, 1)
            .pattern("IBI")
            .pattern("DMD")
            .pattern("LRL")
            .define('I', Items.IRON_INGOT)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .define('D', VoltcraftItems.BATTERY_CELL_NICD)
            .define('M', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('L', metal(VoltcraftItems.LEAD_INGOT))
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.BATTERY_CELL_NICD), has(VoltcraftItems.BATTERY_CELL_NICD))
            .save(output);

        // ==================== 9. POWER CONVERSION & INVERSION ====================\
        // 1. Buck Step-Down Converter
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONVERTER_DC_BUCK, 1)
            .pattern("ADA")
            .pattern("MWE")
            .pattern("ICI")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // 2. Boost Step-Up Converter
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONVERTER_DC_BOOST, 1)
            .pattern("AWA")
            .pattern("MDE")
            .pattern("ICI")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // 3. Buck-Boost SEPIC Converter
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONVERTER_DC_BUCK_BOOST, 1)
            .pattern("AWE")
            .pattern("MBD")
            .pattern("IWI")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('I', Items.IRON_INGOT)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // 4. Linear LDO Voltage Regulator
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.REGULATOR_LINEAR_LDO, 1)
            .pattern("AAA")
            .pattern("RMR")
            .pattern("CEC")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // 5. AC Step-Down Transformer
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.TRANSFORMER_AC_STEP_DOWN, 1)
            .pattern("ILI")
            .pattern("WLC")
            .pattern("TCT")
            .define('I', Items.IRON_INGOT)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        // 6. AC Step-Up Transformer
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.TRANSFORMER_AC_STEP_UP, 1)
            .pattern("ILI")
            .pattern("CLW")
            .pattern("TCT")
            .define('I', Items.IRON_INGOT)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('T', Items.TERRACOTTA)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        // 7. Full-Wave Bridge Rectifier
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.RECTIFIER_BRIDGE, 1)
            .pattern("RDR")
            .pattern("DED")
            .pattern("CDC")
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.SCHOTTKY_DIODE), has(VoltcraftItems.SCHOTTKY_DIODE))
            .save(output);

        // Three-Phase Bridge Rectifier: six diodes, no bulk capacitor
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.RECTIFIER_THREE_PHASE, 1)
            .pattern("DDD")
            .pattern("RBR")
            .pattern("DDD")
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .unlockedBy(getHasName(VoltcraftItems.SCHOTTKY_DIODE), has(VoltcraftItems.SCHOTTKY_DIODE))
            .save(output);

        // Capacitor Bank
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CAPACITOR_BANK, 1)
            .pattern("EEE")
            .pattern("BRB")
            .pattern("EEE")
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('B', VoltcraftBlocks.COPPER_BUSBAR)
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .unlockedBy(getHasName(VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC), has(VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC))
            .save(output);

        // 8. Active Synchronous Rectifier
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.RECTIFIER_ACTIVE_SYNCHRONOUS, 1)
            .pattern("AMA")
            .pattern("MBM")
            .pattern("CEC")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // 9. Square Wave Inverter (1500W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.INVERTER_SQUARE_WAVE, 1)
            .pattern("IMI")
            .pattern("LWE")
            .pattern("CRN")
            .define('I', Items.IRON_INGOT)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('R', Items.REPEATER)
            .define('N', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftItems.MOSFET_POWER_TRANSISTOR), has(VoltcraftItems.MOSFET_POWER_TRANSISTOR))
            .save(output);

        // 10. Modified Sine Wave Inverter (3000W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.INVERTER_MODIFIED_SINE, 1)
            .pattern("AMA")
            .pattern("MLE")
            .pattern("CBN")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('N', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // 11. Pure Sine Wave SPWM Inverter (5000W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.INVERTER_PURE_SINE, 1)
            .pattern("AMA")
            .pattern("BLW")
            .pattern("HEN")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('H', VoltcraftItems.CABLE_COPPER_HEAVY)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('N', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // 12. Synchronous Grid-Tie Inverter (6000W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.INVERTER_GRID_TIE, 1)
            .pattern("SMS")
            .pattern("BLR")
            .pattern("HEN")
            .define('S', metal(VoltcraftItems.SILVER_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('R', VoltcraftBlocks.CONTACTOR_RELAY)
            .define('H', VoltcraftItems.CABLE_COPPER_HEAVY)
            .define('E', VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC)
            .define('N', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftBlocks.CONTACTOR_RELAY), has(VoltcraftBlocks.CONTACTOR_RELAY))
            .save(output);

        // 13. Hybrid Multi-Mode Inverter ESS (8000W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.INVERTER_HYBRID_ESS, 1)
            .pattern("GMG")
            .pattern("BRB")
            .pattern("HLN")
            .define('G', Items.GOLD_INGOT)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('R', VoltcraftBlocks.CONTACTOR_RELAY)
            .define('H', VoltcraftItems.CABLE_COPPER_HEAVY)
            .define('L', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('N', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftBlocks.CONTACTOR_RELAY), has(VoltcraftBlocks.CONTACTOR_RELAY))
            .save(output);

        // 14. Rotary Energy Bridge (230V AC to E)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONVERTER_EU, 1)
            .pattern("GMG")
            .pattern("TLT")
            .pattern("IRI")
            .define('G', VoltcraftItems.CABLE_GOLD_BUS)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('L', VoltcraftItems.CABLE_COPPER_HEAVY)
            .define('I', Items.IRON_INGOT)
            .define('R', Items.REDSTONE)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        // 15. Energy Bridge (FE to 230V AC)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CONVERTER_FE, 1)
            .pattern("IRI")
            .pattern("MTM")
            .pattern("GSG")
            .define('I', Items.IRON_INGOT)
            .define('R', Items.REDSTONE)
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .define('G', VoltcraftItems.CABLE_GOLD_BUS)
            .define('S', VoltcraftBlocks.SOCKET_DOUBLE)
            .unlockedBy(getHasName(VoltcraftItems.TRANSFORMER_CORE_LAMINATED), has(VoltcraftItems.TRANSFORMER_CORE_LAMINATED))
            .save(output);

        // ==================== 10. POWER GENERATION & RENEWABLES ====================\
        // 1. Monocrystalline PERC Solar Panel (215W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE, 1)
            .pattern("GGG")
            .pattern("PPP")
            .pattern("ACA")
            .define('G', Items.GLASS_PANE)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        // 2. Polycrystalline Solar Panel (170W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_POLYCRYSTALLINE, 1)
            .pattern("GGG")
            .pattern("PPP")
            .pattern("ICI")
            .define('G', Items.GLASS_PANE)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        // 3. Thin-Film CdTe Solar Panel (150W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_THIN_FILM, 1)
            .pattern("GGG")
            .pattern("SLS")
            .pattern("RCR")
            .define('G', Items.GLASS_PANE)
            .define('S', VoltcraftItems.PURE_SILICA_DUST)
            .define('L', metal(VoltcraftItems.LEAD_INGOT))
            .define('R', VoltcraftItems.RUBBER_SHEET)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.PURE_SILICA_DUST), has(VoltcraftItems.PURE_SILICA_DUST))
            .save(output);

        // 4. Concentrated Photovoltaic Panel (320W CPV)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR, 1)
            .pattern("QGQ")
            .pattern("PPP")
            .pattern("ACA")
            .define('Q', Items.QUARTZ)
            .define('G', Items.GLOWSTONE_DUST)
            .define('P', VoltcraftItems.PHOTOVOLTAIC_CELL)
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('C', VoltcraftItems.CABLE_COPPER_HEAVY)
            .unlockedBy(getHasName(VoltcraftItems.PHOTOVOLTAIC_CELL), has(VoltcraftItems.PHOTOVOLTAIC_CELL))
            .save(output);

        // 5. MPPT Solar Charge Controller (60A)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT, 1)
            .pattern("AMA")
            .pattern("WBD")
            .pattern("ICI")
            .define('A', metal(VoltcraftItems.ALUMINUM_INGOT))
            .define('M', VoltcraftItems.MOSFET_POWER_TRANSISTOR)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('B', VoltcraftItems.BMS_LOGIC_BOARD)
            .define('D', VoltcraftItems.SCHOTTKY_DIODE)
            .define('I', Items.IRON_INGOT)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.BMS_LOGIC_BOARD), has(VoltcraftItems.BMS_LOGIC_BOARD))
            .save(output);

        // 6. Hand-Crank DC Dynamo (100W)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.GENERATOR_HAND_CRANK, 1)
            .pattern(" L ")
            .pattern("IWI")
            .pattern("ICI")
            .define('L', Items.LEVER)
            .define('I', Items.IRON_INGOT)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('C', VoltcraftBlocks.CABLE_COPPER_BARE)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        // Three-Phase Generator (6kW 400V AC): one winding per line around a laminated core
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.GENERATOR_THREE_PHASE, 1)
            .pattern("IFI")
            .pattern("WWW")
            .pattern("ITI")
            .define('I', Items.IRON_BLOCK)
            .define('F', Items.BLAST_FURNACE)
            .define('W', VoltcraftItems.COPPER_MAGNET_WIRE)
            .define('T', VoltcraftItems.TRANSFORMER_CORE_LAMINATED)
            .unlockedBy(getHasName(VoltcraftItems.COPPER_MAGNET_WIRE), has(VoltcraftItems.COPPER_MAGNET_WIRE))
            .save(output);

        // 7. Portable Inverter Generator (1.8kW 230V AC)
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, 1)
            .pattern("IFI")
            .pattern("IMI")
            .pattern("ICI")
            .define('I', Items.IRON_INGOT)
            .define('F', Items.FURNACE)
            .define('M', VoltcraftBlocks.INVERTER_PURE_SINE)
            .define('C', VoltcraftItems.CABLE_COPPER_INSULATED)
            .unlockedBy(getHasName(VoltcraftBlocks.INVERTER_PURE_SINE), has(VoltcraftBlocks.INVERTER_PURE_SINE))
            .save(output);
    }

    private static void smelting(RecipeOutput output, List<ItemLike> inputs, RecipeCategory category,
                                 ItemLike result, float experience, int ticks, String group) {
        for (ItemLike input : inputs) {
            SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), category, result, experience, ticks)
                .group(group).unlockedBy(getHasName(input), has(input))
                .save(output, cookingId(result, "smelting", input));
        }
    }

    private static void blasting(RecipeOutput output, List<ItemLike> inputs, RecipeCategory category,
                                 ItemLike result, float experience, int ticks, String group) {
        for (ItemLike input : inputs) {
            SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), category, result, experience, ticks)
                .group(group).unlockedBy(getHasName(input), has(input))
                .save(output, cookingId(result, "blasting", input));
        }
    }

    /** The vanilla ore helpers save under the minecraft namespace, so ids are built here. */
    private static ResourceLocation cookingId(ItemLike result, String method, ItemLike input) {
        return ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID,
            getItemName(result) + "_from_" + method + "_" + getItemName(input));
    }

    /** The common tag of a metal, so that the ingots of other mods serve too. */
    private static TagKey<Item> metal(Item ingot) {
        return VoltcraftItemTagGenerator.INGOTS.get(ingot);
    }
}
