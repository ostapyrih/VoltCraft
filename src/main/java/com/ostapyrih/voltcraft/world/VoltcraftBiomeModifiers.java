package com.ostapyrih.voltcraft.world;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Adds every VoltCraft ore vein to all Overworld biomes. */
public class VoltcraftBiomeModifiers {

    public static final ResourceKey<BiomeModifier> OVERWORLD_ORES = ResourceKey.create(
        NeoForgeRegistries.Keys.BIOME_MODIFIERS,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "overworld_ores"));

    public static void bootstrap(BootstrapContext<BiomeModifier> context) {
        var features = context.lookup(Registries.PLACED_FEATURE);
        context.register(OVERWORLD_ORES, new BiomeModifiers.AddFeaturesBiomeModifier(
            context.lookup(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD),
            HolderSet.direct(
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_BAUXITE_PLACED),
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_GALENA_PLACED),
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_SPHALERITE_PLACED),
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_SPODUMENE_PLACED),
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_PENTLANDITE_PLACED),
                features.getOrThrow(VoltcraftPlacedFeatures.ORE_HIGH_PURITY_QUARTZ_PLACED)),
            GenerationStep.Decoration.UNDERGROUND_ORES));
    }
}
