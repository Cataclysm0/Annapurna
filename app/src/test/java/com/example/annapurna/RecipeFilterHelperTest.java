// SPDX-License-Identifier: MIT
package com.example.annapurna;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class RecipeFilterHelperTest {

    private static RecipeEntity recipe(int id, String name, String category) {
        RecipeEntity recipe = new RecipeEntity(name, "Mom", category, "");
        recipe.setId(id);
        return recipe;
    }

    private static List<String> names(List<RecipeEntity> recipes) {
        List<String> names = new ArrayList<>();
        for (RecipeEntity recipe : recipes) {
            names.add(recipe.getName());
        }
        return names;
    }

    @Test
    public void matchesCategory_handlesSpecialAndLegacyCategories() {
        RecipeEntity cake = recipe(1, "Cake", "Dessert");
        RecipeEntity chai = recipe(2, "Chai", "Beverage");
        RecipeEntity poha = recipe(3, "Poha", "breakfast");
        poha.setFavorite(true);
        poha.setPrepTimeMinutes(5);
        poha.setCookTimeMinutes(10);

        assertTrue(RecipeFilterHelper.matchesCategory(cake, RecipeFilterHelper.CATEGORY_ALL));
        assertTrue(RecipeFilterHelper.matchesCategory(cake, RecipeFilterHelper.CATEGORY_SWEETS));
        assertTrue(RecipeFilterHelper.matchesCategory(chai, RecipeFilterHelper.CATEGORY_BEVERAGES));
        assertTrue(RecipeFilterHelper.matchesCategory(poha, RecipeFilterHelper.CATEGORY_BREAKFAST));
        assertTrue(RecipeFilterHelper.matchesCategory(poha, RecipeFilterHelper.CATEGORY_FAVORITES));
        assertTrue(RecipeFilterHelper.matchesCategory(poha, RecipeFilterHelper.CATEGORY_QUICK));
        assertFalse(RecipeFilterHelper.matchesCategory(cake, RecipeFilterHelper.CATEGORY_FAVORITES));
        // No stored time never counts as quick, and nulls never match.
        assertFalse(RecipeFilterHelper.matchesCategory(cake, RecipeFilterHelper.CATEGORY_QUICK));
        assertFalse(RecipeFilterHelper.matchesCategory(null, RecipeFilterHelper.CATEGORY_ALL));
        assertFalse(RecipeFilterHelper.matchesCategory(cake, null));
        assertFalse(RecipeFilterHelper.matchesCategory(
                recipe(4, "Mystery", null), RecipeFilterHelper.CATEGORY_SNACKS));
    }

    @Test
    public void filterRecipes_searchesFieldsAndLabelNames() {
        RecipeEntity dal = recipe(1, "Dal Tadka", "Main Course");
        dal.setIngredients("lentils, ghee");
        RecipeEntity poha = recipe(2, "Poha", "Breakfast");
        poha.setOccasion("Diwali");
        RecipeEntity chai = recipe(3, "Masala Chai", "Beverages");
        List<RecipeEntity> all = Arrays.asList(dal, poha, chai);

        RecipeLabelEntity festive = new RecipeLabelEntity("Festive");
        festive.setId(7);
        List<RecipeLabelCrossRef> refs = Collections.singletonList(new RecipeLabelCrossRef(2, 7));
        List<RecipeLabelEntity> labels = Collections.singletonList(festive);

        assertEquals(Collections.singletonList("Dal Tadka"), names(RecipeFilterHelper.filterRecipes(
                all, "GHEE", RecipeFilterHelper.CATEGORY_ALL, 0, refs, labels,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
        assertEquals(Collections.singletonList("Poha"), names(RecipeFilterHelper.filterRecipes(
                all, "festive", RecipeFilterHelper.CATEGORY_ALL, 0, refs, labels,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
        // Category chip and label chip narrow together.
        assertEquals(Collections.singletonList("Poha"), names(RecipeFilterHelper.filterRecipes(
                all, "", RecipeFilterHelper.CATEGORY_BREAKFAST, 7, refs, labels,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
        assertTrue(RecipeFilterHelper.filterRecipes(
                all, "", RecipeFilterHelper.CATEGORY_BREAKFAST, 9, refs, labels,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT).isEmpty());
        // Null query/list behave like an empty search over no recipes.
        assertEquals(3, RecipeFilterHelper.filterRecipes(
                all, null, RecipeFilterHelper.CATEGORY_ALL, 0, null, null,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT).size());
        assertTrue(RecipeFilterHelper.filterRecipes(
                null, "dal", RecipeFilterHelper.CATEGORY_ALL, 0, null, null,
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT).isEmpty());
    }

    @Test
    public void sortRecipes_ordersEachMode() {
        RecipeEntity banana = recipe(1, "Banana Bread", "Sweets");
        banana.setPrepTimeMinutes(10);
        banana.setCookTimeMinutes(50);
        RecipeEntity apple = recipe(2, "apple pie", "Sweets");
        apple.setFavorite(true);
        RecipeEntity cherry = recipe(3, "Cherry Jam", "Sweets");
        cherry.setPrepTimeMinutes(5);
        cherry.setCookTimeMinutes(5);
        List<RecipeEntity> recipes = Arrays.asList(banana, apple, cherry);

        List<RecipeEntity> byName = new ArrayList<>(recipes);
        RecipeFilterHelper.sortRecipes(byName, RecipeFilterHelper.SORT_AZ);
        assertEquals(Arrays.asList("apple pie", "Banana Bread", "Cherry Jam"), names(byName));

        // Unknown total time sorts last in quickest mode.
        List<RecipeEntity> byTime = new ArrayList<>(recipes);
        RecipeFilterHelper.sortRecipes(byTime, RecipeFilterHelper.SORT_QUICKEST);
        assertEquals(Arrays.asList("Cherry Jam", "Banana Bread", "apple pie"), names(byTime));

        List<RecipeEntity> byFavorite = new ArrayList<>(recipes);
        RecipeFilterHelper.sortRecipes(byFavorite, RecipeFilterHelper.SORT_FAVORITES);
        assertEquals(Arrays.asList("apple pie", "Cherry Jam", "Banana Bread"), names(byFavorite));

        List<RecipeEntity> newest = new ArrayList<>(recipes);
        RecipeFilterHelper.sortRecipes(newest, RecipeFilterHelper.SORT_NEWEST);
        assertEquals(Arrays.asList("Cherry Jam", "apple pie", "Banana Bread"), names(newest));

        List<RecipeEntity> unknownMode = new ArrayList<>(recipes);
        RecipeFilterHelper.sortRecipes(unknownMode, 99);
        assertEquals(names(newest), names(unknownMode));
    }

    @Test
    public void filterRecipes_ranksTitleMatchesBeforeIngredientMatches() {
        RecipeEntity ingredientOnly = recipe(1, "Sabzi", "Main Course");
        ingredientOnly.setIngredients("1 cup paneer, tomatoes");
        RecipeEntity titleContains = recipe(2, "Shahi Paneer", "Main Course");
        RecipeEntity titleStarts = recipe(3, "Paneer Tikka", "Snacks");
        RecipeEntity exactTitle = recipe(4, "Paneer", "Main Course");

        List<RecipeEntity> ranked = RecipeFilterHelper.filterRecipes(
                Arrays.asList(ingredientOnly, titleContains, titleStarts, exactTitle),
                "paneer",
                RecipeFilterHelper.CATEGORY_ALL,
                0,
                Collections.emptyList(),
                Collections.emptyList(),
                RecipeFilterHelper.SORT_AZ,
                Locale.ROOT
        );

        assertEquals(Arrays.asList("Paneer", "Paneer Tikka", "Shahi Paneer", "Sabzi"), names(ranked));
    }

    @Test
    public void filterRecipes_breaksEqualRankAndTimeTiesById() {
        RecipeEntity first = recipe(1, "Paneer Curry", "Main Course");
        RecipeEntity second = recipe(2, "Paneer Tikka", "Main Course");

        first.setCookTimeMinutes(20);
        second.setCookTimeMinutes(20);

        for (List<RecipeEntity> input : Arrays.asList(
                Arrays.asList(first, second),
                Arrays.asList(second, first))) {
            assertEquals(Arrays.asList("Paneer Tikka", "Paneer Curry"),
                    names(RecipeFilterHelper.filterRecipes(
                            input, "paneer", RecipeFilterHelper.CATEGORY_ALL,
                            0, Collections.emptyList(), Collections.emptyList(),
                            RecipeFilterHelper.SORT_QUICKEST, Locale.ROOT)));
        }
    }

    @Test
    public void filterRecipes_preservesActiveFiltersDuringRanking() {
        RecipeEntity ingredient = recipe(1, "Sabzi", "Main Course");
        ingredient.setIngredients("paneer");

        RecipeEntity prefix = recipe(2, "Paneer Curry", "Main Course");
        RecipeEntity wrongCategory = recipe(3, "Paneer", "Snacks");
        RecipeEntity missingLabel = recipe(4, "Paneer", "Main Course");

        RecipeLabelEntity label = new RecipeLabelEntity("Dinner");
        label.setId(7);

        List<RecipeLabelCrossRef> refs = Arrays.asList(
                new RecipeLabelCrossRef(1, 7),
                new RecipeLabelCrossRef(2, 7),
                new RecipeLabelCrossRef(3, 7));

        assertEquals(Arrays.asList("Paneer Curry", "Sabzi"),
                names(RecipeFilterHelper.filterRecipes(
                        Arrays.asList(ingredient, prefix, wrongCategory, missingLabel),
                        "paneer", RecipeFilterHelper.CATEGORY_MAIN_COURSE,
                        7, refs, Collections.singletonList(label),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
    }

    @Test
    public void filterRecipes_preservesSelectedSortForEqualRanks() {
        RecipeEntity curry = recipe(1, "Paneer Curry", "Main Course");
        RecipeEntity tikka = recipe(2, "Paneer Tikka", "Main Course");

        assertEquals(Arrays.asList("Paneer Curry", "Paneer Tikka"),
                names(RecipeFilterHelper.filterRecipes(
                        Arrays.asList(tikka, curry),
                        "paneer", RecipeFilterHelper.CATEGORY_ALL,
                        0, Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_AZ, Locale.ROOT)));
    }

    @Test
    public void countAndFind_coverNulls() {
        RecipeEntity dal = recipe(1, "Dal", "Main Course");
        List<RecipeEntity> recipes = Arrays.asList(dal, recipe(2, "Poha", "Breakfast"));
        assertEquals(1, RecipeFilterHelper.countForCategory(
                recipes, RecipeFilterHelper.CATEGORY_MAIN_COURSE));
        assertEquals(0, RecipeFilterHelper.countForCategory(null, RecipeFilterHelper.CATEGORY_ALL));
        assertSame(dal, RecipeFilterHelper.findRecipeById(recipes, 1));
        assertNull(RecipeFilterHelper.findRecipeById(recipes, 99));
        assertNull(RecipeFilterHelper.findRecipeById(null, 1));
    }

    @Test
    public void resolveSourcePlatform_classifiesUrlsAndManualRecipes() {
        RecipeEntity ytWatch = recipe(1, "YT Watch", "Main Course");
        ytWatch.setVideoPath("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        ytWatch.setVideoSource(LinkParserUtil.SOURCE_YOUTUBE);

        RecipeEntity ytShort = recipe(2, "YT Short", "Snacks");
        ytShort.setVideoPath("https://youtu.be/dQw4w9WgXcQ");

        RecipeEntity igReel = recipe(3, "IG Reel", "Snacks");
        igReel.setVideoPath("https://www.instagram.com/reel/ABC123def/");

        RecipeEntity blog = recipe(4, "Blog Curry", "Main Course");
        blog.setVideoPath("https://unknown-cooking-blog.example/recipes/curry");

        RecipeEntity manualEmpty = recipe(5, "Dadi Dal", "Main Course");
        manualEmpty.setVideoPath("");

        RecipeEntity manualNull = recipe(6, "Nani Kheer", "Sweets");
        manualNull.setVideoPath(null);

        RecipeEntity manualLocalFile = recipe(7, "Phone Video", "Breakfast");
        manualLocalFile.setVideoPath("content://media/external/video/media/42");

        assertEquals(RecipeFilterHelper.SOURCE_YOUTUBE,
                RecipeFilterHelper.resolveSourcePlatform(ytWatch));
        assertEquals(RecipeFilterHelper.SOURCE_YOUTUBE,
                RecipeFilterHelper.resolveSourcePlatform(ytShort));
        assertEquals(RecipeFilterHelper.SOURCE_INSTAGRAM,
                RecipeFilterHelper.resolveSourcePlatform(igReel));
        assertEquals(RecipeFilterHelper.SOURCE_WEB,
                RecipeFilterHelper.resolveSourcePlatform(blog));
        assertEquals(RecipeFilterHelper.SOURCE_MANUAL,
                RecipeFilterHelper.resolveSourcePlatform(manualEmpty));
        assertEquals(RecipeFilterHelper.SOURCE_MANUAL,
                RecipeFilterHelper.resolveSourcePlatform(manualNull));
        assertEquals(RecipeFilterHelper.SOURCE_MANUAL,
                RecipeFilterHelper.resolveSourcePlatform(manualLocalFile));
        assertEquals(RecipeFilterHelper.SOURCE_MANUAL,
                RecipeFilterHelper.resolveSourcePlatform(null));
    }

    @Test
    public void filterRecipes_combinesSourceFilterWithSearchAndCounts() {
        RecipeEntity ytPaneer = recipe(1, "Paneer Tikka", "Snacks");
        ytPaneer.setVideoPath("https://www.youtube.com/watch?v=dQw4w9WgXcQ");

        RecipeEntity igPaneer = recipe(2, "Paneer Reel", "Snacks");
        igPaneer.setVideoPath("https://www.instagram.com/reel/ABC123def/");

        RecipeEntity webDal = recipe(3, "Dal Makhani", "Main Course");
        webDal.setVideoPath("https://some-food-site.org/dal");

        RecipeEntity manualPaneer = recipe(4, "Family Paneer", "Main Course");
        manualPaneer.setVideoPath("");

        List<RecipeEntity> all = Arrays.asList(ytPaneer, igPaneer, webDal, manualPaneer);

        assertEquals(4, RecipeFilterHelper.countForSource(all, RecipeFilterHelper.SOURCE_ALL));
        assertEquals(1, RecipeFilterHelper.countForSource(all, RecipeFilterHelper.SOURCE_YOUTUBE));
        assertEquals(1, RecipeFilterHelper.countForSource(all, RecipeFilterHelper.SOURCE_INSTAGRAM));
        assertEquals(1, RecipeFilterHelper.countForSource(all, RecipeFilterHelper.SOURCE_WEB));
        assertEquals(1, RecipeFilterHelper.countForSource(all, RecipeFilterHelper.SOURCE_MANUAL));

        assertEquals(Collections.singletonList("Paneer Tikka"),
                names(RecipeFilterHelper.filterRecipes(
                        all, "paneer", RecipeFilterHelper.CATEGORY_ALL,
                        RecipeFilterHelper.SOURCE_YOUTUBE, 0,
                        Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));

        assertEquals(Collections.singletonList("Family Paneer"),
                names(RecipeFilterHelper.filterRecipes(
                        all, "paneer", RecipeFilterHelper.CATEGORY_ALL,
                        RecipeFilterHelper.SOURCE_MANUAL, 0,
                        Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));

        assertTrue(RecipeFilterHelper.filterRecipes(
                all, "paneer", RecipeFilterHelper.CATEGORY_ALL,
                RecipeFilterHelper.SOURCE_WEB, 0,
                Collections.emptyList(), Collections.emptyList(),
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT).isEmpty());
    }

    @Test
    public void matchesDifficulty_matchesEachLevelAndRejectsOthers() {
        RecipeEntity easy = recipe(1, "Poha", "Breakfast");
        easy.setDifficulty("Easy");
        RecipeEntity medium = recipe(2, "Dal Tadka", "Main Course");
        medium.setDifficulty("Medium");
        RecipeEntity hard = recipe(3, "Biryani", "Main Course");
        hard.setDifficulty("Hard");
        RecipeEntity unset = recipe(4, "Mystery", "Main Course");

        assertTrue(RecipeFilterHelper.matchesDifficulty(easy, RecipeFilterHelper.DIFFICULTY_EASY));
        assertTrue(RecipeFilterHelper.matchesDifficulty(
                medium, RecipeFilterHelper.DIFFICULTY_MEDIUM));
        assertTrue(RecipeFilterHelper.matchesDifficulty(hard, RecipeFilterHelper.DIFFICULTY_HARD));
        // Stored keys match case-insensitively, like the difficulty spinner.
        assertTrue(RecipeFilterHelper.matchesDifficulty(easy, "easy"));

        assertFalse(RecipeFilterHelper.matchesDifficulty(easy, RecipeFilterHelper.DIFFICULTY_HARD));
        assertFalse(RecipeFilterHelper.matchesDifficulty(
                medium, RecipeFilterHelper.DIFFICULTY_EASY));
        // A recipe with no stored difficulty never matches a chosen level.
        assertFalse(RecipeFilterHelper.matchesDifficulty(
                unset, RecipeFilterHelper.DIFFICULTY_EASY));
        assertFalse(RecipeFilterHelper.matchesDifficulty(null, RecipeFilterHelper.DIFFICULTY_EASY));

        List<RecipeEntity> all = Arrays.asList(easy, medium, hard, unset);
        assertEquals(1, RecipeFilterHelper.countForDifficulty(
                all, RecipeFilterHelper.DIFFICULTY_EASY));
        assertEquals(1, RecipeFilterHelper.countForDifficulty(
                all, RecipeFilterHelper.DIFFICULTY_MEDIUM));
        assertEquals(1, RecipeFilterHelper.countForDifficulty(
                all, RecipeFilterHelper.DIFFICULTY_HARD));
        assertEquals(0, RecipeFilterHelper.countForDifficulty(
                null, RecipeFilterHelper.DIFFICULTY_EASY));
    }

    @Test
    public void filterRecipes_difficultyNarrowsAndNoSelectionKeepsResult() {
        RecipeEntity easy = recipe(1, "Poha", "Breakfast");
        easy.setDifficulty("Easy");
        RecipeEntity medium = recipe(2, "Dal Tadka", "Main Course");
        medium.setDifficulty("Medium");
        RecipeEntity hard = recipe(3, "Biryani", "Main Course");
        hard.setDifficulty("Hard");
        List<RecipeEntity> all = Arrays.asList(easy, medium, hard);

        assertEquals(Collections.singletonList("Poha"),
                names(RecipeFilterHelper.filterRecipes(
                        all, "", RecipeFilterHelper.CATEGORY_ALL,
                        RecipeFilterHelper.SOURCE_ALL, RecipeFilterHelper.DIFFICULTY_EASY, 0,
                        Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
        assertEquals(Collections.singletonList("Dal Tadka"),
                names(RecipeFilterHelper.filterRecipes(
                        all, "", RecipeFilterHelper.CATEGORY_ALL,
                        RecipeFilterHelper.SOURCE_ALL, RecipeFilterHelper.DIFFICULTY_MEDIUM, 0,
                        Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
        assertEquals(Collections.singletonList("Biryani"),
                names(RecipeFilterHelper.filterRecipes(
                        all, "", RecipeFilterHelper.CATEGORY_ALL,
                        RecipeFilterHelper.SOURCE_ALL, RecipeFilterHelper.DIFFICULTY_HARD, 0,
                        Collections.emptyList(), Collections.emptyList(),
                        RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));

        // No difficulty chosen keeps the previous result unchanged.
        List<String> unfiltered = names(RecipeFilterHelper.filterRecipes(
                all, "", RecipeFilterHelper.CATEGORY_ALL, 0,
                Collections.emptyList(), Collections.emptyList(),
                RecipeFilterHelper.SORT_NEWEST, Locale.ROOT));
        for (String noSelection : Arrays.asList(
                null, "", "  ", RecipeFilterHelper.DIFFICULTY_ALL)) {
            assertEquals(unfiltered, names(RecipeFilterHelper.filterRecipes(
                    all, "", RecipeFilterHelper.CATEGORY_ALL,
                    RecipeFilterHelper.SOURCE_ALL, noSelection, 0,
                    Collections.emptyList(), Collections.emptyList(),
                    RecipeFilterHelper.SORT_NEWEST, Locale.ROOT)));
            assertEquals(3, RecipeFilterHelper.countForDifficulty(all, noSelection));
        }
    }
}
