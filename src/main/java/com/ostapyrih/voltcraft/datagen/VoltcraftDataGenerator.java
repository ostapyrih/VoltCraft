package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.world.VoltcraftBiomeModifiers;
import com.ostapyrih.voltcraft.world.VoltcraftConfiguredFeatures;
import com.ostapyrih.voltcraft.world.VoltcraftPlacedFeatures;
import java.util.List;
import java.util.Set;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Wires every generator into {@code ./gradlew runData}. */
@EventBusSubscriber(modid = Voltcraft.MOD_ID)
public final class VoltcraftDataGenerator {

    private static final RegistrySetBuilder WORLDGEN = new RegistrySetBuilder()
        .add(Registries.CONFIGURED_FEATURE, VoltcraftConfiguredFeatures::bootstrap)
        .add(Registries.PLACED_FEATURE, VoltcraftPlacedFeatures::bootstrap)
        .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, VoltcraftBiomeModifiers::bootstrap);

    private VoltcraftDataGenerator() {
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper existingFiles = event.getExistingFileHelper();
        var registries = event.getLookupProvider();

        generator.addProvider(event.includeClient(), new VoltcraftModelGenerator(output, existingFiles));
        generator.addProvider(event.includeClient(), new VoltcraftSoundProvider(output, existingFiles));
        generator.addProvider(event.includeClient(), new VoltcraftEnglishLanguageProvider(output));
        generator.addProvider(event.includeServer(), new DatapackBuiltinEntriesProvider(
            output, registries, WORLDGEN, Set.of(Voltcraft.MOD_ID)));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
            List.of(new LootTableProvider.SubProviderEntry(
                VoltcraftBlockLootTableGenerator::new, LootContextParamSets.BLOCK)), registries));
        VoltcraftBlockTagGenerator blockTags = generator.addProvider(event.includeServer(),
            new VoltcraftBlockTagGenerator(output, registries, existingFiles));
        generator.addProvider(event.includeServer(), new VoltcraftItemTagGenerator(output, registries, blockTags.contentsGetter(), existingFiles));
        generator.addProvider(event.includeServer(), new VoltcraftRecipeGenerator(output, registries));
    }
}
