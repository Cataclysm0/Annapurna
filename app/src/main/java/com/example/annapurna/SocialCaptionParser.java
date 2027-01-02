// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Package-private helper extracted from {@link WebRecipeParserUtil} for
 * parsing YouTube, Instagram, and generic social oEmbed/HTML pages, cleaning
 * YouTube titles, and sanitizing Instagram captions and hashtags.
 */
final class SocialCaptionParser {

    private static final int MAX_HTML_LENGTH = 2_000_000;
    private static final int MAX_INSTAGRAM_TITLE_LENGTH = 70;

    private static final String YOUTUBE_TITLE_LANGUAGES =
            "hindi|english|urdu|bengali|bangla|tamil|telugu|kannada|malayalam|marathi"
                    + "|gujarati|punjabi|odia|oriya|assamese|hinglish";

    private static final Pattern YOUTUBE_TITLE_BRACKET_TAG = Pattern.compile(
            "^(.*?)[\\s\\-\\u2013\\u2014|\\u2022\\u00b7:]*[\\(\\[]([^\\(\\)\\[\\]]+)[\\)\\]][.!]*$");
    private static final Pattern YOUTUBE_TITLE_SEPARATOR_SEGMENT = Pattern.compile(
            "^(.*?)\\s*[-\\u2013\\u2014\\u2022\\u00b7:]\\s*([^-\\u2013\\u2014\\u2022\\u00b7:|]+)$");
    private static final Pattern YOUTUBE_TITLE_BARE_EPISODE = Pattern.compile(
            "(?i)^(.*?)[\\s\\-\\u2013\\u2014|\\u2022\\u00b7:]+(?:ep\\.?|episode|part)\\s*#?\\s*\\d+$");
    private static final Pattern YOUTUBE_TITLE_BARE_TAG = Pattern.compile(
            "(?i)^(.*?)\\s+(?:full video|official video|full recipe|in (?:"
                    + YOUTUBE_TITLE_LANGUAGES + "))$");
    private static final Pattern YOUTUBE_TITLE_EPISODE_SEGMENT = Pattern.compile(
            "(?:ep|episode|part) ?#?\\d+");
    private static final Pattern YOUTUBE_TITLE_LANGUAGE_SEGMENT = Pattern.compile(
            "(?:recipe in |in )?(?:" + YOUTUBE_TITLE_LANGUAGES + ")(?: recipe| subtitles)?"
                    + "|with (?:" + YOUTUBE_TITLE_LANGUAGES + ") subtitles");

    private SocialCaptionParser() {
    }

    static WebRecipeParserUtil.ParsedWebRecipe parseYouTubeOEmbedJson(String json, String videoId) {
        WebRecipeParserUtil.ParsedWebRecipe result = new WebRecipeParserUtil.ParsedWebRecipe();
        if (videoId != null && !videoId.isEmpty()) {
            String fallbackThumb = LinkParserUtil.getYouTubeThumbnailUrl(videoId);
            if (fallbackThumb != null) {
                result.thumbnailUrl = fallbackThumb;
            }
        }
        if (json == null || json.trim().isEmpty()) {
            result.needsManualEntry = true;
            return result;
        }
        try {
            JSONObject obj = new JSONObject(json);
            String title = HtmlTextSanitizer.cleanHtmlText(obj.optString("title", ""));
            String author = HtmlTextSanitizer.cleanHtmlText(obj.optString("author_name", ""));
            String thumb = HtmlTextSanitizer.cleanHtmlText(obj.optString("thumbnail_url", ""));

            if (!title.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(title)) {
                result.name = HtmlTextSanitizer.cleanImportedTitle(cleanYouTubeTitle(title, author));
            }
            if (!author.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(author)) {
                result.chef = author;
            }
            if (!thumb.isEmpty()) {
                result.thumbnailUrl = thumb;
            }
            if (result.category.isEmpty() && !result.name.isEmpty()) {
                result.category = WebRecipeParserUtil.mapWebCategoryToAppCategory(result.name);
            }
        } catch (JSONException | RuntimeException ignored) {
            result.importBlocked = HtmlTextSanitizer.isBlockedOrLoginWallHtml(json.toLowerCase(Locale.ROOT));
        }
        result.needsManualEntry = result.name.isEmpty();
        return result;
    }

    static WebRecipeParserUtil.ParsedWebRecipe parseSocialOEmbedJson(String json) {
        WebRecipeParserUtil.ParsedWebRecipe result = new WebRecipeParserUtil.ParsedWebRecipe();
        if (json == null || json.trim().isEmpty()) {
            result.needsManualEntry = true;
            return result;
        }
        try {
            JSONObject obj = new JSONObject(json);
            String author = HtmlTextSanitizer.cleanHtmlText(obj.optString("author_name", ""));
            if (!author.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(author)) {
                result.chef = author;
            }
            String thumb = HtmlTextSanitizer.cleanHtmlText(obj.optString("thumbnail_url", ""));
            if (!thumb.isEmpty()) {
                result.thumbnailUrl = thumb;
            }
            String caption = HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(obj.optString("title", ""));
            if (caption.isEmpty()) {
                caption = extractOEmbedHtmlText(obj.optString("html", ""));
            }
            if (!caption.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(HtmlTextSanitizer.cleanHtmlText(caption))) {
                WebRecipeParserUtil.extractRecipeFromVideoDescription(caption, result);
                if (result.name.isEmpty()) {
                    String firstLine = HtmlTextSanitizer.cleanImportedTitle(firstMeaningfulLine(caption));
                    if (!firstLine.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(firstLine)) {
                        result.name = firstLine.length() > MAX_INSTAGRAM_TITLE_LENGTH
                                ? firstLine.substring(0, MAX_INSTAGRAM_TITLE_LENGTH).trim()
                                : firstLine;
                    }
                }
            }
            if (result.category.isEmpty() && !result.name.isEmpty()) {
                result.category = WebRecipeParserUtil.mapWebCategoryToAppCategory(result.name);
            }
        } catch (JSONException | RuntimeException ignored) {
            result.importBlocked = HtmlTextSanitizer.isBlockedOrLoginWallHtml(json.toLowerCase(Locale.ROOT));
        }
        result.name = result.name.replaceAll("(?i)[ ]+(by|via)[ ]+@[A-Za-z][A-Za-z0-9_.]*", "").replaceAll("(?<![^ ])@[A-Za-z][A-Za-z0-9_.]*", "").trim(); HtmlTextSanitizer.sanitizeNoiseFields(result);
        result.needsManualEntry = result.name.isEmpty();
        return result;
    }

    /** Post text from an oEmbed embed snippet (X puts it in the first {@code <p>}). */
    private static String extractOEmbedHtmlText(String html) {
        if (html == null || html.isEmpty()) return "";
        String lower = html.toLowerCase(Locale.ROOT);
        int pStart = lower.indexOf("<p");
        if (pStart >= 0) {
            int tagEnd = html.indexOf('>', pStart);
            int pEnd = lower.indexOf("</p>", tagEnd);
            if (tagEnd >= 0 && pEnd > tagEnd) {
                return HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(html.substring(tagEnd + 1, pEnd));
            }
        }
        return "";
    }

    static WebRecipeParserUtil.ParsedWebRecipe parseYouTubeHtml(
            String html, String videoId, String sourceUrl, String preferredLanguage) {
        WebRecipeParserUtil.ParsedWebRecipe result = new WebRecipeParserUtil.ParsedWebRecipe();
        if (sourceUrl != null && !sourceUrl.isEmpty()) result.sourceUrl = sourceUrl;
        if (videoId != null && !videoId.isEmpty()) {
            String fallbackThumb = LinkParserUtil.getYouTubeThumbnailUrl(videoId);
            if (fallbackThumb != null) {
                result.thumbnailUrl = fallbackThumb;
            }
        }
        if (html == null || html.trim().isEmpty()) {
            result.needsManualEntry = true;
            return result;
        }

        String boundedHtml = html.length() > MAX_HTML_LENGTH ? html.substring(0, MAX_HTML_LENGTH) : html;
        String lowerHtml = boundedHtml.toLowerCase(Locale.ROOT);
        result.importBlocked = HtmlTextSanitizer.isBlockedOrLoginWallHtml(lowerHtml);

        String ogTitle = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:title");
        if (ogTitle.isEmpty()) {
            ogTitle = SchemaOrgRecipeExtractor.extractTitleTagText(boundedHtml, lowerHtml);
        }
        String rawTitle = HtmlTextSanitizer.cleanHtmlText(ogTitle);

        String ogImage = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:image");
        if (!ogImage.isEmpty()) {
            result.thumbnailUrl = HtmlTextSanitizer.cleanHtmlText(ogImage);
        }

        String authorName = SchemaOrgRecipeExtractor.extractTagAttributeContent(
                boundedHtml, lowerHtml, "<link", "itemprop", "name");
        if (authorName.isEmpty()) {
            authorName = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "itemprop", "name");
        }
        if (authorName.isEmpty()) {
            authorName = SchemaOrgRecipeExtractor.extractJsonStringProperty(boundedHtml, "\"ownerChannelName\"");
        }
        if (authorName.isEmpty()) {
            authorName = SchemaOrgRecipeExtractor.extractJsonStringProperty(boundedHtml, "\"author\"");
        }
        if (!authorName.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(HtmlTextSanitizer.cleanHtmlText(authorName))) {
            result.chef = HtmlTextSanitizer.cleanHtmlText(authorName);
        }

        String cleanedTitle = HtmlTextSanitizer.cleanImportedTitle(cleanYouTubeTitle(rawTitle, result.chef));
        if (!cleanedTitle.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(cleanedTitle)) {
            result.name = cleanedTitle;
        }

        String description = SchemaOrgRecipeExtractor.extractJsonStringProperty(boundedHtml, "\"shortDescription\"");
        if (description.isEmpty()) {
            description = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:description");
        }
        if (description.isEmpty()) {
            description = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "name", "description");
        }
        if (!description.isEmpty() && !HtmlTextSanitizer.isNoiseTitle(HtmlTextSanitizer.cleanHtmlText(description))) {
            WebRecipeParserUtil.extractRecipeFromVideoDescription(
                    HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(description), result, preferredLanguage);
        }

        // Fallback: mine pinned creator comment when description omits ingredients or steps.
        if (result.ingredients.isEmpty() || result.instructions.isEmpty()) {
            String pinned = VideoSignalExtractor.extractYouTubePinnedCommentText(boundedHtml);
            if (!pinned.isEmpty()) {
                WebRecipeParserUtil.extractRecipeFromVideoDescription(pinned, result, preferredLanguage);
            }
        }

        // Extract YouTube chapters & intro skip timestamp + caption tracks
        List<VideoSignalExtractor.ChapterMarker> chapters =
                VideoSignalExtractor.extractYouTubeChapters(boundedHtml);
        if (!chapters.isEmpty()) {
            result.chapterMarkers = chapters;
            result.introSkipSeconds = VideoSignalExtractor.detectIntroSkipSeconds(chapters);
        }
        String capLang = (preferredLanguage == null || preferredLanguage.trim().isEmpty())
                ? "en" : preferredLanguage.trim().toLowerCase(Locale.ROOT);
        result.captionTracks = VideoSignalExtractor.extractYouTubeCaptionTracks(boundedHtml, capLang);
        if (videoId != null && !videoId.isEmpty()) {
            String bestThumb = "https://img.youtube.com/vi/" + videoId + "/hqdefault.jpg";
            if (result.thumbnailUrl.isEmpty()) {
                result.thumbnailUrl = bestThumb;
            }
        }

        result.name = result.name.replaceAll("(?i)[ ]+(by|via)[ ]+@[A-Za-z][A-Za-z0-9_.]*", "").replaceAll("(?<![^ ])@[A-Za-z][A-Za-z0-9_.]*", "").trim(); HtmlTextSanitizer.sanitizeNoiseFields(result);
        if (!result.name.isEmpty()) result.importBlocked = false;
        result.needsManualEntry = result.name.isEmpty();
        if (result.category.isEmpty() && (!result.name.isEmpty() || !result.notes.isEmpty())) {
            result.category = WebRecipeParserUtil.mapWebCategoryToAppCategory(result.name + " " + result.notes);
            result.categoryGuessed = true;
        }
        return result;
    }

    static String cleanYouTubeTitle(String title, String channelName) {
        if (title == null) return "";
        String channel = channelName == null ? "" : channelName.trim();
        String cleaned = stripDanglingYouTubeTitleSeparators(title.trim());
        for (int i = 0; i < 10 && !cleaned.isEmpty(); i++) {
            if (isYouTubeTitleSuffixSegment(cleaned, channel)) {
                return "";
            }
            String next = stripOneYouTubeTitleSuffix(cleaned, channel);
            if (next.equals(cleaned)) break;
            cleaned = stripDanglingYouTubeTitleSeparators(next);
        }
        return cleaned;
    }

    private static String stripOneYouTubeTitleSuffix(String title, String channel) {
        Matcher bracket = YOUTUBE_TITLE_BRACKET_TAG.matcher(title);
        if (bracket.matches() && isYouTubeTitleSuffixSegment(bracket.group(2), channel)) {
            return bracket.group(1).trim();
        }

        int pipe = title.lastIndexOf('|');
        if (pipe > 0) {
            String head = title.substring(0, pipe).trim();
            String tail = title.substring(pipe + 1).trim();
            if (!head.isEmpty() && (isYouTubeTitleSuffixSegment(tail, channel)
                    || isShortYouTubePipeAttribution(tail))) {
                return head;
            }
        }

        Matcher segment = YOUTUBE_TITLE_SEPARATOR_SEGMENT.matcher(title);
        if (segment.matches() && !segment.group(1).trim().isEmpty()
                && isYouTubeTitleSuffixSegment(segment.group(2), channel)) {
            return segment.group(1).trim();
        }

        Matcher episode = YOUTUBE_TITLE_BARE_EPISODE.matcher(title);
        if (episode.matches() && !episode.group(1).trim().isEmpty()) {
            return episode.group(1).trim();
        }

        Matcher bareTag = YOUTUBE_TITLE_BARE_TAG.matcher(title);
        if (bareTag.matches() && !bareTag.group(1).trim().isEmpty()) {
            return bareTag.group(1).trim();
        }

        return title;
    }

    private static boolean isYouTubeTitleSuffixSegment(String segment, String channel) {
        String normalized = normalizeYouTubeTitleSegment(segment);
        if (normalized.isEmpty() || normalized.equals("youtube")) {
            return true;
        }
        String normalizedChannel = normalizeYouTubeTitleSegment(channel);
        if (!normalizedChannel.isEmpty()) {
            if (normalized.equals(normalizedChannel)) {
                return true;
            }
            if (normalized.startsWith(normalizedChannel + " ")) {
                String rest = normalized.substring(normalizedChannel.length() + 1);
                if (rest.equals("recipes") || rest.equals("recipe") || rest.equals("kitchen")
                        || rest.equals("cooking") || rest.equals("official")
                        || rest.equals("channel") || rest.equals("food") || rest.equals("foods")) {
                    return true;
                }
            }
        }
        switch (normalized) {
            case "full video":
            case "official video":
            case "full recipe":
            case "full recipe video":
            case "recipe video":
            case "video recipe":
            case "cooking video":
            case "official recipe":
            case "with subtitles":
            case "subtitles":
            case "hd":
            case "full hd":
            case "4k":
                return true;
            default:
                break;
        }
        return YOUTUBE_TITLE_EPISODE_SEGMENT.matcher(normalized).matches()
                || YOUTUBE_TITLE_LANGUAGE_SEGMENT.matcher(normalized).matches();
    }

    private static boolean isShortYouTubePipeAttribution(String tail) {
        String normalized = normalizeYouTubeTitleSegment(tail);
        if (normalized.isEmpty()) return true;
        for (int i = 0; i < normalized.length(); i++) {
            if (Character.isDigit(normalized.charAt(i))) return false;
        }
        String[] words = normalized.split(" ");
        if (words.length > 4) return false;
        for (String word : words) {
            switch (word) {
                case "style":
                case "homemade":
                case "authentic":
                case "traditional":
                case "restaurant":
                case "dhaba":
                case "creamy":
                case "crispy":
                case "spicy":
                case "healthy":
                case "instant":
                    return false;
                default:
                    break;
            }
        }
        return true;
    }

    private static String normalizeYouTubeTitleSegment(String segment) {
        if (segment == null) return "";
        return segment.trim().toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("[-\\u2013\\u2014]", " ")
                .replaceAll("[.!,'\"@()\\[\\]]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String stripDanglingYouTubeTitleSeparators(String title) {
        String cleaned = title.trim();
        while (!cleaned.isEmpty() && "-–—|•·:;, ".indexOf(cleaned.charAt(0)) >= 0) {
            cleaned = cleaned.substring(1).trim();
        }
        while (!cleaned.isEmpty()
                && "-–—|•·:;, ".indexOf(cleaned.charAt(cleaned.length() - 1)) >= 0) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        return cleaned;
    }

    static WebRecipeParserUtil.ParsedWebRecipe parseInstagramHtml(
            String html, String sourceUrl, String preferredLanguage) {
        WebRecipeParserUtil.ParsedWebRecipe result = new WebRecipeParserUtil.ParsedWebRecipe();
        if (sourceUrl != null && !sourceUrl.isEmpty()) result.sourceUrl = sourceUrl;
        if (html == null || html.trim().isEmpty()) {
            result.needsManualEntry = true;
            return result;
        }

        String boundedHtml = html.length() > MAX_HTML_LENGTH ? html.substring(0, MAX_HTML_LENGTH) : html;
        String lowerHtml = boundedHtml.toLowerCase(Locale.ROOT);
        result.importBlocked = HtmlTextSanitizer.isBlockedOrLoginWallHtml(lowerHtml);

        String ogTitle = HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(
                SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:title"));
        String ogDesc = HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(
                SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:description"));
        if (ogDesc.isEmpty()) {
            ogDesc = HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(
                    SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "name", "description"));
        }
        ogDesc = SchemaOrgRecipeExtractor.unescapeLiteralNewlines(ogDesc);
        ogTitle = SchemaOrgRecipeExtractor.unescapeLiteralNewlines(ogTitle);
        String ogImage = SchemaOrgRecipeExtractor.extractMetaContent(boundedHtml, lowerHtml, "property", "og:image");
        if (!ogImage.isEmpty()) {
            result.thumbnailUrl = HtmlTextSanitizer.cleanHtmlText(ogImage);
        }

        String captionSource = !ogDesc.isEmpty() ? ogDesc : ogTitle;
        String extractedCaption = captionSource;

        int colonQuote = captionSource.indexOf(": \"");
        if (colonQuote > 0 && colonQuote < 180) {
            String header = captionSource.substring(0, colonQuote).trim();
            extractedCaption = captionSource.substring(colonQuote + 3);
            if (extractedCaption.endsWith("\"")) {
                extractedCaption = extractedCaption.substring(0, extractedCaption.length() - 1);
            }
            String chefCandidate = extractInstagramAuthorFromHeader(header);
            if (!chefCandidate.isEmpty()) {
                result.chef = chefCandidate;
            }
        } else if (!ogTitle.isEmpty()) {
            String titleChef = extractInstagramAuthorFromHeader(ogTitle);
            if (!titleChef.isEmpty()) {
                result.chef = titleChef;
                if (ogDesc.isEmpty()) {
                    extractedCaption = "";
                }
            }
        }

        // Fallback for /embed/captioned/ HTML pages when login wall omits OpenGraph tags
        if (result.chef.isEmpty()) {
            String embedAuthor = extractInstagramEmbedUsernameText(boundedHtml, lowerHtml);
            if (embedAuthor.isEmpty()) {
                embedAuthor = SchemaOrgRecipeExtractor.extractJsonStringProperty(boundedHtml, "\"full_name\"");
            }
            if (embedAuthor.isEmpty()) {
                embedAuthor = SchemaOrgRecipeExtractor.extractJsonStringProperty(boundedHtml, "\"username\"");
            }
            if (!embedAuthor.isEmpty()) {
                result.chef = HtmlTextSanitizer.cleanHtmlText(embedAuthor);
            }
        }

        String embedCaption = "";
        int captionClassIdx = lowerHtml.indexOf("class=\"caption\"");
        if (captionClassIdx < 0) {
            captionClassIdx = lowerHtml.indexOf("class='caption'");
        }
        if (captionClassIdx >= 0) {
            embedCaption = extractInstagramEmbedCaption(boundedHtml, lowerHtml, captionClassIdx, result.chef);
        }
        if ((extractedCaption.isEmpty() || isInstagramLoginNoise(extractedCaption)) && !embedCaption.isEmpty()) {
            extractedCaption = embedCaption;
        }

        if (result.thumbnailUrl.isEmpty()) {
            String embedImg = extractInstagramEmbedImage(boundedHtml, lowerHtml);
            if (!embedImg.isEmpty()) {
                result.thumbnailUrl = embedImg;
            }
        }

        if (!extractedCaption.isEmpty() && !isInstagramLoginNoise(extractedCaption)) {
            String cleanedCaption = cleanInstagramCaption(extractedCaption);
            WebRecipeParserUtil.extractRecipeFromVideoDescription(cleanedCaption, result, preferredLanguage);
            String firstLine = HtmlTextSanitizer.cleanImportedTitle(firstMeaningfulLine(cleanedCaption));
            if (!firstLine.isEmpty() && !isInstagramLoginNoise(firstLine)) {
                result.name = cleanInstagramTitle(firstLine).replaceAll("(?i)[ ]+(by|via)[ ]+@[A-Za-z][A-Za-z0-9_.]*", "").replaceAll("(?<![^ ])@[A-Za-z][A-Za-z0-9_.]*", "").trim();
            }
        }

        if (result.name.isEmpty() && !ogTitle.isEmpty() && !isInstagramLoginNoise(ogTitle)
                && extractInstagramAuthorFromHeader(ogTitle).isEmpty()) {
            String fallbackTitle = HtmlTextSanitizer.cleanImportedTitle(
                    stripSuffixIgnoreCase(HtmlTextSanitizer.cleanHtmlText(ogTitle), " on Instagram"));
            if (!fallbackTitle.isEmpty() && !isInstagramLoginNoise(fallbackTitle)
                    && !fallbackTitle.equalsIgnoreCase(result.chef)) {
                result.name = cleanInstagramTitle(fallbackTitle).replaceAll("(?i)[ ]+(by|via)[ ]+@[A-Za-z][A-Za-z0-9_.]*", "").replaceAll("(?<![^ ])@[A-Za-z][A-Za-z0-9_.]*", "").trim();
            }
        }

        result.name = result.name.replaceAll("(?i)[ ]+(by|via)[ ]+@[A-Za-z][A-Za-z0-9_.]*", "").replaceAll("(?<![^ ])@[A-Za-z][A-Za-z0-9_.]*", "").trim(); HtmlTextSanitizer.sanitizeNoiseFields(result);
        if (!result.name.isEmpty()) result.importBlocked = false;
        result.needsManualEntry = result.name.isEmpty();
        if (result.category.isEmpty() && (!result.name.isEmpty() || !result.notes.isEmpty())) {
            result.category = WebRecipeParserUtil.mapWebCategoryToAppCategory(
                    result.name + " " + result.notes + " " + extractHashtagWords(extractedCaption));
        }
        return result;
    }

    private static String extractInstagramAuthorFromHeader(String header) {
        if (header == null || header.isEmpty()) return "";
        String lower = header.toLowerCase(Locale.ROOT);
        int onIg = lower.indexOf(" on instagram");
        if (onIg > 0) {
            return header.substring(0, onIg).trim();
        }
        int bulletIg = lower.indexOf("instagram");
        if (bulletIg > 0 && header.contains("(") && header.contains(")")) {
            int parenStart = header.indexOf('(');
            String beforeParen = header.substring(0, parenStart).trim();
            if (!beforeParen.isEmpty()) {
                return beforeParen;
            }
        }
        int dash = header.indexOf(" - ");
        int onDate = lower.lastIndexOf(" on ");
        if (dash > 0 && onDate > dash) {
            return header.substring(dash + 3, onDate).trim();
        }
        return "";
    }

    private static boolean isInstagramLoginNoise(String text) {
        return HtmlTextSanitizer.isNoiseTitle(text);
    }

    private static String extractInstagramEmbedUsernameText(String html, String lowerHtml) {
        String classToken = "usernametext";
        int idx = lowerHtml.indexOf(classToken);
        while (idx >= 0) {
            int openEnd = html.indexOf('>', idx);
            if (openEnd >= 0) {
                int closeStart = html.indexOf('<', openEnd + 1);
                if (closeStart > openEnd + 1) {
                    String candidate = HtmlTextSanitizer.cleanHtmlText(html.substring(openEnd + 1, closeStart));
                    if (!candidate.isEmpty()) return candidate;
                }
            }
            idx = lowerHtml.indexOf(classToken, idx + classToken.length());
        }
        return "";
    }

    private static String extractInstagramEmbedCaption(String html, String lowerHtml, int captionClassIdx, String chef) {
        int openEnd = html.indexOf('>', captionClassIdx);
        if (openEnd < 0) return "";
        int limit = Math.min(html.length(), openEnd + 8000);
        int depth = 1;
        int pos = openEnd + 1;
        int endIdx = -1;
        while (pos < limit && depth > 0) {
            int nextDivOpen = lowerHtml.indexOf("<div", pos);
            int nextDivClose = lowerHtml.indexOf("</div>", pos);
            if (nextDivClose < 0 || nextDivClose >= limit) break;
            if (nextDivOpen >= 0 && nextDivOpen < nextDivClose) {
                depth++;
                pos = nextDivOpen + 4;
            } else {
                depth--;
                if (depth == 0) {
                    endIdx = nextDivClose;
                    break;
                }
                pos = nextDivClose + 6;
            }
        }
        if (endIdx <= openEnd) return "";
        String rawBlock = html.substring(openEnd + 1, endIdx)
                .replace("<br>", "\n")
                .replace("<br/>", "\n")
                .replace("<br />", "\n")
                .replace("<BR>", "\n")
                .replace("<BR/>", "\n")
                .replace("<BR />", "\n")
                .replace("</p>", "\n")
                .replace("</P>", "\n");
        String cleaned = SchemaOrgRecipeExtractor.unescapeLiteralNewlines(
                HtmlTextSanitizer.cleanHtmlTextPreservingNewlines(rawBlock));
        if (chef != null && !chef.isEmpty() && cleaned.startsWith(chef)) {
            cleaned = cleaned.substring(chef.length()).trim();
        }
        return cleaned;
    }

    private static String extractInstagramEmbedImage(String html, String lowerHtml) {
        int idx = lowerHtml.indexOf("embeddedmediaimage");
        if (idx < 0) return "";
        int tagStart = lowerHtml.lastIndexOf("<img", idx);
        if (tagStart < 0) return "";
        int tagEnd = SchemaOrgRecipeExtractor.findTagCloseIndex(html, tagStart + 4);
        if (tagEnd < 0) return "";
        String tag = html.substring(tagStart, tagEnd + 1);
        String lowerTag = lowerHtml.substring(tagStart, tagEnd + 1);
        return HtmlTextSanitizer.cleanHtmlText(SchemaOrgRecipeExtractor.extractHtmlAttribute(tag, lowerTag, "src"));
    }

    static String cleanInstagramCaption(String caption) {
        String normalized = caption.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder cleaned = new StringBuilder();
        boolean pendingBlankLine = false;
        for (String rawLine : normalized.split("\n", -1)) {
            if (rawLine.trim().isEmpty()) {
                if (cleaned.length() > 0) {
                    pendingBlankLine = true;
                }
                continue;
            }
            String line = stripCaptionLineEdges(removeMentionTokens(removeHashtagTokens(rawLine.trim())));
            if (line.isEmpty() || !containsLetterOrDigit(line)) {
                continue;
            }
            if (cleaned.length() > 0) {
                cleaned.append(pendingBlankLine ? "\n\n" : "\n");
            }
            cleaned.append(line);
            pendingBlankLine = false;
        }
        return cleaned.toString();
    }

    static String cleanInstagramTitle(String title) {
        String withoutHashtags = removeHashtagTokens(title == null ? "" : title);
        StringBuilder withoutEmoji = new StringBuilder(withoutHashtags.length());
        for (int i = 0; i < withoutHashtags.length();) {
            int codePoint = withoutHashtags.codePointAt(i);
            if (!isEmojiCodePoint(codePoint)) {
                withoutEmoji.appendCodePoint(codePoint);
            }
            i += Character.charCount(codePoint);
        }

        String cleaned = stripTitleEdges(normalizeCaptionWhitespace(withoutEmoji.toString()));
        if (cleaned.codePointCount(0, cleaned.length()) <= MAX_INSTAGRAM_TITLE_LENGTH) {
            return cleaned;
        }

        int limitIndex = cleaned.offsetByCodePoints(0, MAX_INSTAGRAM_TITLE_LENGTH);
        String prefix = cleaned.substring(0, limitIndex);
        int cut = prefix.length();
        boolean cutsMidWord = limitIndex < cleaned.length()
                && !Character.isWhitespace(cleaned.charAt(limitIndex))
                && !Character.isWhitespace(prefix.charAt(prefix.length() - 1));
        if (cutsMidWord) {
            int lastSpace = prefix.lastIndexOf(' ');
            int lastHyphen = prefix.lastIndexOf('-');
            if (lastHyphen > lastSpace && lastHyphen > 0) {
                cut = lastHyphen;
            } else if (lastSpace > 0) {
                cut = lastSpace;
            } else {
                int nextSpace = cleaned.indexOf(' ', limitIndex);
                cut = nextSpace >= 0 ? nextSpace : cleaned.length();
            }
        }
        return stripTitleEdges(stripDanglingTitleWords(
                stripTitleEdges(cleaned.substring(0, cut))));
    }

    private static String stripDanglingTitleWords(String title) {
        String result = title;
        while (true) {
            int lastSpace = result.lastIndexOf(' ');
            if (lastSpace <= 0) {
                return result;
            }
            String lastWord = result.substring(lastSpace + 1).toLowerCase(Locale.ROOT);
            switch (lastWord) {
                case "a":
                case "an":
                case "the":
                case "and":
                case "or":
                case "with":
                case "for":
                case "of":
                case "in":
                case "on":
                case "to":
                case "by":
                case "at":
                case "from":
                case "&":
                    result = stripTitleEdges(result.substring(0, lastSpace));
                    break;
                default:
                    return result;
            }
        }
    }

    static String removeHashtagTokens(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int codePoint = text.codePointAt(i);
            if (codePoint == '#' || codePoint == '＃') {
                int hashtagEnd = scanHashtagEnd(text, i);
                if (hashtagEnd > i) {
                    i = hashtagEnd;
                    continue;
                }
            }
            out.appendCodePoint(codePoint);
            i += Character.charCount(codePoint);
        }
        return normalizeCaptionWhitespace(out.toString());
    }

    /** Words that only point at a mention, as in "via @farm" or "Recipe by @chef". */
    private static final Set<String> MENTION_LEAD_WORDS = new HashSet<>(Arrays.asList(
            "via", "by", "from", "ft", "feat", "credit", "credits", "cc"));

    /**
     * Removes @mention tokens from one caption line, such as "1 cup oats @brand",
     * together with a lead word like "via" or "by" right before the mention.
     * An "@" inside a word (an email address), before a digit ("@180C"), or on its
     * own ("bake @ 180C") is kept, so quantities and units stay unchanged.
     */
    private static String removeMentionTokens(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int codePoint = text.codePointAt(i);
            if (codePoint == '@' || codePoint == '＠') {
                int mentionEnd = scanMentionEnd(text, i);
                if (mentionEnd > i) {
                    dropTrailingMentionLead(out);
                    i = mentionEnd;
                    continue;
                }
            }
            out.appendCodePoint(codePoint);
            i += Character.charCount(codePoint);
        }
        return normalizeCaptionWhitespace(out.toString());
    }

    private static int scanMentionEnd(String text, int atIndex) {
        if (atIndex > 0) {
            int previous = text.codePointBefore(atIndex);
            if (Character.isLetterOrDigit(previous) || previous == '_' || previous == '@'
                    || previous == '/' || previous == '.') {
                return -1;
            }
        }
        int start = atIndex + Character.charCount(text.codePointAt(atIndex));
        if (start >= text.length()) return -1;
        char first = text.charAt(start);
        if (!(first == '_' || (first < 128 && Character.isLetter(first)))) return -1;
        int pos = start;
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (c < 128 && (Character.isLetterOrDigit(c) || c == '_' || c == '.')) {
                pos++;
            } else {
                break;
            }
        }
        while (pos > start && text.charAt(pos - 1) == '.') {
            pos--;
        }
        return pos;
    }

    private static void dropTrailingMentionLead(StringBuilder out) {
        int end = out.length();
        while (end > 0 && Character.isWhitespace(out.charAt(end - 1))) end--;
        int wordEnd = end;
        if (wordEnd > 0 && out.charAt(wordEnd - 1) == ':') wordEnd--;
        int wordStart = wordEnd;
        while (wordStart > 0 && Character.isLetter(out.charAt(wordStart - 1))) wordStart--;
        boolean wordStartsToken = wordStart == 0 || Character.isWhitespace(out.charAt(wordStart - 1));
        String word = out.substring(wordStart, wordEnd).toLowerCase(Locale.ROOT);
        if (wordStart < wordEnd && wordStartsToken && MENTION_LEAD_WORDS.contains(word)) {
            end = wordStart;
            while (end > 0 && Character.isWhitespace(out.charAt(end - 1))) end--;
        }
        out.setLength(end);
    }

    static String extractHashtagWords(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder words = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int codePoint = text.codePointAt(i);
            if (codePoint == '#' || codePoint == '＃') {
                int hashtagEnd = scanHashtagEnd(text, i);
                if (hashtagEnd > i) {
                    if (words.length() > 0) words.append(' ');
                    words.append(text, i + Character.charCount(codePoint), hashtagEnd);
                    i = hashtagEnd;
                    continue;
                }
            }
            i += Character.charCount(codePoint);
        }
        return words.toString();
    }

    private static int scanHashtagEnd(String text, int hashIndex) {
        if (hashIndex > 0) {
            int previous = text.codePointBefore(hashIndex);
            if (Character.isLetterOrDigit(previous) || previous == '_'
                    || previous == '#' || previous == '＃' || previous == '/') {
                return -1;
            }
        }
        int pos = hashIndex + Character.charCount(text.codePointAt(hashIndex));
        boolean hasLetterOrUnderscore = false;
        while (pos < text.length()) {
            int codePoint = text.codePointAt(pos);
            if (codePoint == '_' || Character.isLetter(codePoint)) {
                hasLetterOrUnderscore = true;
            } else if (!isHashtagContinuation(codePoint)) {
                break;
            }
            pos += Character.charCount(codePoint);
        }
        return hasLetterOrUnderscore ? pos : -1;
    }

    private static boolean isHashtagContinuation(int codePoint) {
        if (Character.isLetterOrDigit(codePoint) || codePoint == '_'
                || codePoint == 0x200C || codePoint == 0x200D) {
            return true;
        }
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    private static String normalizeCaptionWhitespace(String text) {
        StringBuilder collapsed = new StringBuilder(text.length());
        boolean lastWasSpace = true;
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (codePoint == 0x200B || codePoint == 0xFEFF) {
                continue;
            }
            if (Character.isWhitespace(codePoint) || codePoint == 0x00A0) {
                if (!lastWasSpace) {
                    collapsed.append(' ');
                    lastWasSpace = true;
                }
            } else {
                collapsed.appendCodePoint(codePoint);
                lastWasSpace = false;
            }
        }
        int len = collapsed.length();
        if (len > 0 && collapsed.charAt(len - 1) == ' ') {
            collapsed.setLength(len - 1);
        }
        String tidied = collapsed.toString()
                .replace(" ,", ",")
                .replace(" .", ".")
                .replace(" !", "!")
                .replace(" ?", "?")
                .replace(" ;", ";")
                .replace(" :", ":")
                .replace(" %", "%")
                .replace(" )", ")")
                .replace(" ]", "]")
                .replace("( ", "(")
                .replace("[ ", "[")
                .trim();
        String withoutEmptyBrackets = tidied
                .replace("()", "")
                .replace("[]", "")
                .replace("{}", "");
        return withoutEmptyBrackets.equals(tidied)
                ? tidied
                : normalizeCaptionWhitespace(withoutEmptyBrackets);
    }

    private static String stripCaptionLineEdges(String line) {
        String result = line;
        while (!result.isEmpty()) {
            int codePoint = result.codePointAt(0);
            if (isEmojiCodePoint(codePoint) || Character.isWhitespace(codePoint)
                    || isCaptionEdgeSeparator(codePoint)) {
                result = result.substring(Character.charCount(codePoint));
            } else {
                break;
            }
        }
        while (!result.isEmpty()) {
            int codePoint = result.codePointBefore(result.length());
            if (isEmojiCodePoint(codePoint) || Character.isWhitespace(codePoint)
                    || isCaptionEdgeSeparator(codePoint)) {
                result = result.substring(0, result.length() - Character.charCount(codePoint));
            } else {
                break;
            }
        }
        return normalizeCaptionWhitespace(result);
    }

    private static String stripTitleEdges(String title) {
        String result = title;
        while (!result.isEmpty()) {
            int codePoint = result.codePointAt(0);
            if (isEmojiCodePoint(codePoint) || Character.isWhitespace(codePoint)
                    || isCaptionEdgeSeparator(codePoint) || codePoint == '/'
                    || codePoint == '"' || codePoint == '\'' || codePoint == '“'
                    || codePoint == '”' || codePoint == '‘' || codePoint == '’') {
                result = result.substring(Character.charCount(codePoint));
            } else {
                break;
            }
        }
        while (!result.isEmpty()) {
            int codePoint = result.codePointBefore(result.length());
            if (isEmojiCodePoint(codePoint) || Character.isWhitespace(codePoint)
                    || isCaptionEdgeSeparator(codePoint) || codePoint == '.'
                    || codePoint == '…' || codePoint == '"' || codePoint == '\''
                    || codePoint == '”' || codePoint == '’') {
                result = result.substring(0, result.length() - Character.charCount(codePoint));
            } else {
                break;
            }
        }
        return result.trim();
    }

    private static boolean isCaptionEdgeSeparator(int codePoint) {
        return codePoint == '-' || codePoint == '–' || codePoint == '—'
                || codePoint == '|' || codePoint == ':' || codePoint == ';'
                || codePoint == ',' || codePoint == '•' || codePoint == '·'
                || codePoint == '~' || codePoint == '*';
    }

    private static boolean isEmojiCodePoint(int codePoint) {
        if (codePoint == 0x200D || codePoint == 0xFE0F || codePoint == 0x20E3) {
            return true;
        }
        return (codePoint >= 0x1F000 && codePoint <= 0x1FAFF)
                || (codePoint >= 0x2600 && codePoint <= 0x27BF)
                || (codePoint >= 0x2B00 && codePoint <= 0x2BFF)
                || (codePoint >= 0x2300 && codePoint <= 0x23FF)
                || codePoint == 0x203C || codePoint == 0x2049
                || codePoint == 0x3030 || codePoint == 0x303D
                || codePoint == 0x3297 || codePoint == 0x3299;
    }

    private static boolean containsLetterOrDigit(String text) {
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            if (Character.isLetterOrDigit(codePoint)) {
                return true;
            }
            i += Character.charCount(codePoint);
        }
        return false;
    }

    private static String firstMeaningfulLine(String text) {
        for (String raw : text.split("\n")) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("http")) {
                return trimmed;
            }
        }
        return "";
    }

    private static String stripSuffixIgnoreCase(String value, String suffix) {
        if (value == null) return "";
        if (value.toLowerCase(Locale.ROOT).endsWith(suffix.toLowerCase(Locale.ROOT))) {
            return value.substring(0, value.length() - suffix.length()).trim();
        }
        return value.trim();
    }
}
