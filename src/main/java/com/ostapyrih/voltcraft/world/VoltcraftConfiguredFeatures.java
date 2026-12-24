package com.ostapyrih.voltcraft.world;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.features.FeatureUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;

/**
 * Registry keys and bootstrap configuration for VoltCraft configured ore vein features.
 */
public class VoltcraftConfiguredFeatures {

    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_BAUXITE = registerKey("ore_bauxite");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_GALENA = registerKey("ore_galena");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_SPHALERITE = registerKey("ore_sphalerite");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_SPODUMENE = registerKey("ore_spodumene");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_PENTLANDITE = registerKey("ore_pentlandite");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_HIGH_PURITY_QUARTZ = registerKey("ore_high_purity_quartz");

    private static ResourceKey<ConfiguredFeature<?, ?>> registerKey(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name));
    }

    public static void bootstrap(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        RuleTest stoneReplaceables = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
        RuleTest deepslateReplaceables = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);

        // 1. Bauxite (Aluminum) - Vein size 8
        List<OreConfiguration.TargetBlockState> bauxiteTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_BAUXITE.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_BAUXITE.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_BAUXITE, Feature.ORE, new OreConfiguration(bauxiteTargets, 8));

        // 2. Galena (Lead/Silver) - Vein size 7
        List<OreConfiguration.TargetBlockState> galenaTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_GALENA.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_GALENA.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_GALENA, Feature.ORE, new OreConfiguration(galenaTargets, 7));

        // 3. Sphalerite (Zinc) - Vein size 6
        List<OreConfiguration.TargetBlockState> sphaleriteTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_SPHALERITE.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_SPHALERITE.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_SPHALERITE, Feature.ORE, new OreConfiguration(sphaleriteTargets, 6));

        // 4. Spodumene (Lithium) - Vein size 5
        List<OreConfiguration.TargetBlockState> spodumeneTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_SPODUMENE.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_SPODUMENE.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_SPODUMENE, Feature.ORE, new OreConfiguration(spodumeneTargets, 5));

        // 5. Pentlandite (Nickel) - Vein size 6
        List<OreConfiguration.TargetBlockState> pentlanditeTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_PENTLANDITE.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_PENTLANDITE.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_PENTLANDITE, Feature.ORE, new OreConfiguration(pentlanditeTargets, 6));

        // 6. High-Purity Quartz (Silica) - Vein size 6
        List<OreConfiguration.TargetBlockState> quartzTargets = List.of(
            OreConfiguration.target(stoneReplaceables, VoltcraftBlocks.ORE_HIGH_PURITY_QUARTZ.defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, VoltcraftBlocks.DEEPSLATE_ORE_QUARTZ.defaultBlockState())
        );
        FeatureUtils.register(context, ORE_HIGH_PURITY_QUARTZ, Feature.ORE, new OreConfiguration(quartzTargets, 6));
    }
}
