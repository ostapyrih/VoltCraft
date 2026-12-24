package com.ostapyrih.voltcraft.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every VoltCraft item must be reachable from ore drops and vanilla items through recipes. */
class SurvivalObtainabilityTest {
    private static final Path ROOT = Path.of(System.getProperty("voltcraft.projectDir", "."));
    private static final Path DATA = ROOT.resolve("src/main/generated/data/voltcraft");
    private static final Path LANG = ROOT.resolve("src/main/generated/assets/voltcraft/lang/en_us.json");
    private static final Set<String> CREATIVE_ONLY =
        Set.of("voltcraft:creative_generator", "voltcraft:creative_load");

    private record Recipe(String result, List<List<String>> ingredients) {
    }

    @Test
    void everyItemCanBeObtainedInSurvival() throws IOException {
        Set<String> have = oreDrops();
        List<Recipe> recipes = recipes();
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Recipe recipe : recipes) {
                boolean craftable = recipe.ingredients().stream().allMatch(options -> options.stream()
                    .anyMatch(item -> !item.startsWith("voltcraft:") || have.contains(item)));
                if (craftable && have.add(recipe.result())) {
                    grew = true;
                }
            }
        }
        Set<String> missing = new TreeSet<>();
        for (String key : JsonParser.parseString(Files.readString(LANG)).getAsJsonObject().keySet()) {
            Matcher m = Pattern.compile("(?:block|item)\\.voltcraft\\.([a-z0-9_]+)").matcher(key);
            if (m.matches()) {
                missing.add("voltcraft:" + m.group(1));
            }
        }
        missing.removeAll(have);
        missing.removeAll(CREATIVE_ONLY);
        missing.remove("voltcraft:wiring"); // Laid wires; the wires themselves are items.
        assertEquals(Set.of(), missing);
    }

    private static Set<String> oreDrops() throws IOException {
        Set<String> drops = new HashSet<>();
        for (Path file : jsonFiles(DATA.resolve("loot_table/blocks"))) {
            if (!file.getFileName().toString().contains("ore_")) {
                continue;
            }
            Matcher m = Pattern.compile("\"name\": \"(voltcraft:[a-z0-9_]+)\"").matcher(Files.readString(file));
            while (m.find()) {
                drops.add(m.group(1));
            }
        }
        return drops;
    }

    private static List<Recipe> recipes() throws IOException {
        List<Recipe> recipes = new ArrayList<>();
        for (Path file : jsonFiles(DATA.resolve("recipe"))) {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            List<List<String>> ingredients = new ArrayList<>();
            if (json.has("key")) {
                json.getAsJsonObject("key").entrySet().forEach(e -> ingredients.add(options(e.getValue())));
            } else if (json.has("ingredients")) {
                json.getAsJsonArray("ingredients").forEach(e -> ingredients.add(options(e)));
            } else {
                ingredients.add(options(json.get("ingredient")));
            }
            recipes.add(new Recipe(json.getAsJsonObject("result").get("id").getAsString(), ingredients));
        }
        return recipes;
    }

    private static List<String> options(JsonElement ingredient) {
        List<String> out = new ArrayList<>();
        JsonArray all = new JsonArray();
        if (ingredient.isJsonArray()) {
            all = ingredient.getAsJsonArray();
        } else {
            all.add(ingredient);
        }
        for (JsonElement option : all) {
            JsonObject o = option.getAsJsonObject();
            out.add(o.has("item") ? o.get("item").getAsString() : "#" + o.get("tag").getAsString());
        }
        return out;
    }

    private static List<Path> jsonFiles(Path dir) throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            return files.filter(p -> p.toString().endsWith(".json")).toList();
        }
    }
}
