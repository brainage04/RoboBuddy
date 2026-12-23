package io.github.brainage04.robobuddy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.brainage04.robobuddy.robot.EnumRobotMilestone;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Datapack and resource-pack JSON must say what the code and the other files expect. */
class RobotDataTest {
    private static final String RECIPE_ADVANCEMENT = "recipes/robot_core";
    private static final String HAS_THE_RECIPE = "has_the_recipe";
    private static final List<String> TREE =
            List.of("root", "robot_core", "assemble", "feed", "defend", "fetch", "dye");

    private static JsonObject load(final String path) throws IOException {
        try (InputStream in = RobotDataTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " must be packaged");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    private static JsonObject advancement(final String name) throws IOException {
        return load("/data/robobuddy/advancement/" + name + ".json");
    }

    private static JsonObject lang() throws IOException {
        return load("/assets/robobuddy/lang/en_us.json");
    }

    /** The criterion names a requirements array mentions. */
    private static Set<String> mentioned(final JsonArray requirements) {
        final Set<String> names = new HashSet<>();
        for (final JsonElement row : requirements) {
            row.getAsJsonArray().forEach(name -> names.add(name.getAsString()));
        }
        return names;
    }

    private static String itemOf(final JsonObject criterion) {
        assertEquals("minecraft:inventory_changed", criterion.get("trigger").getAsString());
        return criterion
                .getAsJsonObject("conditions")
                .getAsJsonArray("items")
                .get(0)
                .getAsJsonObject()
                .get("items")
                .getAsString();
    }

    @Test
    void recipeUnlocksOnlyOnceEveryDistinctIngredientWasPickedUp() throws IOException {
        final JsonObject recipe = load("/data/robobuddy/recipe/robot_core.json");
        final Set<String> ingredients = new HashSet<>();
        recipe.getAsJsonObject("key")
                .asMap()
                .values()
                .forEach(v -> ingredients.add(v.getAsString()));
        assertEquals(6, ingredients.size(), "the Robot Core takes six distinct ingredients");

        final JsonObject unlock = advancement(RECIPE_ADVANCEMENT);
        final JsonObject criteria = unlock.getAsJsonObject("criteria");
        final Set<String> pickedUp = new HashSet<>();
        for (final Map.Entry<String, JsonElement> criterion : criteria.entrySet()) {
            if (!criterion.getKey().equals(HAS_THE_RECIPE)) {
                pickedUp.add(itemOf(criterion.getValue().getAsJsonObject()));
            }
        }
        assertEquals(ingredients, pickedUp, "one inventory criterion per ingredient");

        final JsonArray requirements = unlock.getAsJsonArray("requirements");
        assertEquals(
                ingredients.size(),
                requirements.size(),
                "AND of one row per ingredient, so none can be skipped");
        for (final JsonElement row : requirements) {
            final Set<String> names = new HashSet<>();
            row.getAsJsonArray().forEach(name -> names.add(name.getAsString()));
            assertEquals(2, names.size(), "a row is the ingredient or the recipe already known");
            assertTrue(names.contains(HAS_THE_RECIPE), row.toString());
        }
        assertEquals(criteria.keySet(), mentioned(requirements));
        assertEquals(
                "robobuddy:robot_core",
                unlock.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString());
        assertEquals(
                "robobuddy:robot_core",
                criteria.getAsJsonObject(HAS_THE_RECIPE)
                        .getAsJsonObject("conditions")
                        .get("recipes")
                        .getAsString());
    }

    @Test
    void repairRecipeUnlocksOnTheCoreAndTheMaterial() throws IOException {
        final JsonObject recipe = load("/data/robobuddy/recipe/repair_robot_core.json");
        final JsonObject unlock = advancement("recipes/repair_robot_core");
        final JsonObject criteria = unlock.getAsJsonObject("criteria");
        assertEquals(
                recipe.get("input").getAsString(),
                itemOf(criteria.getAsJsonObject("got_damaged_robot_core")));
        assertEquals(
                recipe.get("material").getAsString(),
                itemOf(criteria.getAsJsonObject("got_repair_material")));
        assertEquals(2, unlock.getAsJsonArray("requirements").size());
        assertEquals(criteria.keySet(), mentioned(unlock.getAsJsonArray("requirements")));
    }

    @Test
    void progressionTreeIsConnectedAndEveryCriterionIsRequired() throws IOException {
        final Set<String> known = new HashSet<>();
        for (final String name : TREE) {
            final JsonObject advancement = advancement(name);
            if (name.equals("root")) {
                assertFalse(advancement.has("parent"), "the tab root has no parent");
                assertTrue(advancement.getAsJsonObject("display").has("background"));
            } else {
                final String parent = advancement.get("parent").getAsString();
                assertTrue(parent.startsWith("robobuddy:"), name + " hangs off the mod tree");
                assertTrue(known.contains(parent.substring("robobuddy:".length())), name);
            }
            assertEquals(
                    advancement.getAsJsonObject("criteria").keySet(),
                    mentioned(advancement.getAsJsonArray("requirements")),
                    name + " lists every criterion in its requirements");
            known.add(name);
        }
    }

    @Test
    void milestoneCriteriaNameRealMilestones() throws IOException {
        final Set<String> names = new HashSet<>();
        for (final EnumRobotMilestone milestone : EnumRobotMilestone.values()) {
            names.add(milestone.getSerializedName());
        }
        final Set<String> used = new HashSet<>();
        for (final String name : TREE) {
            for (final Map.Entry<String, JsonElement> criterion :
                    advancement(name).getAsJsonObject("criteria").entrySet()) {
                final JsonObject body = criterion.getValue().getAsJsonObject();
                if (body.get("trigger").getAsString().equals("robobuddy:milestone")) {
                    used.add(body.getAsJsonObject("conditions").get("milestone").getAsString());
                }
            }
        }
        assertEquals(names, used, "every milestone has an advancement and none is misspelt");
    }

    @Test
    void everyAdvancementTextHasALangEntry() throws IOException {
        final JsonObject lang = lang();
        for (final String name : TREE) {
            final JsonObject display = advancement(name).getAsJsonObject("display");
            for (final String field : new String[] {"title", "description"}) {
                final String key = display.getAsJsonObject(field).get("translate").getAsString();
                assertTrue(lang.has(key), name + " " + field + " needs " + key);
            }
        }
    }

    @Test
    void everySoundEventHasASubtitleWithALangEntry() throws IOException {
        final JsonObject lang = lang();
        final JsonObject sounds = load("/assets/robobuddy/sounds.json");
        assertFalse(sounds.keySet().isEmpty());
        for (final Map.Entry<String, JsonElement> event : sounds.entrySet()) {
            final JsonObject body = event.getValue().getAsJsonObject();
            assertTrue(body.has("subtitle"), event.getKey() + " needs a subtitle");
            final String key = body.get("subtitle").getAsString();
            assertTrue(lang.has(key), event.getKey() + " subtitle " + key + " has no text");
            assertTrue(lang.get(key).getAsString().startsWith("RoboBuddy"), key);
            assertFalse(body.getAsJsonArray("sounds").isEmpty(), event.getKey());
            for (final JsonElement sound : body.getAsJsonArray("sounds")) {
                assertTrue(sound.getAsJsonObject().get("name").getAsString().contains(":"));
            }
        }
    }
}
