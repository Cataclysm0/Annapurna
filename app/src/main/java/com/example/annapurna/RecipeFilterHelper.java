// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure filtering, searching, and sorting for the recipe list, lifted out of
 * MainActivity. Category keys are the stored/filter values, not display text.
 */
public final class RecipeFilterHelper {

    public static final String CATEGORY_ALL = "ALL";
    public static final String CATEGORY_FAVORITES = "FAVORITES";
    public static final String CATEGORY_QUICK = "QUICK";
    public static final String CATEGORY_HIGH_PROTEIN = "HIGH_PROTEIN";
    public static final String CATEGORY_UNDER_400 = "UNDER_400";
    public static final String CATEGORY_READY_PANTRY = "READY_PANTRY";
    public static final String CATEGORY_BREAKFAST = "Breakfast";
    public static final String CATEGORY_MAIN_COURSE = "Main Course";
    public static final String CATEGORY_SWEETS = "Sweets";
    public static final String CATEGORY_SNACKS = "Snacks";
    public static final String CATEGORY_BEVERAGES = "Beverages";
    public static final String CATEGORY_SIDE_DISH = "Side Dish";

    public static final String SOURCE_ALL = "ALL";
    public static final String SOURCE_YOUTUBE = "YOUTUBE";
    public static final String SOURCE_INSTAGRAM = "INSTAGRAM";
    public static final String SOURCE_WEB = "WEB";
    public static final String SOURCE_MANUAL = "MANUAL";

    /** Difficulty filter values; Easy/Medium/Hard are the stored recipe keys. */
    public static final String DIFFICULTY_ALL = "ALL";
    public static final String DIFFICULTY_EASY = "Easy";
    public static final String DIFFICULTY_MEDIUM = "Medium";
    public static final String DIFFICULTY_HARD = "Hard";

    /** Older stored spellings that still count towards their chip. */
    static final String LEGACY_CATEGORY_DESSERT = "Dessert";
    static final String LEGACY_CATEGORY_BEVERAGE = "Beverage";

    /** A recipe counts as quick at or under this many total minutes. */
    public static final int QUICK_MAX_MINUTES = 30;
    public static final double HIGH_PROTEIN_MIN_GRAMS = 20.0;
    public static final double UNDER_CALORIES_MAX = 400.0;

    public static final int SORT_NEWEST = 0;
    public static final int SORT_AZ = 1;
    public static final int SORT_QUICKEST = 2;
    public static final int SORT_FAVORITES = 3;
    public static final int SORT_MOST_COOKED = 4;

    private RecipeFilterHelper() {
    }

    public static boolean matchesCategory(RecipeEntity recipe, String category) {
        if (recipe == null || category == null) {
            return false;
        }
        if (CATEGORY_ALL.equals(category)) {
            return true;
        }
        if (CATEGORY_FAVORITES.equals(category)) {
            return recipe.isFavorite();
        }
        if (CATEGORY_QUICK.equals(category)) {
            int totalTime = recipe.getPrepTimeMinutes() + recipe.getCookTimeMinutes();
            return totalTime > 0 && totalTime <= QUICK_MAX_MINUTES;
        }
        if (CATEGORY_HIGH_PROTEIN.equals(category)) {
            return parseLeadingDouble(recipe.getProtein()) >= HIGH_PROTEIN_MIN_GRAMS;
        }
        if (CATEGORY_UNDER_400.equals(category)) {
            double kcal = parseLeadingDouble(recipe.getCalories());
            return kcal > 0.0 && kcal <= UNDER_CALORIES_MAX;
        }
        if (CATEGORY_READY_PANTRY.equals(category)) {
            return false; // Evaluated with live pantry list via matchesCategoryWithPantry
        }
        String stored = recipe.getCategory();
        if (stored == null) {
            return false;
        }
        if (CATEGORY_SWEETS.equals(category) && LEGACY_CATEGORY_DESSERT.equalsIgnoreCase(stored)) {
            return true;
        }
        if (CATEGORY_BEVERAGES.equals(category)
                && LEGACY_CATEGORY_BEVERAGE.equalsIgnoreCase(stored)) {
            return true;
        }
        return stored.equalsIgnoreCase(category);
    }

    public static boolean matchesCategoryWithPantry(
            RecipeEntity recipe, String category, java.util.Set<Integer> readyRecipeIds) {
        if (CATEGORY_READY_PANTRY.equals(category)) {
            return recipe != null && readyRecipeIds != null && readyRecipeIds.contains(recipe.getId());
        }
        return matchesCategory(recipe, category);
    }

    private static double parseLeadingDouble(String raw) {
        if (raw == null || raw.trim().isEmpty()) return 0.0;
        String normalized = ExtractionAccuracyUtil.normalizeIndicDigits(raw.trim());
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(normalized);
        if (m.find()) {
            String val = m.group(1);
            if (val != null) {
                try {
                    return Double.parseDouble(val);
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0.0;
    }

    public static int countForCategory(List<RecipeEntity> recipes, String category) {
        if (recipes == null || category == null) {
            return 0;
        }
        int count = 0;
        for (RecipeEntity recipe : recipes) {
            if (matchesCategory(recipe, category)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Resolves a recipe's source platform filter bucket from its saved URL
     * and stored videoSource metadata. Recipes without a web URL count as
     * Manual; unknown web domains count as Web.
     */
    public static String resolveSourcePlatform(RecipeEntity recipe) {
        if (recipe == null) {
            return SOURCE_MANUAL;
        }
        String videoPath = recipe.getVideoPath() != null ? recipe.getVideoPath().trim() : "";
        String videoSource = recipe.getVideoSource() != null ? recipe.getVideoSource().trim() : "";
        String detectedFromUrl = LinkParserUtil.detectSource(videoPath);

        if (LinkParserUtil.SOURCE_YOUTUBE.equals(detectedFromUrl)
                || LinkParserUtil.SOURCE_YOUTUBE.equalsIgnoreCase(videoSource)) {
            return SOURCE_YOUTUBE;
        }
        if (LinkParserUtil.SOURCE_INSTAGRAM.equals(detectedFromUrl)
                || LinkParserUtil.SOURCE_INSTAGRAM.equalsIgnoreCase(videoSource)) {
            return SOURCE_INSTAGRAM;
        }
        if (isWebUrl(videoPath)) {
            return SOURCE_WEB;
        }
        return SOURCE_MANUAL;
    }

    private static boolean isWebUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) {
            return false;
        }
        String lower = rawUrl.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    public static boolean matchesSourceFilter(RecipeEntity recipe, String sourceFilter) {
        if (recipe == null || sourceFilter == null) {
            return false;
        }
        if (SOURCE_ALL.equals(sourceFilter)) {
            return true;
        }
        return sourceFilter.equals(resolveSourcePlatform(recipe));
    }

    public static int countForSource(List<RecipeEntity> recipes, String sourceFilter) {
        if (recipes == null || sourceFilter == null) {
            return 0;
        }
        int count = 0;
        for (RecipeEntity recipe : recipes) {
            if (matchesSourceFilter(recipe, sourceFilter)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Difficulty filter (Easy / Medium / Hard) against the recipe's stored
     * difficulty key. No difficulty chosen — null, blank, or
     * {@link #DIFFICULTY_ALL} — matches every recipe, so existing results
     * stay unchanged until a difficulty is selected.
     */
    public static boolean matchesDifficulty(RecipeEntity recipe, String difficultyFilter) {
        if (recipe == null) {
            return false;
        }
        if (difficultyFilter == null || difficultyFilter.trim().isEmpty()
                || DIFFICULTY_ALL.equalsIgnoreCase(difficultyFilter.trim())) {
            return true;
        }
        String stored = recipe.getDifficulty();
        return stored != null && stored.trim().equalsIgnoreCase(difficultyFilter.trim());
    }

    public static int countForDifficulty(List<RecipeEntity> recipes, String difficultyFilter) {
        if (recipes == null) {
            return 0;
        }
        int count = 0;
        for (RecipeEntity recipe : recipes) {
            if (matchesDifficulty(recipe, difficultyFilter)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Category chip, label chip, and search text applied together, then
     * sorted. Returns a new list; the input order is left untouched.
     */
    public static List<RecipeEntity> filterRecipes(
            List<RecipeEntity> recipes, String query, String selectedCategory,
            int selectedLabelId, List<RecipeLabelCrossRef> labelCrossRefs,
            List<RecipeLabelEntity> allLabels, int sortMode, Locale locale) {
        return filterRecipes(
                recipes, query, selectedCategory, SOURCE_ALL, selectedLabelId,
                labelCrossRefs, allLabels, sortMode, locale);
    }

    /**
     * Category chip, source platform chip, label chip, and search text applied
     * together, then sorted. Returns a new list; the input order is left untouched.
     */
    public static List<RecipeEntity> filterRecipes(
            List<RecipeEntity> recipes, String query, String selectedCategory,
            String selectedSource, int selectedLabelId,
            List<RecipeLabelCrossRef> labelCrossRefs,
            List<RecipeLabelEntity> allLabels, int sortMode, Locale locale) {
        return filterRecipes(
                recipes, query, selectedCategory, selectedSource, DIFFICULTY_ALL,
                selectedLabelId, labelCrossRefs, allLabels, sortMode, locale);
    }

    /**
     * Category chip, source platform chip, difficulty filter, label chip, and
     * search text applied together, then sorted. A null/blank/
     * {@link #DIFFICULTY_ALL} difficulty keeps the previous result unchanged.
     * Returns a new list; the input order is left untouched.
     */
    public static List<RecipeEntity> filterRecipes(
            List<RecipeEntity> recipes, String query, String selectedCategory,
            String selectedSource, String selectedDifficulty, int selectedLabelId,
            List<RecipeLabelCrossRef> labelCrossRefs,
            List<RecipeLabelEntity> allLabels, int sortMode, Locale locale) {
        String lowerQuery = query != null ? query.toLowerCase(locale).trim() : "";
        String activeSource = selectedSource != null ? selectedSource : SOURCE_ALL;
        List<RecipeEntity> filtered = new ArrayList<>();
        if (recipes != null) {
            for (RecipeEntity recipe : recipes) {
                boolean matchesCategory = matchesCategory(recipe, selectedCategory)
                        && matchesSourceFilter(recipe, activeSource)
                        && matchesDifficulty(recipe, selectedDifficulty)
                        && RecipeLabelUtil.recipeHasLabel(
                                recipe.getId(), selectedLabelId, labelCrossRefs);
                boolean matchesSearch = lowerQuery.isEmpty()
                        || containsIgnoreCase(recipe.getName(), lowerQuery, locale)
                        || containsIgnoreCase(recipe.getChef(), lowerQuery, locale)
                        || containsIgnoreCase(recipe.getCategory(), lowerQuery, locale)
                        || containsIgnoreCase(recipe.getOccasion(), lowerQuery, locale)
                        || containsIgnoreCase(recipe.getIngredients(), lowerQuery, locale)
                        || matchesLabelName(recipe.getId(), lowerQuery,
                                labelCrossRefs, allLabels, locale)
                        || SmartCollectionsAndFuzzySearch.fuzzyMatches(recipe.getName(), lowerQuery)
                        || SmartCollectionsAndFuzzySearch.fuzzyMatches(recipe.getIngredients(), lowerQuery);
                if (matchesCategory && matchesSearch) {
                    filtered.add(recipe);
                }
            }
        }
        // Establish a deterministic fallback for equal search and sort scores.
        if (!lowerQuery.isEmpty()) {
            filtered.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        }
        sortRecipes(filtered, sortMode);
        if (!lowerQuery.isEmpty()) {
            filtered.sort(java.util.Comparator.comparingInt(
                    recipe -> searchMatchRank(recipe, lowerQuery, labelCrossRefs, allLabels, locale)));
        }
        return filtered;
    }

    /**
     * Ranks search hits so exact/prefix/substring title matches appear before
     * chef/category/occasion/label matches, which appear before ingredient matches.
     */
    static int searchMatchRank(
            RecipeEntity recipe, String lowerQuery,
            List<RecipeLabelCrossRef> labelCrossRefs,
            List<RecipeLabelEntity> allLabels, Locale locale) {
        if (recipe == null || lowerQuery == null || lowerQuery.isEmpty()) {
            return 0;
        }
        String name = recipe.getName() != null ? recipe.getName().trim().toLowerCase(locale) : "";
        if (!name.isEmpty()) {
            if (name.equals(lowerQuery)) return 0;
            if (name.startsWith(lowerQuery)) return 1;
            if (name.contains(lowerQuery)) return 2;
        }
        if (containsIgnoreCase(recipe.getChef(), lowerQuery, locale)
                || containsIgnoreCase(recipe.getCategory(), lowerQuery, locale)
                || containsIgnoreCase(recipe.getOccasion(), lowerQuery, locale)
                || matchesLabelName(recipe.getId(), lowerQuery, labelCrossRefs, allLabels, locale)) {
            return 3;
        }
        return 4;
    }

    static boolean matchesLabelName(
            int recipeId, String lowerQuery, List<RecipeLabelCrossRef> labelCrossRefs,
            List<RecipeLabelEntity> allLabels, Locale locale) {
        if (lowerQuery.isEmpty() || labelCrossRefs == null || allLabels == null) {
            return false;
        }
        for (RecipeLabelCrossRef ref : labelCrossRefs) {
            if (ref == null || ref.getRecipeId() != recipeId) {
                continue;
            }
            for (RecipeLabelEntity label : allLabels) {
                if (label != null && label.getId() == ref.getLabelId()
                        && containsIgnoreCase(label.getName(), lowerQuery, locale)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean containsIgnoreCase(String value, String lowerQuery, Locale locale) {
        return value != null && value.toLowerCase(locale).contains(lowerQuery);
    }

    /** Sorts in place; unknown modes fall back to newest first. */
    public static void sortRecipes(List<RecipeEntity> list, int sortMode) {
        if (sortMode == SORT_AZ) {
            list.sort((a, b) -> {
                String nameA = a.getName() != null ? a.getName() : "";
                String nameB = b.getName() != null ? b.getName() : "";
                return nameA.compareToIgnoreCase(nameB);
            });
        } else if (sortMode == SORT_QUICKEST) {
            list.sort((a, b) -> {
                int totalA = a.getPrepTimeMinutes() + a.getCookTimeMinutes();
                int totalB = b.getPrepTimeMinutes() + b.getCookTimeMinutes();
                int scoreA = totalA > 0 ? totalA : Integer.MAX_VALUE;
                int scoreB = totalB > 0 ? totalB : Integer.MAX_VALUE;
                return Integer.compare(scoreA, scoreB);
            });
        } else if (sortMode == SORT_FAVORITES) {
            list.sort((a, b) -> {
                int favoriteCmp = Boolean.compare(b.isFavorite(), a.isFavorite());
                return favoriteCmp != 0 ? favoriteCmp : Integer.compare(b.getId(), a.getId());
            });
        } else if (sortMode == SORT_MOST_COOKED) {
            list.sort((a, b) -> {
                int countCmp = Integer.compare(b.getCookCount(), a.getCookCount());
                if (countCmp != 0) return countCmp;
                int lastCmp = Long.compare(b.getLastCookedAtMillis(), a.getLastCookedAtMillis());
                return lastCmp != 0 ? lastCmp : Integer.compare(b.getId(), a.getId());
            });
        } else {
            list.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        }
    }

    public static RecipeEntity findRecipeById(List<RecipeEntity> recipes, int recipeId) {
        if (recipes != null) {
            for (RecipeEntity recipe : recipes) {
                if (recipe != null && recipe.getId() == recipeId) {
                    return recipe;
                }
            }
        }
        return null;
    }

    /**
     * Evaluates if a recipe is diabetic-friendly based on low sugar and carbs.
     */
    public static boolean isDiabeticFriendly(RecipeEntity recipe) {
        if (recipe == null) return false;
        String ingredients = recipe.getIngredients() != null ? recipe.getIngredients().toLowerCase(Locale.ROOT) : "";
        if (ingredients.contains("sugar") || ingredients.contains("jaggery") || ingredients.contains("maida")) {
            return false;
        }
        return true;
    }

    /**
     * Calculates similar recipes using ingredient and category token similarity.
     */
    public static List<RecipeEntity> calculateSimilarRecipes(
            RecipeEntity target, List<RecipeEntity> allRecipes, int limit) {
        List<RecipeEntity> results = new ArrayList<>();
        if (target == null || allRecipes == null || allRecipes.isEmpty()) {
            return results;
        }

        String targetIngredients = target.getIngredients() != null ? target.getIngredients().toLowerCase(Locale.ROOT) : "";
        String targetCategory = target.getCategory() != null ? target.getCategory().toLowerCase(Locale.ROOT) : "";

        List<RecipeEntity> candidates = new ArrayList<>();
        for (RecipeEntity recipe : allRecipes) {
            if (recipe != null && recipe.getId() != target.getId()) {
                candidates.add(recipe);
            }
        }

        candidates.sort((a, b) -> {
            double scoreA = computeSimilarityScore(targetIngredients, targetCategory, a);
            double scoreB = computeSimilarityScore(targetIngredients, targetCategory, b);
            return Double.compare(scoreB, scoreA);
        });

        for (int i = 0; i < Math.min(limit, candidates.size()); i++) {
            results.add(candidates.get(i));
        }
        return results;
    }

    private static double computeSimilarityScore(String targetIngredients, String targetCategory, RecipeEntity candidate) {
        if (candidate == null) return 0.0;
        double score = 0.0;

        if (targetCategory != null && !targetCategory.isEmpty()
                && candidate.getCategory() != null
                && targetCategory.equalsIgnoreCase(candidate.getCategory())) {
            score += 0.4;
        }

        String candIngredients = candidate.getIngredients() != null ? candidate.getIngredients().toLowerCase(Locale.ROOT) : "";
        if (!targetIngredients.isEmpty() && !candIngredients.isEmpty()) {
            String[] targetTokens = targetIngredients.split("\\s+");
            String[] candTokens = candIngredients.split("\\s+");
            int matches = 0;
            for (String t : targetTokens) {
                if (t.length() > 3 && candIngredients.contains(t)) {
                    matches++;
                }
            }
            score += (matches * 0.1);
        }
        return score;
    }
}
