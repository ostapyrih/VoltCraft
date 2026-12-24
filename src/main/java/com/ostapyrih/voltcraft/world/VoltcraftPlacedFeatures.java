package com.ostapyrih.voltcraft.world;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import java.util.List;

/**
 * Registry keys and bootstrap placement modifiers for VoltCraft ore veins.
 */
public class VoltcraftPlacedFeatures {

    public static final ResourceKey<PlacedFeature> ORE_BAUXITE_PLACED = registerKey("ore_bauxite_placed");
    public static final ResourceKey<PlacedFeature> ORE_GALENA_PLACED = registerKey("ore_galena_placed");
    public static final ResourceKey<PlacedFeature> ORE_SPHALERITE_PLACED = registerKey("ore_sphalerite_placed");
    public static final ResourceKey<PlacedFeature> ORE_SPODUMENE_PLACED = registerKey("ore_spodumene_placed");
    public static final ResourceKey<PlacedFeature> ORE_PENTLANDITE_PLACED = registerKey("ore_pentlandite_placed");
    public static final ResourceKey<PlacedFeature> ORE_HIGH_PURITY_QUARTZ_PLACED = registerKey("ore_high_purity_quartz_placed");

    private static ResourceKey<PlacedFeature> registerKey(String name) {
        return ResourceKey.create(Registries.PLACED_FEATURE, ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name));
    }

    public static void bootstrap(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> lookup = context.lookup(Registries.CONFIGURED_FEATURE);

        // Bauxite: High overworld Y=32..128 (Trapezoid peak)
        register(context, ORE_BAUXITE_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_BAUXITE),
            modifiersWithCount(6, HeightRangePlacement.triangle(VerticalAnchor.absolute(32), VerticalAnchor.absolute(128))));

        // Galena: Deep crust to shallow Y=-64..16
        register(context, ORE_GALENA_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_GALENA),
            modifiersWithCount(5, HeightRangePlacement.uniform(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(16))));

        // Sphalerite: River/plains Y=-16..48
        register(context, ORE_SPHALERITE_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_SPHALERITE),
            modifiersWithCount(5, HeightRangePlacement.uniform(VerticalAnchor.absolute(-16), VerticalAnchor.absolute(48))));

        // Spodumene (Lithium): Deep crust pegmatites Y=-64..8
        register(context, ORE_SPODUMENE_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_SPODUMENE),
            modifiersWithCount(4, HeightRangePlacement.uniform(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(8))));

        // Pentlandite (Nickel): Deep crust Y=-56..0
        register(context, ORE_PENTLANDITE_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_PENTLANDITE),
            modifiersWithCount(4, HeightRangePlacement.uniform(VerticalAnchor.absolute(-56), VerticalAnchor.absolute(0))));

        // High-Purity Quartz: Y=-32..64
        register(context, ORE_HIGH_PURITY_QUARTZ_PLACED, lookup.getOrThrow(VoltcraftConfiguredFeatures.ORE_HIGH_PURITY_QUARTZ),
            modifiersWithCount(5, HeightRangePlacement.uniform(VerticalAnchor.absolute(-32), VerticalAnchor.absolute(64))));
    }

    private static List<PlacementModifier> modifiersWithCount(int count, PlacementModifier heightModifier) {
        return List.of(
            CountPlacement.of(count),
            InSquarePlacement.spread(),
            heightModifier,
            BiomeFilter.biome()
        );
    }

    private static void register(BootstrapContext<PlacedFeature> context, ResourceKey<PlacedFeature> key,
                                 Holder<ConfiguredFeature<?, ?>> configuration, List<PlacementModifier> modifiers) {
        context.register(key, new PlacedFeature(configuration, modifiers));
    }
}
