// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Package-private helper extracted from {@link WebRecipeParserUtil} for
 * linear-time extraction of structured ingredients, instructions, notes,
 * chapters, servings, and time hints from video descriptions and captions.
 */
final class VideoDescriptionRecipeExtractor {

    private VideoDescriptionRecipeExtractor() {
    }

    private static int safeParseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // Section modes used by extractRecipeFromVideoDescription.
    private static final int MODE_GENERAL = 0;
    private static final int MODE_INGREDIENTS = 1;
    private static final int MODE_INSTRUCTIONS = 2;
    private static final int MODE_NOTES = 3;
    private static final int MODE_CHAPTERS = 4;

    private static final Set<String> INGREDIENT_HEADERS = new HashSet<>(Arrays.asList(
            "ingredient", "ingredients", "ingredient list", "ingredients list",
            "ingredients needed", "ingredients required", "what you need",
            "you will need", "you ll need", "shopping list",
            "सामग्री", "आवश्यक सामग्री", "ज़रूरी सामग्री", "जरूरी सामग्री",
            "सामग्री सूची", "लगने वाली सामग्री", "आवश्यक चीजें", "आवश्यक चीज़ें",
            "samagri", "aavashyak samagri", "avashyak samagri", "zaruri samagri",
            "zaroori samagri", "samagri list", "lagne wali samagri",
            "kya kya chahiye", "kya chahiye", "chahiye hoga",
            "aavashyak cheezein", "zaruri cheezein", "zaroori cheezein",
            "साहित्य", "लागणारे साहित्य", "સામગ્રી", "જરૂરી સામગ્રી",
            "தேவையான பொருட்கள்", "பொருட்கள்", "উপকরণ", "প্রয়োজনীয় উপকরণ"
    ));

    private static final Set<String> INSTRUCTION_HEADERS = new HashSet<>(Arrays.asList(
            "instruction", "instructions", "method", "directions", "direction",
            "steps", "step by step", "preparation", "how to make", "how to prepare",
            "procedure", "cooking instructions", "recipe steps", "cooking method",
            "method of preparation", "lets cook", "let s cook",
            "विधि", "बनाने की विधि", "तैयारी", "बनाने का तरीका", "कैसे बनाएं",
            "कैसे बनायें", "पकाने की विधि", "रेसिपी विधि", "बनाने की प्रक्रिया",
            "vidhi", "banane ki vidhi", "banane ka tarika", "banane ka tareeka",
            "kaise banaye", "kaise banayein", "kaise banayen", "tarika", "tareeka",
            "tayari", "taiyari", "pakane ki vidhi", "recipe banane ki vidhi",
            "banane ke steps", "banane ki process",
            "कृती", "रीती", "બનાવવાની રીત", "રીત",
            "செய்முறை", "செய்யும் முறை", "প্রণালী", "তৈরির পদ্ধতি"
    ));

    private static final Set<String> NOTES_HEADERS = new HashSet<>(Arrays.asList(
            "note", "notes", "tip", "tips", "pro tip", "pro tips", "chef tip",
            "serving suggestion", "serving suggestions",
            "नोट्स", "टिप्स", "सुझाव", "परोसने का सुझाव",
            "sujhav", "parosne ka sujhav", "khaas baat", "खास बात"
    ));

    private static final Set<String> CHAPTER_HEADERS = new HashSet<>(Arrays.asList(
            "chapter", "chapters", "timestamp", "timestamps", "timeline",
            "अध्याय", "चैप्टर", "समय सूची"
    ));

    private static final Set<String> QUANTITY_WORDS = new HashSet<>(Arrays.asList(
            "a", "an", "half", "quarter", "one", "two", "three", "four", "five",
            "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
            "ek", "do", "teen", "tin", "chaar", "char", "paanch", "panch",
            "chhe", "chhah", "saat", "aath", "nau", "das",
            "aadha", "adha", "aadhi", "adhi", "paav", "pav",
            "एक", "दो", "तीन", "चार", "पांच", "पाँच", "छह", "सात", "आठ", "नौ",
            "दस", "आधा", "आधी", "पाव"
    ));

    private static final Set<String> QUANTITY_UNITS = new HashSet<>(Arrays.asList(
            "cup", "cups", "tbsp", "tbs", "tsp", "teaspoon", "teaspoons",
            "tablespoon", "tablespoons", "gram", "grams", "g", "gm", "gms",
            "kg", "kilogram", "kilograms", "ml", "millilitre", "millilitres",
            "milliliter", "milliliters", "l", "litre", "litres", "liter", "liters",
            "pinch", "pinches", "handful", "piece", "pieces", "slice", "slices",
            "clove", "cloves", "inch", "inches", "cm", "mm", "packet", "packets",
            "pack", "can", "cans", "bunch", "bunches", "sprig", "sprigs",
            "stick", "sticks", "bowl", "bowls", "glass", "glasses", "katori",
            "chamach", "chammach", "bada", "bade", "chhota", "chhote", "chota",
            "कप", "चम्मच", "बड़ा", "बड़े", "छोटा", "छोटे", "ग्राम", "किलो",
            "मिली", "लीटर", "चुटकी", "कटोरी", "गिलास", "टुकड़ा", "टुकड़े",
            "दाना", "दाने"
    ));

    private static final Set<String> NOT_INGREDIENT_AFTER_QUANTITY = new HashSet<>(Arrays.asList(
            "minute", "minutes", "min", "mins", "second", "seconds", "sec", "secs",
            "hour", "hours", "hr", "hrs", "serving", "servings", "people",
            "person", "persons", "calorie", "calories", "kcal", "degree", "degrees",
            "way", "ways", "tip", "tips", "reason", "reasons", "step", "steps",
            "time", "times", "day", "days", "week", "weeks", "year", "years",
            "मिनट", "सेकंड", "घंटा", "घंटे", "लोग", "सर्विंग"
    ));

    private static final Set<String> COOKING_VERBS = new HashSet<>(Arrays.asList(
            "add", "bake", "beat", "blend", "boil", "bring", "brush", "chop",
            "coat", "cook", "cover", "crush", "cut", "drain", "drizzle", "flip",
            "fold", "fry", "garnish", "grate", "grease", "grill", "grind", "heat",
            "knead", "layer", "let", "lower", "marinate", "mash", "melt", "mix",
            "peel", "place", "pour", "preheat", "press", "reduce", "remove",
            "rest", "rinse", "roast", "roll", "saute", "sauté", "season", "serve",
            "set", "shape", "simmer", "slice", "soak", "spread", "sprinkle",
            "seal", "steam", "stir", "strain", "stuff", "temper", "toast", "toss",
            "assemble", "close", "divide", "dust", "fill", "flatten", "repeat",
            "reserve", "return", "scatter", "squeeze", "wrap",
            "transfer", "turn", "uncover", "warm", "wash", "whisk",
            "dalein", "daalein", "dalen", "daalen", "milayein", "milayen",
            "pakayein", "pakayen", "bhunein", "bhunen", "ubalein", "ubalen",
            "kaatein", "katein", "gholein", "gholen", "lagayein", "lagayen",
            "rakhein", "rakhen", "dhakein", "dhaken", "chalayein", "chalayen",
            "parosein", "parosen", "sajayein", "sajayen", "nikalein", "nikalen",
            "chhanein", "chhanen", "karein", "karen", "kijiye", "gundhein", "belain", "belein", "sekain", "sekein",
            "डालें", "डालिए", "मिलाएं", "मिलाएँ", "मिलाइए", "पकाएं", "पकाएँ",
            "भूनें", "उबालें", "काटें", "घोलें", "लगाएं", "लगाएँ", "रखें", "ढकें",
            "चलाएं", "चलाएँ", "परोसें", "सजाएं", "सजाएँ", "निकालें", "छानें",
            "गूंथें", "बेलें", "सेंकें", "गरम", "तड़का", "करें", "कीजिए", "करिए"
    ));

    // Hindi/Hinglish imperative verbs, which end the clause rather than
    // starting it. Kept separate so English nouns that double as verbs
    // ("coriander for garnish") are not read as steps.
    private static final Set<String> VERB_FINAL_WORDS = new HashSet<>(Arrays.asList(
            "dalein", "daalein", "dalen", "daalen", "milayein", "milayen",
            "pakayein", "pakayen", "bhunein", "bhunen", "ubalein", "ubalen",
            "kaatein", "katein", "gholein", "gholen", "lagayein", "lagayen",
            "rakhein", "rakhen", "dhakein", "dhaken", "chalayein", "chalayen",
            "parosein", "parosen", "sajayein", "sajayen", "nikalein", "nikalen",
            "chhanein", "chhanen", "karein", "karen", "kijiye",
            "gundhein", "belain", "belein", "sekain", "sekein",
            "डालें", "डालिए", "मिलाएं", "मिलाएँ", "मिलाइए", "पकाएं", "पकाएँ",
            "भूनें", "उबालें", "काटें", "घोलें", "लगाएं", "लगाएँ", "रखें", "ढकें",
            "चलाएं", "चलाएँ", "परोसें", "सजाएं", "सजाएँ", "निकालें", "छानें",
            "गूंथें", "बेलें", "सेंकें", "करें", "कीजिए", "करिए"
    ));

    private static final Set<String> CHAPTER_ACTION_WORDS = new HashSet<>(Arrays.asList(
            "making", "preparing", "preparation", "frying", "cooking", "baking",
            "mixing", "kneading", "rolling", "tempering", "garnishing", "serving",
            "assembling", "assembly", "heating", "boiling", "chopping",
            "marinating", "soaking", "grinding", "shaping", "steaming",
            "roasting", "grilling", "sauteing", "sautéing", "plating",
            "बनाना", "तैयारी", "तड़का", "परोसना", "banana", "tayari", "tadka", "parosna"
    ));

    private static final Set<String> INGREDIENT_DESCRIPTORS = new HashSet<>(Arrays.asList(
            "finely", "roughly", "thinly", "freshly", "coarsely", "chopped",
            "diced", "sliced", "grated", "minced", "crushed", "washed", "soaked",
            "drained", "peeled", "boiled", "roasted", "ground", "optional",
            "divided", "softened", "melted", "beaten", "sifted", "deveined",
            "trimmed", "halved", "quartered", "cubed", "shredded", "crumbled",
            "rinsed", "patted", "plus", "with", "approx", "approximately",
            "बारीक", "कटा", "कटी", "कसे", "पिसा", "पिसी", "उबला", "उबली",
            "barik", "kata", "kati", "pisa", "pisi", "ubla", "ubli"
    ));

    private static final Set<String> SUBSECTION_WORDS = new HashSet<>(Arrays.asList(
            "dough", "batter", "filling", "sauce", "tempering", "tadka", "topping",
            "garnish", "marinade", "masala", "gravy", "frosting", "icing",
            "syrup", "stuffing", "coating", "salad", "raita", "chutney", "chatni",
            "serving", "assembly", "plating", "base", "crust", "glaze", "dip",
            "आटा", "घोल", "भरावन", "तड़का", "सॉस", "चटनी", "गार्निश", "मैरिनेड",
            "मसाला", "aata", "atta", "ghol", "bharawan"
    ));

    private static class HeaderMatch {
        int mode;
        String inline = "";
    }

    private static class SubsectionMatch {
        String title = "";
        String inline = "";
        boolean qualified;
    }

    /** Clears login/consent/private-wall text so it is never saved as recipe data. */

    static void extractRecipeFromVideoDescription(String description, WebRecipeParserUtil.ParsedWebRecipe result) {
        extractRecipeFromVideoDescription(description, result, "en");
    }

    static void extractRecipeFromVideoDescription(
            String description, WebRecipeParserUtil.ParsedWebRecipe result, String preferredLanguage) {
        if (description == null || description.trim().isEmpty() || result == null) {
            return;
        }
        if (ExtractionAccuracyUtil.hasPinnedCommentCue(description)) {
            result.hasPinnedCommentCue = true;
        }
        String cleanedDesc = VideoSignalExtractor.stripSponsorAndAffiliateBlocks(description);
        String prefLang = (preferredLanguage == null || preferredLanguage.trim().isEmpty())
                ? "en" : preferredLanguage.trim().toLowerCase(Locale.ROOT);
        cleanedDesc = VideoSignalExtractor.deduplicateBilingualDescription(cleanedDesc, prefLang);
        if (cleanedDesc.trim().isEmpty()) {
            cleanedDesc = description;
        }
        VideoSignalExtractor.CulinarySignals culinary =
                VideoSignalExtractor.extractCulinarySignals(cleanedDesc, result.sourceUrl);
        if (result.yieldText.isEmpty()) result.yieldText = culinary.yieldText;
        if (result.cookware.isEmpty()) result.cookware = culinary.cookware;
        if (result.dietaryTags.isEmpty()) result.dietaryTags = culinary.dietaryTags;
        if (result.occasionHint.isEmpty()) result.occasionHint = culinary.occasionHint;
        if (result.budgetNote.isEmpty()) result.budgetNote = culinary.budgetNote;
        if (result.whistleNote.isEmpty()) result.whistleNote = culinary.whistleNote;
        if (result.flameNote.isEmpty()) result.flameNote = culinary.flameNote;
        if (result.detectedTemp.isEmpty()) result.detectedTemp = culinary.detectedTemp;
        if (result.cookTimeMinutes == 0 && culinary.detectedCookMinutes > 0) {
            result.cookTimeMinutes = culinary.detectedCookMinutes;
        }
        if (result.linkedBlogUrl.isEmpty()) result.linkedBlogUrl = culinary.linkedBlogUrl;
        if (result.companionLinks.isEmpty()) result.companionLinks = culinary.companionLinks;
        result.isVerticalVideo = result.isVerticalVideo || culinary.isVerticalVideo;

        String normalized = cleanedDesc.replace("\r\n", "\n").replace('\r', '\n');
        normalized = splitInlineSectionHeaders(normalized);
        String[] lines = normalized.split("\n");

        StringBuilder ingredientsSb = new StringBuilder();
        StringBuilder instructionsSb = new StringBuilder();
        StringBuilder notesSb = new StringBuilder();
        int mode = MODE_GENERAL;
        int[] stepCounter = {1};

        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i].trim();
            if (rawLine.isEmpty()) continue;

            String numericLine = ExtractionAccuracyUtil.normalizeIndicDigits(rawLine);
            if (result.servings == 0) {
                int parsedServings = extractServingsHint(numericLine);
                if (parsedServings > 0) result.servings = parsedServings;
            }
            extractTimeHints(numericLine, result);

            boolean[] hadTimestamp = {false};
            String[] timeMark = {""};
            String line = stripTimestamps(rawLine, hadTimestamp, timeMark).trim();
            if (line.isEmpty() || isSocialPromoLine(line)
                    || ExtractionAccuracyUtil.isBoilerplateLine(line)) continue;
            if (mode != MODE_INSTRUCTIONS && isMetadataOnlyLine(line)) continue;
            line = ExtractionAccuracyUtil.stripInlineHashtags(line);

            HeaderMatch header = parseSectionHeader(line);
            if (header != null) {
                mode = header.mode;
                if (!header.inline.isEmpty()) {
                    if (mode == MODE_CHAPTERS) {
                        mode = processChapterTitle(header.inline, timeMark[0], ingredientsSb,
                                instructionsSb, notesSb, stepCounter);
                    } else {
                        processInlineForMode(mode, header.inline, ingredientsSb,
                                instructionsSb, notesSb, stepCounter);
                    }
                }
                continue;
            }

            if (isStopSectionHeader(line)) {
                mode = MODE_GENERAL;
                appendLine(notesSb, line);
                continue;
            }

            SubsectionMatch subsection = parseSubsection(line, mode);
            if (subsection != null && subsection.qualified) {
                mode = applySubsection(subsection, mode, lines, i, ingredientsSb,
                        instructionsSb, notesSb, stepCounter);
                continue;
            }
            // "Salt: 1 tsp" is an ingredient, not a sub-section.
            if (mode != MODE_INSTRUCTIONS && isIngredientWithQuantityAfterColon(line)) {
                mode = MODE_INGREDIENTS;
                appendIngredients(ingredientsSb, line);
                continue;
            }
            if (subsection != null) {
                mode = applySubsection(subsection, mode, lines, i, ingredientsSb,
                        instructionsSb, notesSb, stepCounter);
                continue;
            }

            if (hadTimestamp[0] || mode == MODE_CHAPTERS) {
                mode = processChapterTitle(line, timeMark[0], ingredientsSb, instructionsSb,
                        notesSb, stepCounter);
                continue;
            }

            if (mode == MODE_INGREDIENTS) {
                if (isNumberedStep(line) || isImperativeStep(line)) {
                    mode = MODE_INSTRUCTIONS;
                    appendInstructionSteps(instructionsSb, stepCounter, line);
                } else if (!isQuantityFirst(line) && !isBulletLine(line)
                        && wordCount(line) > 18 && line.endsWith(".")) {
                    mode = MODE_GENERAL;
                    appendLine(notesSb, line);
                } else {
                    appendIngredients(ingredientsSb, line);
                }
            } else if (mode == MODE_INSTRUCTIONS) {
                if (isProseNoteLine(line)) {
                    mode = MODE_GENERAL;
                    appendLine(notesSb, line);
                } else {
                    appendInstructionSteps(instructionsSb, stepCounter, line);
                }
            } else if (mode == MODE_NOTES) {
                appendLine(notesSb, line);
            } else if (isQuantityFirst(line) || isBulletIngredient(line)
                    || isIngredientPhrase(line)) {
                mode = MODE_INGREDIENTS;
                appendIngredients(ingredientsSb, line);
            } else if (isNumberedStep(line) || isImperativeStep(line)) {
                mode = MODE_INSTRUCTIONS;
                appendInstructionSteps(instructionsSb, stepCounter, line);
            } else {
                appendLine(notesSb, line);
            }
        }
        mergeExtracted(result, ingredientsSb.toString(), instructionsSb.toString(), notesSb);

        // Extract macros (shorthand, ranges, % splits, localized labels, micronutrients)
        // from the description instead of discarding calorie lines.
        VideoSignalExtractor.MacroSignals macros = VideoSignalExtractor.extractMacrosFromText(
                cleanedDesc, result.servings, "creator_description");
        if (macros.hasAnyMacro()) {
            if (result.calories.isEmpty()) result.calories = macros.calories;
            if (result.protein.isEmpty()) result.protein = macros.protein;
            if (result.carbs.isEmpty()) result.carbs = macros.carbs;
            if (result.fats.isEmpty()) result.fats = macros.fats;
            if (result.fiber.isEmpty()) result.fiber = macros.fiber;
            if (result.sugar.isEmpty()) result.sugar = macros.sugar;
            if (result.sodium.isEmpty()) result.sodium = macros.sodium;
            if (result.saturatedFat.isEmpty()) result.saturatedFat = macros.saturatedFat;
            if (result.servingWeightGrams.isEmpty()) result.servingWeightGrams = macros.servingWeightGrams;
            if (result.nutritionSource.isEmpty()) result.nutritionSource = macros.nutritionSource;
            if (result.nutritionSnippet.isEmpty()) result.nutritionSnippet = macros.sourceSnippet;
            result.calorieSanityPassed = macros.passesCalorieSanity;
            if (!macros.originalRangeNote.isEmpty() && !result.notes.contains(macros.originalRangeNote)) {
                result.notes = result.notes.isEmpty()
                        ? macros.originalRangeNote
                        : result.notes + "\n" + macros.originalRangeNote;
            }
        }
    }

    private static void mergeExtracted(WebRecipeParserUtil.ParsedWebRecipe result, String ingredients,
                                       String instructions, StringBuilder notesSb) {
        if (!ingredients.isEmpty()) {
            if (result.ingredients.isEmpty()) {
                result.ingredients = ingredients;
            } else if (!result.ingredients.contains(ingredients)) {
                appendLine(notesSb, "Ingredients:\n" + ingredients);
            }
        }
        if (!instructions.isEmpty()) {
            if (result.instructions.isEmpty()) {
                result.instructions = instructions;
            } else if (!result.instructions.contains(instructions)) {
                appendLine(notesSb, "Instructions:\n" + instructions);
            }
        }
        if (notesSb.length() > 0) {
            String notes = notesSb.toString();
            if (result.notes.isEmpty()) {
                result.notes = notes;
            } else if (!result.notes.contains(notes)) {
                result.notes = result.notes + "\n" + notes;
            }
        }
        result.hasRichDetails = !result.ingredients.isEmpty()
                || !result.instructions.isEmpty()
                || result.prepTimeMinutes > 0
                || result.cookTimeMinutes > 0;
    }

    private static void processInlineForMode(int mode, String inline,
                                             StringBuilder ingredientsSb,
                                             StringBuilder instructionsSb,
                                             StringBuilder notesSb, int[] stepCounter) {
        if (mode == MODE_INGREDIENTS) {
            appendIngredients(ingredientsSb, inline);
        } else if (mode == MODE_INSTRUCTIONS) {
            appendInstructionSteps(instructionsSb, stepCounter, inline);
        } else {
            appendLine(notesSb, inline);
        }
    }

    private static int applySubsection(SubsectionMatch subsection, int currentMode,
                                       String[] lines, int index,
                                       StringBuilder ingredientsSb,
                                       StringBuilder instructionsSb,
                                       StringBuilder notesSb, int[] stepCounter) {
        int target = subsectionTargetMode(subsection, currentMode, lines, index);
        if (target == MODE_INGREDIENTS) {
            appendLine(ingredientsSb, subsection.title);
            if (!subsection.inline.isEmpty()) appendIngredients(ingredientsSb, subsection.inline);
            return MODE_INGREDIENTS;
        }
        if (target == MODE_INSTRUCTIONS) {
            appendLine(instructionsSb, subsection.title);
            if (!subsection.inline.isEmpty()) {
                appendInstructionSteps(instructionsSb, stepCounter, subsection.inline);
            }
            return MODE_INSTRUCTIONS;
        }
        appendLine(notesSb, subsection.inline.isEmpty()
                ? subsection.title : subsection.title + " " + subsection.inline);
        return MODE_GENERAL;
    }

    private static int subsectionTargetMode(SubsectionMatch subsection, int currentMode,
                                            String[] lines, int index) {
        if (!subsection.inline.isEmpty()) {
            if (isQuantityFirst(subsection.inline)) return MODE_INGREDIENTS;
            if (isNumberedStep(subsection.inline) || isImperativeStep(subsection.inline)) {
                return MODE_INSTRUCTIONS;
            }
        }
        if (currentMode == MODE_INGREDIENTS || currentMode == MODE_INSTRUCTIONS) {
            return currentMode;
        }
        String next = nextMeaningfulLine(lines, index);
        if (!next.isEmpty()) {
            if (isQuantityFirst(next) || isBulletIngredient(next)) return MODE_INGREDIENTS;
            if (isNumberedStep(next) || isImperativeStep(next)) return MODE_INSTRUCTIONS;
        }
        String titleKey = normalizeHeaderKey(subsection.title);
        if (titleKey.contains("serving") || titleKey.contains("assembly")
                || titleKey.contains("plating") || titleKey.contains("परोस")) {
            return MODE_INSTRUCTIONS;
        }
        if (hasSubsectionWord(titleKey) || titleKey.startsWith("for ")
                || titleKey.endsWith("ke liye") || titleKey.endsWith("के लिए")) {
            return MODE_INGREDIENTS;
        }
        return MODE_GENERAL;
    }

    private static String nextMeaningfulLine(String[] lines, int index) {
        for (int i = index + 1; i < lines.length; i++) {
            String candidate = lines[i].trim();
            if (candidate.isEmpty()) continue;
            boolean[] ignored = {false};
            candidate = stripTimestamps(candidate, ignored).trim();
            if (candidate.isEmpty() || isSocialPromoLine(candidate)) continue;
            if (parseSectionHeader(candidate) != null) return "";
            if (parseSubsection(candidate, MODE_GENERAL) != null) continue;
            return candidate;
        }
        return "";
    }

    /**
     * Handles one timestamp/chapter line with the timestamp already stripped.
     * Chapter titles that name a cooking action become steps, quantity-first
     * titles become ingredients, section titles switch mode, and anything
     * else (Intro, Taste test, ...) is preserved in notes.
     */
    private static int processChapterTitle(String title, String timeMark,
                                           StringBuilder ingredientsSb,
                                           StringBuilder instructionsSb,
                                           StringBuilder notesSb, int[] stepCounter) {
        HeaderMatch header = parseSectionHeader(title);
        if (header != null) {
            if (!header.inline.isEmpty()) {
                processInlineForMode(header.mode, header.inline, ingredientsSb,
                        instructionsSb, notesSb, stepCounter);
            }
            return header.mode;
        }
        String key = normalizeHeaderKey(title);
        if (key.contains("ingredient") || key.contains("samagri")
                || key.contains("सामग्री")) {
            return MODE_INGREDIENTS;
        }
        if (key.equals("method") || key.equals("instructions") || key.equals("vidhi")
                || key.contains("banane ki vidhi") || key.contains("बनाने की विधि")) {
            return MODE_INSTRUCTIONS;
        }
        if (isQuantityFirst(title)) {
            appendIngredients(ingredientsSb, title);
            return MODE_INGREDIENTS;
        }
        if (ExtractionAccuracyUtil.isNonCookingChapter(title)) {
            appendLine(notesSb, timeMark.isEmpty() ? title : "[" + timeMark + "] " + title);
            return MODE_CHAPTERS;
        }
        if (isNumberedStep(title) || isImperativeStep(title) || hasChapterActionWord(key)) {
            appendInstructionSteps(instructionsSb, stepCounter, title, timeMark);
            return MODE_INSTRUCTIONS;
        }
        appendLine(notesSb, timeMark.isEmpty() ? title : "[" + timeMark + "] " + title);
        return MODE_CHAPTERS;
    }

    private static boolean hasChapterActionWord(String key) {
        for (String word : key.split(" ")) {
            if (CHAPTER_ACTION_WORDS.contains(word)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Header recognition
    // ------------------------------------------------------------------

    private static HeaderMatch parseSectionHeader(String line) {
        String cleaned = stripDecorations(line);
        if (cleaned.isEmpty()) return null;
        int mode = headerModeForKey(normalizeHeaderKey(cleaned));
        if (mode >= 0) {
            HeaderMatch match = new HeaderMatch();
            match.mode = mode;
            return match;
        }
        int colon = cleaned.indexOf(':');
        if (colon > 0) {
            mode = headerModeForKey(normalizeHeaderKey(cleaned.substring(0, colon)));
            if (mode >= 0) {
                HeaderMatch match = new HeaderMatch();
                match.mode = mode;
                match.inline = cleaned.substring(colon + 1).trim();
                return match;
            }
        }
        int dash = indexOfDashSeparator(cleaned);
        if (dash > 0) {
            mode = headerModeForKey(normalizeHeaderKey(cleaned.substring(0, dash)));
            if (mode >= 0) {
                HeaderMatch match = new HeaderMatch();
                match.mode = mode;
                match.inline = cleaned.substring(dash + 3).trim();
                return match;
            }
        }
        String lower = cleaned.toLowerCase(Locale.ROOT);
        HeaderMatch phraseMatch = matchHeaderPhrase(lower, cleaned, INGREDIENT_HEADERS,
                MODE_INGREDIENTS);
        if (phraseMatch != null && isQuantityFirst(phraseMatch.inline)) return phraseMatch;
        phraseMatch = matchHeaderPhrase(lower, cleaned, INSTRUCTION_HEADERS,
                MODE_INSTRUCTIONS);
        if (phraseMatch != null && (isNumberedStep(phraseMatch.inline)
                || isImperativeStep(phraseMatch.inline))) {
            return phraseMatch;
        }
        return null;
    }

    private static HeaderMatch matchHeaderPhrase(String lower, String cleaned,
                                                 Set<String> headers, int mode) {
        String best = null;
        for (String header : headers) {
            if (lower.startsWith(header + " ")
                    && (best == null || header.length() > best.length())) {
                best = header;
            }
        }
        if (best == null || best.length() >= cleaned.length()) return null;
        String inline = stripLeadingSeparators(cleaned.substring(best.length()).trim());
        if (inline.isEmpty()) return null;
        HeaderMatch match = new HeaderMatch();
        match.mode = mode;
        match.inline = inline;
        return match;
    }

    private static int headerModeForKey(String key) {
        if (key.isEmpty()) return -1;
        if (INGREDIENT_HEADERS.contains(key)) return MODE_INGREDIENTS;
        if (INSTRUCTION_HEADERS.contains(key)) return MODE_INSTRUCTIONS;
        if (NOTES_HEADERS.contains(key)) return MODE_NOTES;
        if (CHAPTER_HEADERS.contains(key)) return MODE_CHAPTERS;
        return -1;
    }

    private static boolean isStopSectionHeader(String line) {
        return RecipeDescriptionExtractor.isStopSectionHeader(normalizeHeaderKey(line));
    }

    private static boolean isSocialPromoLine(String line) {
        return RecipeDescriptionExtractor.isSocialPromoLine(line);
    }

    private static boolean isMetadataOnlyLine(String line) {
        return RecipeDescriptionExtractor.isMetadataOnlyLine(line, wordCount(line), containsDigit(line));
    }

    /**
     * Splits a section header that appears mid-line, as in single-line
     * captions: "... Ingredients: flour, salt Method: mix well".
     */
    private static String splitInlineSectionHeaders(String text) {
        return RecipeDescriptionExtractor.splitInlineSectionHeaders(
                text, candidate -> headerModeForKey(normalizeHeaderKey(candidate)));
    }

    // ------------------------------------------------------------------
    // Sub-section headers
    // ------------------------------------------------------------------

    private static SubsectionMatch parseSubsection(String line, int mode) {
        String cleaned = stripDecorations(line);
        if (cleaned.isEmpty() || isQuantityFirst(cleaned) || isNumberedStep(cleaned)) {
            return null;
        }
        String title;
        String inline = "";
        boolean explicit;
        int colon = cleaned.indexOf(':');
        int dash = indexOfDashSeparator(cleaned);
        if (colon > 0) {
            title = cleaned.substring(0, colon).trim();
            inline = cleaned.substring(colon + 1).trim();
            explicit = true;
        } else if (dash > 0) {
            title = cleaned.substring(0, dash).trim();
            inline = cleaned.substring(dash + 3).trim();
            explicit = true;
        } else {
            title = cleaned;
            String trimmed = line.trim();
            explicit = trimmed.startsWith("[") || trimmed.startsWith("**")
                    || isAllCapsTitle(cleaned);
        }
        if (!explicit) return null;
        if (title.isEmpty() || title.length() > 48 || wordCount(title) > 6
                || title.contains(".") || containsDigit(title)) {
            return null;
        }
        String key = normalizeHeaderKey(title);
        if (key.isEmpty() || headerModeForKey(key) >= 0) return null;
        boolean qualified = key.startsWith("for ") || key.equals("for")
                || key.endsWith("ke liye") || key.endsWith("के लिए")
                || hasSubsectionWord(key)
                || key.contains("ingredients") || key.contains("samagri")
                || key.contains("सामग्री");
        boolean generic = (mode == MODE_INGREDIENTS || mode == MODE_INSTRUCTIONS)
                && inline.isEmpty() && !isImperativeStep(title);
        if (!qualified && !generic) return null;
        SubsectionMatch match = new SubsectionMatch();
        match.title = stripDecorations(title) + ":";
        match.inline = inline;
        match.qualified = qualified;
        return match;
    }

    private static boolean hasSubsectionWord(String key) {
        for (String word : key.split(" ")) {
            if (SUBSECTION_WORDS.contains(word)) return true;
        }
        return false;
    }

    private static boolean isAllCapsTitle(String text) {
        return RecipeDescriptionExtractor.isAllCapsTitle(text, wordCount(text));
    }

    private static boolean isIngredientWithQuantityAfterColon(String line) {
        int colon = line.indexOf(':');
        if (colon <= 0) return false;
        String prefix = line.substring(0, colon).trim();
        String rest = line.substring(colon + 1).trim();
        return wordCount(prefix) <= 4 && !containsDigit(prefix) && isQuantityFirst(rest);
    }

    // ------------------------------------------------------------------
    // Ingredients
    // ------------------------------------------------------------------

    private static void appendIngredients(StringBuilder sb, String text) {
        if (text == null) return;
        for (String chunk : splitOutsideParens(text, ";•|")) {
            for (String piece : splitOnDashBeforeQuantity(chunk)) {
                appendIngredientChunk(sb, piece);
            }
        }
    }

    private static void appendIngredientChunk(StringBuilder sb, String chunk) {
        List<String> items = new ArrayList<>();
        for (String rawSegment : splitOutsideParens(chunk, ",")) {
            String segment = stripConjunctionPrefix(cleanBulletPrefix(rawSegment));
            if (segment.isEmpty()) continue;
            if (items.isEmpty() || startsNewIngredient(segment)) {
                items.add(segment);
            } else {
                int last = items.size() - 1;
                items.set(last, items.get(last) + ", " + segment);
            }
        }
        // "flour, salt and turmeric" -> the final "and" joins two list items.
        if (items.size() > 1) {
            List<String> andParts = splitOnConjunction(items.get(items.size() - 1));
            if (andParts.size() == 2) {
                items.remove(items.size() - 1);
                items.addAll(andParts);
            }
        }
        for (String item : items) {
            String cleaned = stripTrailingPeriod(stripListNumbering(item));
            if (!cleaned.isEmpty()) appendLine(sb, cleaned);
        }
    }

    private static boolean startsNewIngredient(String segment) {
        if (isQuantityFirst(segment)) return true;
        if (INGREDIENT_DESCRIPTORS.contains(firstWordLower(segment))) return false;
        String lower = segment.toLowerCase(Locale.ROOT);
        if (lower.startsWith("to taste") || lower.startsWith("as needed")
                || lower.startsWith("as required") || lower.startsWith("for garnish")
                || lower.startsWith("for serving") || lower.startsWith("or more")) {
            return false;
        }
        // A short noun phrase is a plain list item ("flour, salt, turmeric");
        // a longer segment is a descriptor of the previous item.
        return wordCount(segment) <= 5 && !isImperativeStep(segment);
    }

    private static List<String> splitOnDashBeforeQuantity(String chunk) {
        List<String> parts = new ArrayList<>();
        String remaining = chunk;
        while (true) {
            int dash = indexOfDashSeparator(remaining);
            if (dash <= 0) break;
            String after = remaining.substring(dash + 3).trim();
            if (!isQuantityFirst(after)) break;
            parts.add(remaining.substring(0, dash));
            remaining = after;
        }
        parts.add(remaining);
        return parts;
    }

    private static List<String> splitOnConjunction(String text) {
        String[] conjunctions = {" and ", " aur ", " और "};
        for (String conjunction : conjunctions) {
            int idx = text.toLowerCase(Locale.ROOT).indexOf(conjunction);
            if (idx > 0) {
                String left = text.substring(0, idx).trim();
                String right = text.substring(idx + conjunction.length()).trim();
                if (wordCount(left) <= 4 && wordCount(right) <= 4
                        && !INGREDIENT_DESCRIPTORS.contains(firstWordLower(right))) {
                    List<String> parts = new ArrayList<>();
                    parts.add(left);
                    parts.add(right);
                    return parts;
                }
            }
        }
        List<String> single = new ArrayList<>();
        single.add(text);
        return single;
    }

    private static boolean isBulletLine(String line) {
        return RecipeDescriptionExtractor.isBulletLine(line);
    }

    private static boolean isBulletIngredient(String line) {
        if (!isBulletLine(line)) return false;
        String cleaned = cleanBulletPrefix(line);
        return isQuantityFirst(cleaned)
                || (wordCount(cleaned) <= 6 && !cleaned.endsWith(".")
                && !isImperativeStep(cleaned));
    }

    private static boolean isIngredientPhrase(String line) {
        String lower = cleanBulletPrefix(line).toLowerCase(Locale.ROOT);
        if (wordCount(lower) > 6 || isImperativeStep(lower)) return false;
        return lower.endsWith("to taste") || lower.endsWith("as needed")
                || lower.endsWith("as required") || lower.endsWith("for frying")
                || lower.endsWith("for garnish") || lower.endsWith("for serving");
    }

    // ------------------------------------------------------------------
    // Instructions
    // ------------------------------------------------------------------

    private static void appendInstructionSteps(StringBuilder sb, int[] stepCounter,
                                               String text) {
        if (text == null) return;
        for (String chunk : splitOutsideParens(text, ";|")) {
            for (String numbered : splitNumberedSteps(chunk)) {
                for (String sentence : splitStepSentences(numbered)) {
                    appendCommaSeparatedSteps(sb, stepCounter, sentence);
                }
            }
        }
    }

    /**
     * Same as above, but the first step produced keeps the video time mark
     * it came from, e.g. "3. [02:20] Add rice and stir well", so imported
     * chapters stay traceable to the moment in the video. Later steps split
     * from the same chapter line share that moment and are not re-marked.
     */
    private static void appendInstructionSteps(StringBuilder sb, int[] stepCounter,
                                               String text, String timeMark) {
        if (timeMark == null || timeMark.isEmpty()) {
            appendInstructionSteps(sb, stepCounter, text);
            return;
        }
        int start = sb.length();
        appendInstructionSteps(sb, stepCounter, text);
        if (sb.length() <= start) return;
        int dot = sb.indexOf(". ", start);
        if (dot >= 0) {
            sb.insert(dot + 2, "[" + timeMark + "] ");
        }
    }

    private static void appendCommaSeparatedSteps(StringBuilder sb, int[] stepCounter,
                                                  String sentence) {
        String current = "";
        for (String rawSegment : splitOutsideParens(sentence, ",")) {
            String segment = rawSegment.trim();
            if (segment.isEmpty()) continue;
            if (current.isEmpty()) {
                current = segment;
                continue;
            }
            String stripped = stripStepConjunction(segment);
            if (isImperativeStep(stripped) && !isIntroductoryPhrase(current)) {
                appendInstructionStep(sb, stepCounter, current);
                current = capitalizeFirst(stripped);
            } else {
                current = current + ", " + segment;
            }
        }
        if (!current.isEmpty()) appendInstructionStep(sb, stepCounter, current);
    }

    private static boolean isIntroductoryPhrase(String text) {
        String first = firstWordLower(text);
        return first.equals("in") || first.equals("on") || first.equals("over")
                || first.equals("once") || first.equals("when") || first.equals("after")
                || first.equals("before") || first.equals("while") || first.equals("for");
    }

    private static List<String> splitStepSentences(String text) {
        List<String> parts = new ArrayList<>();
        String remaining = text.trim();
        while (true) {
            int splitAt = -1;
            for (int i = 0; i + 1 < remaining.length(); i++) {
                char c = remaining.charAt(i);
                if ((c == '.' || c == '।') && remaining.charAt(i + 1) == ' ') {
                    String next = remaining.substring(i + 2).trim();
                    if (isNumberedStep(next) || isImperativeStep(next)) {
                        splitAt = i;
                        break;
                    }
                }
            }
            if (splitAt < 0) break;
            parts.add(remaining.substring(0, splitAt + 1));
            remaining = remaining.substring(splitAt + 2).trim();
        }
        if (!remaining.isEmpty()) parts.add(remaining);
        return parts;
    }

    private static List<String> splitNumberedSteps(String text) {
        List<String> parts = new ArrayList<>();
        String remaining = text.trim();
        while (true) {
            int splitAt = findInlineStepMarker(remaining);
            if (splitAt < 0) break;
            parts.add(remaining.substring(0, splitAt).trim());
            remaining = remaining.substring(splitAt).trim();
        }
        if (!remaining.isEmpty()) parts.add(remaining);
        return parts;
    }

    private static int findInlineStepMarker(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (int i = 1; i < text.length(); i++) {
            if (text.charAt(i - 1) != ' ') continue;
            if (lower.startsWith("step ", i) || text.startsWith("चरण ", i)) {
                int pos = i + (lower.startsWith("step ", i) ? 5 : 4);
                int digitStart = pos;
                while (pos < text.length() && isDigitChar(text.charAt(pos))) pos++;
                if (pos > digitStart && pos < text.length()
                        && ":.)-".indexOf(text.charAt(pos)) >= 0) {
                    return i;
                }
                continue;
            }
            if (isDigitChar(text.charAt(i))) {
                int pos = i;
                while (pos < text.length() && isDigitChar(text.charAt(pos))) pos++;
                if (pos - i <= 2 && pos + 1 < text.length()
                        && (text.charAt(pos) == '.' || text.charAt(pos) == ')')
                        && text.charAt(pos + 1) == ' ') {
                    String next = text.substring(pos + 2).trim();
                    if (isImperativeStep(next)) return i;
                }
            }
        }
        return -1;
    }

    private static void appendInstructionStep(StringBuilder sb, int[] stepCounter,
                                              String rawStep) {
        String cleaned = capitalizeFirst(stripStepPrefix(cleanBulletPrefix(rawStep)));
        if (cleaned.isEmpty()) return;
        if (sb.length() > 0) sb.append('\n');
        sb.append(stepCounter[0]++).append(". ").append(cleaned);
    }

    private static String stripStepPrefix(String text) {
        String cleaned = text.trim();
        String lower = cleaned.toLowerCase(Locale.ROOT);
        int pos = -1;
        if (lower.startsWith("step ")) pos = 5;
        else if (cleaned.startsWith("चरण ")) pos = 4;
        if (pos > 0) {
            int digitStart = pos;
            while (pos < cleaned.length() && isDigitChar(cleaned.charAt(pos))) pos++;
            if (pos > digitStart) {
                while (pos < cleaned.length()
                        && ":.)- ".indexOf(cleaned.charAt(pos)) >= 0) pos++;
                return cleaned.substring(pos).trim();
            }
        }
        return stripListNumbering(cleaned);
    }

    static String stripListNumbering(String text) {
        String cleaned = text.trim();
        int digitEnd = 0;
        while (digitEnd < cleaned.length() && isDigitChar(cleaned.charAt(digitEnd))) {
            digitEnd++;
        }
        if (digitEnd > 0 && digitEnd < cleaned.length()
                && (cleaned.charAt(digitEnd) == '.' || cleaned.charAt(digitEnd) == ')')
                && (digitEnd + 1 >= cleaned.length()
                || cleaned.charAt(digitEnd + 1) == ' ')) {
            return cleaned.substring(digitEnd + 1).trim();
        }
        return cleaned;
    }

    private static boolean isNumberedStep(String text) {
        String cleaned = cleanBulletPrefix(text);
        String lower = cleaned.toLowerCase(Locale.ROOT);
        if (lower.startsWith("step ") || cleaned.startsWith("चरण ")) {
            return containsDigit(cleaned.substring(0, Math.min(cleaned.length(), 12)));
        }
        int digitEnd = 0;
        while (digitEnd < cleaned.length() && isDigitChar(cleaned.charAt(digitEnd))) {
            digitEnd++;
        }
        return digitEnd > 0 && digitEnd <= 2 && digitEnd < cleaned.length()
                && (cleaned.charAt(digitEnd) == '.' || cleaned.charAt(digitEnd) == ')')
                && !isQuantityFirst(cleaned.substring(digitEnd + 1).trim());
    }

    private static boolean isImperativeStep(String text) {
        String cleaned = stripStepConjunction(cleanBulletPrefix(text));
        if (COOKING_VERBS.contains(firstWordLower(cleaned))) return true;
        // Hindi/Hinglish steps are verb-final: "tel garam karein",
        // "घी गरम करें", "pyaaz dalein".
        return VERB_FINAL_WORDS.contains(lastWordLower(cleaned));
    }

    private static String lastWordLower(String text) {
        String cleaned = text.trim();
        int start = cleaned.length();
        while (start > 0 && !Character.isWhitespace(cleaned.charAt(start - 1))) {
            start--;
        }
        return firstWordLower(cleaned.substring(start));
    }

    /**
     * A long prose sentence after the steps (storage advice, serving
     * commentary) is a note, not another step.
     */
    private static boolean isProseNoteLine(String line) {
        if (wordCount(line) < 9 || !line.endsWith(".")
                || isNumberedStep(line) || isImperativeStep(line)
                || isIntroductoryPhrase(line)) {
            return false;
        }
        for (String segment : splitOutsideParens(line, ",")) {
            if (isImperativeStep(stripStepConjunction(segment.trim()))) return false;
        }
        return true;
    }

    private static String stripStepConjunction(String text) {
        String cleaned = text.trim();
        String[] conjunctions = {"and ", "then ", "aur ", "phir ", "और ", "फिर "};
        String lower = cleaned.toLowerCase(Locale.ROOT);
        for (String conjunction : conjunctions) {
            if (lower.startsWith(conjunction)) {
                return cleaned.substring(conjunction.length()).trim();
            }
        }
        return cleaned;
    }

    private static String stripConjunctionPrefix(String text) {
        return stripStepConjunction(text);
    }

    // ------------------------------------------------------------------
    // Quantity-first detection
    // ------------------------------------------------------------------

    static boolean isQuantityFirst(String text) {
        if (text == null) return false;
        String s = cleanBulletPrefix(text).trim();
        String lower = s.toLowerCase(Locale.ROOT);
        String[] approxPrefixes = {"approx. ", "approx ", "about ", "around ",
                "lagbhag ", "लगभग "};
        for (String prefix : approxPrefixes) {
            if (lower.startsWith(prefix)) {
                s = s.substring(prefix.length()).trim();
                lower = s.toLowerCase(Locale.ROOT);
                break;
            }
        }
        if (s.isEmpty()) return false;
        char first = s.charAt(0);
        if ("½¼¾⅓⅔⅛".indexOf(first) >= 0) return wordCount(s) >= 2;

        String firstWord = firstWordLower(s);
        if (QUANTITY_WORDS.contains(firstWord)) {
            String rest = s.substring(firstWord.length()).trim();
            if (rest.isEmpty()) return false;
            String secondWord = firstWordLower(rest);
            if (NOT_INGREDIENT_AFTER_QUANTITY.contains(secondWord)) return false;
            return QUANTITY_UNITS.contains(secondWord) || wordCount(s) <= 8;
        }
        if (!isDigitChar(first)) return false;

        int pos = 0;
        long value = 0;
        while (pos < s.length() && isDigitChar(s.charAt(pos))) {
            value = value * 10 + digitValue(s.charAt(pos));
            pos++;
        }
        // Attached unit: "200g paneer", "500ml milk".
        if (pos < s.length() && Character.isLetter(s.charAt(pos))) {
            int unitEnd = pos;
            while (unitEnd < s.length() && Character.isLetter(s.charAt(unitEnd))) unitEnd++;
            String unit = s.substring(pos, unitEnd).toLowerCase(Locale.ROOT);
            return QUANTITY_UNITS.contains(unit) && unitEnd < s.length();
        }
        // Decimal, fraction or range: "1.5 cups", "1/2 cup", "2-3 chillies".
        if (pos + 1 < s.length()
                && (s.charAt(pos) == '.' || s.charAt(pos) == '/' || s.charAt(pos) == '-')
                && isDigitChar(s.charAt(pos + 1))) {
            pos++;
            while (pos < s.length() && isDigitChar(s.charAt(pos))) pos++;
            if (pos < s.length() && Character.isLetter(s.charAt(pos))) {
                int unitEnd = pos;
                while (unitEnd < s.length() && Character.isLetter(s.charAt(unitEnd))) unitEnd++;
                String unit = s.substring(pos, unitEnd).toLowerCase(Locale.ROOT);
                return QUANTITY_UNITS.contains(unit) && unitEnd < s.length();
            }
        } else if (pos < s.length() && (s.charAt(pos) == '.' || s.charAt(pos) == ')')) {
            return false; // list numbering, not a quantity
        }
        if (pos < s.length() && "½¼¾⅓⅔⅛".indexOf(s.charAt(pos)) >= 0) pos++;

        String rest = s.substring(pos).trim();
        if (rest.isEmpty()) return false;
        String restFirst = firstWordLower(rest);
        if (restFirst.contains("/")) { // mixed fraction: "1 1/2 cups"
            rest = rest.substring(restFirst.length()).trim();
            if (rest.isEmpty()) return false;
            restFirst = firstWordLower(rest);
        }
        if (NOT_INGREDIENT_AFTER_QUANTITY.contains(restFirst)) return false;
        if (value >= 1000 && !QUANTITY_UNITS.contains(restFirst)) return false;
        return QUANTITY_UNITS.contains(restFirst) || wordCount(s) <= 8;
    }

    private static boolean isDigitChar(char c) {
        return Character.isDigit(c);
    }

    private static int digitValue(char c) {
        int value = Character.getNumericValue(c);
        return value < 0 ? 0 : value;
    }

    private static boolean containsDigit(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (isDigitChar(text.charAt(i))) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Timestamps
    // ------------------------------------------------------------------

    /**
     * Strips leading/trailing/bracketed timestamps such as "[00:00]",
     * "01:23 -", "(1:02:03)" or "Intro 00:00".
     */
    private static String stripTimestamps(String line, boolean[] hadTimestamp) {
        return stripTimestamps(line, hadTimestamp, new String[]{""});
    }

    private static String stripTimestamps(String line, boolean[] hadTimestamp,
                                          String[] timeMark) {
        String result = line.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < result.length(); i++) {
            char c = result.charAt(i);
            if (c == '[' || c == '(') {
                int close = result.indexOf(c == '[' ? ']' : ')', i);
                if (close > i && isTimestampToken(result.substring(i + 1, close).trim())) {
                    hadTimestamp[0] = true;
                    if (timeMark[0].isEmpty()) {
                        timeMark[0] = result.substring(i + 1, close).trim();
                    }
                    i = close;
                    continue;
                }
            }
            sb.append(c);
        }
        result = sb.toString().trim();

        int leadingEnd = timestampPrefixEnd(result);
        if (leadingEnd > 0) {
            hadTimestamp[0] = true;
            if (timeMark[0].isEmpty()) timeMark[0] = result.substring(0, leadingEnd);
            result = stripLeadingSeparators(result.substring(leadingEnd).trim());
        }
        int lastSpace = result.lastIndexOf(' ');
        if (lastSpace > 0) {
            String tail = result.substring(lastSpace + 1).trim();
            if (isTimestampToken(tail)) {
                hadTimestamp[0] = true;
                if (timeMark[0].isEmpty()) timeMark[0] = tail;
                result = stripTrailingSeparators(result.substring(0, lastSpace).trim());
            }
        }
        return result;
    }

    private static int timestampPrefixEnd(String text) {
        int pos = 0;
        int firstDigits = 0;
        while (pos < text.length() && isDigitChar(text.charAt(pos))) {
            pos++;
            firstDigits++;
        }
        if (firstDigits == 0 || firstDigits > 2 || pos >= text.length()
                || text.charAt(pos) != ':') {
            return -1;
        }
        return scanTimestampTail(text, pos);
    }

    private static boolean isTimestampToken(String token) {
        int pos = 0;
        int firstDigits = 0;
        while (pos < token.length() && isDigitChar(token.charAt(pos))) {
            pos++;
            firstDigits++;
        }
        if (firstDigits == 0 || firstDigits > 2 || pos >= token.length()
                || token.charAt(pos) != ':') {
            return false;
        }
        return scanTimestampTail(token, pos) == token.length();
    }

    /** Scans ":ss" or ":mm:ss" starting at the colon; returns end index or -1. */
    private static int scanTimestampTail(String text, int colonPos) {
        int pos = colonPos + 1;
        int digits = 0;
        int value = 0;
        while (pos < text.length() && isDigitChar(text.charAt(pos))) {
            value = value * 10 + digitValue(text.charAt(pos));
            pos++;
            digits++;
        }
        if (digits != 2 || value > 59) return -1;
        if (pos < text.length() && text.charAt(pos) == ':') {
            return scanTimestampTail(text, pos);
        }
        return pos;
    }

    // ------------------------------------------------------------------
    // Small text helpers
    // ------------------------------------------------------------------

    private static List<String> splitOutsideParens(String text, String delimiters) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(' || c == '[' || c == '{') depth++;
            else if (c == ')' || c == ']' || c == '}') depth = Math.max(0, depth - 1);
            if (depth == 0 && delimiters.indexOf(c) >= 0) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    private static int indexOfDashSeparator(String text) {
        String[] separators = {" - ", " – ", " — "};
        int best = -1;
        for (String separator : separators) {
            int idx = text.indexOf(separator);
            if (idx > 0 && (best < 0 || idx < best)) best = idx;
        }
        return best;
    }

    private static String normalizeHeaderKey(String text) {
        if (text == null) return "";
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        boolean lastWasSpace = true;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == '(' || c == '[') {
                depth++;
                continue;
            }
            if (c == ')' || c == ']') {
                depth = Math.max(0, depth - 1);
                continue;
            }
            if (depth > 0) continue;
            boolean keep = Character.isLetterOrDigit(c)
                    || (c >= '\u0900' && c <= '\u097F');
            if (keep) {
                sb.append(c);
                lastWasSpace = false;
            } else if (!lastWasSpace) {
                sb.append(' ');
                lastWasSpace = true;
            }
        }
        return sb.toString().trim();
    }

    private static String stripDecorations(String text) {
        String result = text.trim();
        int start = 0;
        while (start < result.length()) {
            char c = result.charAt(start);
            if (Character.isLetterOrDigit(c) || (c >= '\u0900' && c <= '\u097F')
                    || "½¼¾⅓⅔⅛".indexOf(c) >= 0) {
                break;
            }
            start++;
        }
        int end = result.length();
        while (end > start) {
            char c = result.charAt(end - 1);
            if (Character.isLetterOrDigit(c) || (c >= '\u0900' && c <= '\u097F')
                    || c == ':' || c == '.' || c == ')') {
                break;
            }
            end--;
        }
        return result.substring(start, end).trim();
    }

    private static String stripLeadingSeparators(String text) {
        int start = 0;
        while (start < text.length() && ":|-–— ".indexOf(text.charAt(start)) >= 0) start++;
        return text.substring(start).trim();
    }

    private static String stripTrailingSeparators(String text) {
        int end = text.length();
        while (end > 0 && "|-–— ".indexOf(text.charAt(end - 1)) >= 0) end--;
        return text.substring(0, end).trim();
    }

    private static String stripTrailingPeriod(String text) {
        String result = text.trim();
        if (result.endsWith(".") && !result.endsWith("..")) {
            result = result.substring(0, result.length() - 1).trim();
        }
        return result;
    }

    private static String capitalizeFirst(String text) {
        if (text.isEmpty()) return text;
        char first = text.charAt(0);
        if (first >= 'a' && first <= 'z') {
            return Character.toUpperCase(first) + text.substring(1);
        }
        return text;
    }

    private static int wordCount(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return 0;
        int count = 1;
        for (int i = 1; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))
                    && !Character.isWhitespace(trimmed.charAt(i - 1))) {
                count++;
            }
        }
        return count;
    }

    private static String firstWordLower(String text) {
        String cleaned = text.trim();
        int end = 0;
        while (end < cleaned.length() && !Character.isWhitespace(cleaned.charAt(end))) end++;
        String word = cleaned.substring(0, end).toLowerCase(Locale.ROOT);
        int start = 0;
        while (start < word.length()
                && !Character.isLetterOrDigit(word.charAt(start))
                && !isDevanagariWordChar(word.charAt(start))) {
            start++;
        }
        int wordEnd = word.length();
        while (wordEnd > start
                && !Character.isLetterOrDigit(word.charAt(wordEnd - 1))
                && !isDevanagariWordChar(word.charAt(wordEnd - 1))
                && word.charAt(wordEnd - 1) != '/') {
            wordEnd--;
        }
        return word.substring(start, wordEnd);
    }

    private static boolean isDevanagariWordChar(char c) {
        return c >= '\u0900' && c <= '\u097F' && c != '\u0964' && c != '\u0965';
    }

    private static String cleanBulletPrefix(String s) {
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '-' || c == '*' || c == '•' || c == '▪' || c == '◦'
                    || c == '>' || c == '✓' || c == '✔'
                    || Character.isWhitespace(c)) {
                i++;
            } else {
                break;
            }
        }
        return s.substring(i).trim();
    }

    private static void appendLine(StringBuilder sb, String line) {
        if (line == null || line.isEmpty()) return;
        if (sb.length() > 0) sb.append('\n');
        sb.append(line);
    }

    static int extractServingsHint(String line) {
        if (line == null || line.isEmpty()) return 0;
        String lower = line.toLowerCase(Locale.ROOT);
        if (!lower.contains("serv")) return 0;

        int searchFrom = 0;
        while (searchFrom < lower.length()) {
            int servesIdx = lower.indexOf("serves", searchFrom);
            if (servesIdx < 0) break;
            boolean leftBoundary = servesIdx == 0 || !Character.isLetterOrDigit(lower.charAt(servesIdx - 1));
            int after = servesIdx + 6;
            boolean rightBoundary = after >= lower.length() || !Character.isLetterOrDigit(lower.charAt(after));
            if (leftBoundary && rightBoundary) {
                int pos = after;
                while (pos < lower.length() && Character.isWhitespace(lower.charAt(pos))) pos++;
                if (pos < lower.length() && lower.charAt(pos) == ':') {
                    pos++;
                    while (pos < lower.length() && Character.isWhitespace(lower.charAt(pos))) pos++;
                }
                int digitStart = pos;
                while (pos < lower.length() && Character.isDigit(lower.charAt(pos))) pos++;
                if (pos > digitStart) {
                    int parsed = Math.min(50, Math.max(0, safeParseInt(lower.substring(digitStart, pos))));
                    if (parsed > 0) return parsed;
                }
            }
            searchFrom = after;
        }

        int srvSearchFrom = 0;
        while (srvSearchFrom < lower.length()) {
            int srvIdx = lower.indexOf("serving", srvSearchFrom);
            if (srvIdx < 0) break;
            int afterWord = srvIdx + 7;
            if (afterWord < lower.length() && lower.charAt(afterWord) == 's') {
                afterWord++;
            }
            boolean rightBoundary = afterWord >= lower.length() || !Character.isLetterOrDigit(lower.charAt(afterWord));
            if (rightBoundary && srvIdx > 0 && Character.isWhitespace(lower.charAt(srvIdx - 1))) {
                int pos = srvIdx - 1;
                while (pos >= 0 && Character.isWhitespace(lower.charAt(pos))) pos--;
                int digitEnd = pos + 1;
                while (pos >= 0 && Character.isDigit(lower.charAt(pos))) pos--;
                int digitStart = pos + 1;
                if (digitEnd > digitStart && (digitStart == 0 || !Character.isLetterOrDigit(lower.charAt(digitStart - 1)))) {
                    int parsed = Math.min(50, Math.max(0, safeParseInt(lower.substring(digitStart, digitEnd))));
                    if (parsed > 0) return parsed;
                }
            }
            srvSearchFrom = afterWord;
        }
        return 0;
    }


    static void extractTimeHints(String line, WebRecipeParserUtil.ParsedWebRecipe result) {
        if (line == null || line.isEmpty() || result == null) return;
        String lower = line.toLowerCase(Locale.ROOT);
        if (result.prepTimeMinutes == 0 && lower.contains("prep")) {
            int mins = extractMinutesAfterKeyword(lower, "prep");
            if (mins > 0) result.prepTimeMinutes = mins;
        }
        if (result.cookTimeMinutes == 0 && lower.contains("cook")) {
            int mins = extractMinutesAfterKeyword(lower, "cook");
            if (mins > 0) result.cookTimeMinutes = mins;
        }
    }

    private static int extractMinutesAfterKeyword(String lower, String keyword) {
        int idx = lower.indexOf(keyword);
        while (idx >= 0) {
            boolean leftOk = idx == 0 || !Character.isLetterOrDigit(lower.charAt(idx - 1));
            int pos = idx + keyword.length();
            if (leftOk) {
                int scanLimit = Math.min(lower.length(), pos + 18);
                while (pos < scanLimit && !Character.isDigit(lower.charAt(pos))) {
                    if (lower.charAt(pos) == '\n') break;
                    pos++;
                }
                int digitStart = pos;
                while (pos < lower.length() && Character.isDigit(lower.charAt(pos))) pos++;
                if (pos > digitStart) {
                    int val = safeParseInt(lower.substring(digitStart, pos));
                    while (pos < lower.length() && Character.isWhitespace(lower.charAt(pos))) pos++;
                    String tail = lower.substring(pos, Math.min(lower.length(), pos + 8));
                    if (tail.startsWith("h")) {
                        return Math.min(600, val * 60);
                    }
                    if (tail.startsWith("m")) {
                        return Math.min(600, val);
                    }
                }
            }
            idx = lower.indexOf(keyword, idx + keyword.length());
        }
        return 0;
    }


}
