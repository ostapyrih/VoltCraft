package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The game must accept the generated data: a file in the wrong format is skipped with only a log line. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ContentGameTests {
    @GameTest(template = "empty")
    public void testEveryRecipeFileLoads(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        Set<String> files = level.getServer().getResourceManager()
            .listResources("recipe", id -> id.getPath().endsWith(".json")).keySet().stream()
            .filter(id -> id.getNamespace().equals(Voltcraft.MOD_ID))
            .map(id -> id.getPath().substring("recipe/".length(), id.getPath().length() - ".json".length()))
            .collect(Collectors.toCollection(TreeSet::new));
        context.assertTrue(files.size() > 80, "Only " + files.size() + " recipe files");
        level.getRecipeManager().getRecipeIds().filter(id -> id.getNamespace().equals(Voltcraft.MOD_ID))
            .map(ResourceLocation::getPath).toList().forEach(files::remove);
        context.assertTrue(files.isEmpty(), "Recipes the game rejected: " + files);
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testEveryBlockDropsSomething(GameTestHelper context) {
        Set<String> silent = new TreeSet<>();
        for (Map.Entry<ResourceLocation, Block> entry : VoltcraftBlocks.ALL_BLOCKS.entrySet()) {
            // Wiring gives back the wires it holds; see WiringGameTests.
            if (entry.getValue() != VoltcraftBlocks.WIRING && Block.getDrops(entry.getValue().defaultBlockState(), context.getLevel(),
                context.absolutePos(BlockPos.ZERO), null, null, new ItemStack(Items.NETHERITE_PICKAXE)).isEmpty()) {
                silent.add(entry.getKey().getPath());
            }
        }
        context.assertTrue(silent.isEmpty(), "Blocks without drops: " + silent);
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testOresGenerateInTheOverworld(GameTestHelper context) {
        long ores = context.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS)
            .getGenerationSettings().features().stream().flatMap(step -> step.stream())
            .filter(feature -> feature.unwrapKey()
                .map(key -> key.location().getNamespace().equals(Voltcraft.MOD_ID)).orElse(false))
            .count();
        context.assertTrue(ores == 6, "Plains must hold 6 VoltCraft ores, got " + ores);
        context.succeed();
    }
}
