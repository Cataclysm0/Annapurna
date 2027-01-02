// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Package-private helper extracted from {@link WebRecipeParserUtil} for
 * Schema.org JSON-LD recipe extraction, ISO-8601 duration parsing, and
 * linear-time HTML meta/title/JSON property scanning.
 */
final class SchemaOrgRecipeExtractor {

    private static final Pattern ISO_DURATION_PATTERN = Pattern.compile(
            "P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?",
            Pattern.CASE_INSENSITIVE
    );

    private SchemaOrgRecipeExtractor() {
    }

    static JSONObject findRecipeNode(String rawJson) {
        return JsonLdRecipeExtractor.findRecipeNode(rawJson);
    }

    static void populateFromJsonLd(JSONObject obj, WebRecipeParserUtil.ParsedWebRecipe result) {
        result.name = WebRecipeParserUtil.cleanImportedTitle(WebRecipeParserUtil.cleanHtmlText(obj.optString("name", "")));
        String author = extractAuthor(obj.opt("author"));
        if (ExtractionAccuracyUtil.isUsableAuthor(author)) result.chef = author;

        String rawCat = extractFirstString(obj.opt("recipeCategory"));
        String cuisine = extractFirstString(obj.opt("recipeCuisine"));
        String keywords = extractFirstString(obj.opt("keywords"));
        String catHint = (rawCat + " " + cuisine + " " + keywords + " " + result.name).trim();
        result.category = WebRecipeParserUtil.mapWebCategoryToAppCategory(catHint);

        result.prepTimeMinutes = parseIsoDurationMinutes(obj.optString("prepTime", ""));
        result.cookTimeMinutes = parseIsoDurationMinutes(obj.optString("cookTime", ""));
        if (result.cookTimeMinutes == 0) {
            int totalMins = parseIsoDurationMinutes(obj.optString("totalTime", ""));
            if (totalMins > result.prepTimeMinutes) {
                result.cookTimeMinutes = totalMins - result.prepTimeMinutes;
            }
        }
        String yieldRaw = ExtractionAccuracyUtil.normalizeIndicDigits(extractFirstString(obj.opt("recipeYield")));
        result.servings = ExtractionAccuracyUtil.parseServingCount(yieldRaw);
        if (!yieldRaw.isEmpty()) result.yieldText = yieldRaw;
        result.thumbnailUrl = ExtractionAccuracyUtil.pickBestJsonLdImageUrl(obj.opt("image"));

        StringBuilder ingSb = new StringBuilder();
        Object rawIng = obj.has("recipeIngredient") ? obj.opt("recipeIngredient") : obj.opt("ingredients");
        if (rawIng instanceof JSONArray) {
            JSONArray ingArray = (JSONArray) rawIng;
            for (int i = 0; i < ingArray.length(); i++) {
                String item = ExtractionAccuracyUtil.normalizeIndicDigits(
                        WebRecipeParserUtil.cleanHtmlText(ingArray.optString(i, "")));
                if (!item.isEmpty()) {
                    if (ingSb.length() > 0) ingSb.append('\n');
                    ingSb.append(item);
                }
            }
        } else if (rawIng instanceof String) {
            String block = ExtractionAccuracyUtil.normalizeIndicDigits(
                    WebRecipeParserUtil.cleanHtmlTextPreservingNewlines((String) rawIng));
            ingSb.append(block.trim());
        }
        result.ingredients = ingSb.toString();

        result.dietaryTags = ExtractionAccuracyUtil.collectDietaryTags(obj, result.ingredients);
        result.instructions = extractInstructions(obj.opt("recipeInstructions"));

        JSONObject nutrition = obj.optJSONObject("nutrition");
        if (nutrition != null) {
            String rawServing = nutrition.optString("servingSize", "");
            result.isPer100gNutrition = ExtractionAccuracyUtil.isPer100gUnit(rawServing);
            result.calories = ExtractionAccuracyUtil.normalizeNutritionValue("calories", nutrition.optString("calories", ""));
            result.protein = ExtractionAccuracyUtil.normalizeNutritionValue("protein", nutrition.optString("proteinContent", ""));
            result.carbs = ExtractionAccuracyUtil.normalizeNutritionValue("carbs", nutrition.optString("carbohydrateContent", ""));
            result.fats = ExtractionAccuracyUtil.normalizeNutritionValue("fats", nutrition.optString("fatContent", ""));
            result.fiber = ExtractionAccuracyUtil.normalizeNutritionValue("fiber", nutrition.optString("fiberContent", ""));
            result.sugar = ExtractionAccuracyUtil.normalizeNutritionValue("sugar", nutrition.optString("sugarContent", ""));
            result.sodium = ExtractionAccuracyUtil.normalizeNutritionValue("sodium", nutrition.optString("sodiumContent", ""));
            result.saturatedFat = ExtractionAccuracyUtil.normalizeNutritionValue("saturatedFat", nutrition.optString("saturatedFatContent", ""));
            result.servingWeightGrams = ExtractionAccuracyUtil.normalizeNutritionValue("servingSize", rawServing);
            boolean hasAnyNutrition = !result.calories.isEmpty() || !result.protein.isEmpty()
                    || !result.carbs.isEmpty() || !result.fats.isEmpty()
                    || !result.fiber.isEmpty() || !result.sodium.isEmpty();
            if (hasAnyNutrition) {
                result.nutritionSource = result.isPer100gNutrition ? "json_ld_per_100g" : "json_ld";
            }
        }

        result.hasRichDetails = !result.ingredients.isEmpty()
                || !result.instructions.isEmpty()
                || result.prepTimeMinutes > 0
                || result.cookTimeMinutes > 0;
    }

    static String extractAuthor(Object authorObj) {
        if (authorObj instanceof String) {
            return WebRecipeParserUtil.cleanHtmlText((String) authorObj);
        }
        if (authorObj instanceof JSONObject) {
            return WebRecipeParserUtil.cleanHtmlText(((JSONObject) authorObj).optString("name", ""));
        }
        if (authorObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) authorObj;
            if (arr.length() > 0) {
                return extractAuthor(arr.opt(0));
            }
        }
        return "";
    }

    static String extractFirstString(Object val) {
        if (val instanceof String) {
            return WebRecipeParserUtil.cleanHtmlText((String) val);
        }
        if (val instanceof Number) {
            return String.valueOf(val);
        }
        if (val instanceof JSONArray && ((JSONArray) val).length() > 0) {
            return WebRecipeParserUtil.cleanHtmlText(((JSONArray) val).optString(0, ""));
        }
        return "";
    }

    static String extractInstructions(Object instrObj) {
        StringBuilder sb = new StringBuilder();
        int[] stepIndex = {1};
        appendInstructionsNode(instrObj, sb, stepIndex);
        return sb.toString().trim();
    }

    static void appendInstructionsNode(Object instrObj, StringBuilder sb, int[] stepIndex) {
        if (instrObj == null) return;
        if (instrObj instanceof String) {
            String raw = ExtractionAccuracyUtil.normalizeIndicDigits(
                    WebRecipeParserUtil.cleanHtmlTextPreservingNewlines((String) instrObj));
            for (String line : raw.split("\n")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("http://") || t.startsWith("https://")) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(stepIndex[0]++).append(". ").append(WebRecipeParserUtil.stripListNumberingPublic(t));
            }
            return;
        }
        if (instrObj instanceof JSONObject) {
            JSONObject stepObj = (JSONObject) instrObj;
            if (stepObj.has("itemListElement")) {
                String sectionName = WebRecipeParserUtil.cleanHtmlText(stepObj.optString("name", ""));
                if (!sectionName.isEmpty()) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(sectionName).append(':');
                }
                appendInstructionsNode(stepObj.opt("itemListElement"), sb, stepIndex);
            } else {
                String text = WebRecipeParserUtil.cleanHtmlText(stepObj.optString("text", ""));
                if (text.isEmpty()) text = WebRecipeParserUtil.cleanHtmlText(stepObj.optString("name", ""));
                text = ExtractionAccuracyUtil.normalizeIndicDigits(text);
                if (!text.isEmpty() && !text.startsWith("http://") && !text.startsWith("https://")) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(stepIndex[0]++).append(". ").append(text);
                }
            }
            return;
        }
        if (instrObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) instrObj;
            for (int i = 0; i < arr.length(); i++) {
                appendInstructionsNode(arr.opt(i), sb, stepIndex);
            }
        }
    }

    static int parseIsoDurationMinutes(String isoDuration) {
        if (isoDuration == null || isoDuration.trim().isEmpty()) return 0;
        String norm = ExtractionAccuracyUtil.normalizeIndicDigits(isoDuration.trim());
        Matcher m = ISO_DURATION_PATTERN.matcher(norm);
        if (!m.matches()) return 0;
        int days = m.group(1) != null ? safeParseInt(m.group(1)) : 0;
        int hours = m.group(2) != null ? safeParseInt(m.group(2)) : 0;
        int mins = m.group(3) != null ? safeParseInt(m.group(3)) : 0;
        int secs = m.group(4) != null ? safeParseInt(m.group(4)) : 0;
        int total = days * 1440 + hours * 60 + mins + (secs >= 30 ? 1 : 0);
        return Math.max(0, total);
    }

    private static int safeParseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String extractJsonStringProperty(String html, String quotedKey) {
        int keyIdx = html.indexOf(quotedKey);
        while (keyIdx >= 0) {
            int pos = keyIdx + quotedKey.length();
            while (pos < html.length() && Character.isWhitespace(html.charAt(pos))) pos++;
            if (pos < html.length() && html.charAt(pos) == ':') {
                pos++;
                while (pos < html.length() && Character.isWhitespace(html.charAt(pos))) pos++;
                if (pos < html.length() && html.charAt(pos) == '"') {
                    int endQuote = findJsonStringEnd(html, pos + 1);
                    if (endQuote > pos) {
                        return unescapeJsonString(html.substring(pos + 1, endQuote));
                    }
                }
            }
            keyIdx = html.indexOf(quotedKey, keyIdx + quotedKey.length());
        }
        return "";
    }

    static String unescapeJsonString(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                char next = raw.charAt(++i);
                switch (next) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 < raw.length()) {
                            try {
                                int code = Integer.parseInt(raw.substring(i + 1, i + 5), 16);
                                sb.append((char) code);
                                i += 4;
                            } catch (NumberFormatException ignored) {
                                sb.append("\\u");
                            }
                        } else {
                            sb.append("\\u");
                        }
                        break;
                    default:
                        sb.append(next);
                        break;
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String unescapeLiteralNewlines(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.replace("\\n", "\n");
    }

    private static int findJsonStringEnd(String s, int fromIdx) {
        boolean escaped = false;
        int limit = Math.min(s.length(), fromIdx + 20_000);
        for (int i = fromIdx; i < limit; i++) {
            char c = s.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return i;
            }
        }
        return -1;
    }

    static String extractMetaContent(String html, String lowerHtml, String attrKey, String attrValue) {
        return extractTagAttributeContent(html, lowerHtml, "<meta", attrKey, attrValue);
    }

    static String extractTagAttributeContent(String html, String lowerHtml, String tagPrefix, String attrKey, String attrValue) {
        int searchFrom = 0;
        while (searchFrom < lowerHtml.length()) {
            int tagStart = lowerHtml.indexOf(tagPrefix, searchFrom);
            if (tagStart < 0) break;
            int tagEnd = findTagCloseIndex(html, tagStart + tagPrefix.length());
            if (tagEnd < 0) break;
            searchFrom = tagEnd + 1;

            String tag = html.substring(tagStart, tagEnd + 1);
            String lowerTag = lowerHtml.substring(tagStart, tagEnd + 1);
            String val = extractHtmlAttribute(tag, lowerTag, attrKey);
            if (attrValue.equalsIgnoreCase(val)) {
                String content = extractHtmlAttribute(tag, lowerTag, "content");
                if (!content.isEmpty()) {
                    return content;
                }
            }
        }
        return "";
    }

    static String extractTitleTagText(String html, String lowerHtml) {
        String openPrefix = "<title";
        String closePrefix = "</title";
        int searchFrom = 0;
        while (searchFrom < lowerHtml.length()) {
            int start = lowerHtml.indexOf(openPrefix, searchFrom);
            if (start < 0) break;
            int afterName = start + openPrefix.length();
            if (afterName >= lowerHtml.length()) break;
            char boundary = lowerHtml.charAt(afterName);
            if (boundary != '>' && !Character.isWhitespace(boundary)) {
                searchFrom = afterName;
                continue;
            }
            int tagEnd = findTagCloseIndex(html, afterName);
            if (tagEnd < 0) break;
            int closeStart = lowerHtml.indexOf(closePrefix, tagEnd + 1);
            if (closeStart < 0) break;
            return html.substring(tagEnd + 1, closeStart);
        }
        return "";
    }

    static int findTagCloseIndex(String html, int fromIndex) {
        char activeQuote = 0;
        for (int i = fromIndex; i < html.length(); i++) {
            char c = html.charAt(i);
            if (activeQuote != 0) {
                if (c == activeQuote) activeQuote = 0;
            } else {
                if (c == '"' || c == '\'') {
                    activeQuote = c;
                } else if (c == '>') {
                    return i;
                }
            }
        }
        return -1;
    }

    static String extractHtmlAttribute(String tag, String lowerTag, String attrName) {
        int searchFrom = 0;
        while (searchFrom < lowerTag.length()) {
            int idx = lowerTag.indexOf(attrName, searchFrom);
            if (idx < 0) return "";
            if (idx > 0 && Character.isLetterOrDigit(lowerTag.charAt(idx - 1))) {
                searchFrom = idx + attrName.length();
                continue;
            }
            int pos = idx + attrName.length();
            while (pos < lowerTag.length() && Character.isWhitespace(lowerTag.charAt(pos))) pos++;
            if (pos >= lowerTag.length() || lowerTag.charAt(pos) != '=') {
                searchFrom = pos;
                continue;
            }
            pos++;
            while (pos < lowerTag.length() && Character.isWhitespace(lowerTag.charAt(pos))) pos++;
            if (pos >= tag.length()) return "";

            char quote = tag.charAt(pos);
            if (quote == '"' || quote == '\'') {
                int end = tag.indexOf(quote, pos + 1);
                return end > pos ? tag.substring(pos + 1, end) : "";
            } else {
                int end = pos;
                while (end < tag.length() && !Character.isWhitespace(tag.charAt(end)) && tag.charAt(end) != '>') {
                    end++;
                }
                return tag.substring(pos, end);
            }
        }
        return "";
    }
}
