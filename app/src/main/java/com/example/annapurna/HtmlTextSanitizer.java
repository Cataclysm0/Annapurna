// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import java.util.Locale;

/**
 * Package-private helper extracted from {@link WebRecipeParserUtil} for
 * linear-time HTML tag/entity decoding, imported title cleanup, and
 * login-wall / noise-title detection.
 */
final class HtmlTextSanitizer {

    private HtmlTextSanitizer() {
    }

    static void sanitizeNoiseFields(WebRecipeParserUtil.ParsedWebRecipe result) {
        if (result == null) return;
        if (isNoiseTitle(result.name)) result.name = "";
        if (isNoiseTitle(result.chef)) result.chef = "";
        if (isNoiseTitle(result.notes)) result.notes = "";
    }

    /** Titles/headers that are platform walls, not recipe or author names. */
    static boolean isNoiseTitle(String text) {
        if (text == null) return true;
        String lower = text.trim().toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) return true;
        return lower.equals("instagram") || lower.equals("youtube")
                || lower.equals("login") || lower.equals("log in") || lower.equals("sign in")
                || lower.startsWith("login ") || lower.startsWith("login \u2022")
                || lower.startsWith("log in ") || lower.startsWith("log in \u2022")
                || lower.startsWith("sign in ") || lower.startsWith("sign in \u2022")
                || lower.startsWith("create an account")
                || lower.startsWith("before you continue")
                || lower.contains("log in to instagram")
                || lower.contains("login to instagram")
                || lower.contains("please log in")
                || lower.contains("log in to continue")
                || lower.contains("login required")
                || lower.contains("sign in to confirm")
                || lower.equals("private video") || lower.startsWith("private video ")
                || lower.equals("video unavailable") || lower.startsWith("video unavailable")
                || lower.contains("this video is private")
                || lower.contains("this account is private")
                || lower.contains("page isn't available")
                || lower.contains("page isn\u2019t available")
                || lower.contains("sorry, this page")
                || lower.equals("consent") || lower.startsWith("consent \u2022")
                || lower.contains("unusual traffic")
                || lower.contains("are you a robot")
                || lower.contains("लॉग इन") || lower.contains("साइन इन")
                || lower.contains("वीडियो उपलब्ध नहीं") || lower.contains("लॉगिन करा")
                || lower.contains("லாக் இன்") || lower.contains("লগ ইন");
    }

    /**
     * Strong wall markers only: ordinary YouTube/Instagram pages also contain
     * generic "sign in"/"log in" links, so those alone must not flag a page.
     * Input is expected to be lower-cased HTML (or a short error body).
     */
    static boolean isBlockedOrLoginWallHtml(String lowerHtml) {
        if (lowerHtml == null || lowerHtml.isEmpty()) return false;
        return lowerHtml.contains("login \u2022 instagram")
                || lowerHtml.contains("log in to instagram")
                || lowerHtml.contains("create an account or log in")
                || lowerHtml.contains("accounts/login")
                || lowerHtml.contains("this account is private")
                || lowerHtml.contains("sorry, this page isn't available")
                || lowerHtml.contains("consent.youtube.com")
                || lowerHtml.contains("consent.google.com")
                || lowerHtml.contains("before you continue to youtube")
                || lowerHtml.contains("sign in to confirm your age")
                || lowerHtml.contains("sign in to confirm you")
                || lowerHtml.contains("this video is private")
                || lowerHtml.contains("private video")
                || lowerHtml.contains("video unavailable")
                || lowerHtml.contains("this video is unavailable")
                || lowerHtml.contains("unusual traffic")
                || lowerHtml.contains("please log in to continue")
                || lowerHtml.contains("login required");
    }

    /**
     * Cleans an imported recipe title for display: strips emoji and other
     * pictographs, hashtags, @mentions, repeated punctuation, and decorative
     * separators, and collapses whitespace. Casing is only fixed when the
     * whole title is upper-case. Meaningful characters such as the slash in
     * "1/2", "&amp;", and apostrophes are preserved. If cleaning would leave
     * nothing readable, the original title is returned unchanged so an import
     * never ends up nameless.
     */
    static String cleanImportedTitle(String title) {
        if (title == null) return "";
        title = ExtractionAccuracyUtil.stripTitleFraming(title);
        String original = collapseTitleWhitespace(title);
        if (original.isEmpty()) return "";

        StringBuilder out = new StringBuilder(title.length());
        int i = 0;
        while (i < title.length()) {
            int cp = title.codePointAt(i);
            int width = Character.charCount(cp);
            int nextIndex = i + width;
            int nextCp = nextIndex < title.length() ? title.codePointAt(nextIndex) : -1;

            // Hashtags and @mentions are dropped as whole tokens. A "#" before
            // a digit (as in "#1 recipe") and an "@" inside a word (as in an
            // email address) are not social tokens and are kept.
            if ((cp == '#' || cp == '@') && nextCp != -1
                    && (Character.isLetter(nextCp) || nextCp == '_'
                            || (cp == '@' && Character.isDigit(nextCp)))) {
                int last = lastNonSpaceCodePoint(out);
                boolean atBoundary = last == -1 || out.charAt(out.length() - 1) == ' '
                        || last == '(' || last == '[' || last == '{' || last == ':'
                        || last == ';' || last == ',';
                if (cp == '#' || atBoundary) {
                    int end = nextIndex;
                    while (end < title.length()) {
                        int tokenCp = title.codePointAt(end);
                        int tokenType = Character.getType(tokenCp);
                        if (Character.isLetterOrDigit(tokenCp) || tokenCp == '_'
                                || tokenType == Character.NON_SPACING_MARK
                                || tokenType == Character.COMBINING_SPACING_MARK) {
                            end += Character.charCount(tokenCp);
                        } else if (cp == '@' && tokenCp == '.' && end + 1 < title.length()
                                && Character.isLetterOrDigit(title.codePointAt(end + 1))) {
                            end++;
                        } else {
                            break;
                        }
                    }
                    appendTitleSpace(out);
                    i = end;
                    continue;
                }
            }

            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                appendTitleSpace(out);
                i = nextIndex;
                continue;
            }
            int type = Character.getType(cp);
            if (type == Character.CONTROL || type == Character.FORMAT) {
                i = nextIndex;
                continue;
            }
            if (isDecorativeSymbol(cp) || isDecorativeSeparator(cp)) {
                appendTitleSpace(out);
                i = nextIndex;
                continue;
            }

            if (cp == '-' || cp == '/') {
                // Keep a hyphen/slash only when it joins two words or numbers
                // ("stir-fry", "1/2", "10 - 15"); spaced or repeated ones are
                // decorative separators.
                int prevCp = i > 0 ? title.codePointBefore(i) : -1;
                int followingIndex = skipTitleWhitespace(title, nextIndex);
                int followingCp = followingIndex < title.length()
                        ? title.codePointAt(followingIndex) : -1;
                int prevNonSpace = lastNonSpaceCodePoint(out);
                boolean joined = Character.isLetterOrDigit(prevCp)
                        && Character.isLetterOrDigit(nextCp);
                boolean numberRange = Character.isDigit(prevNonSpace)
                        && Character.isDigit(followingCp);
                if (joined || numberRange) {
                    trimTitleTrailingSpace(out);
                    out.append((char) cp);
                    i = numberRange && !joined ? followingIndex : nextIndex;
                } else {
                    appendTitleSpace(out);
                    i = nextIndex;
                }
                continue;
            }

            if (cp == '\'' || cp == '’') {
                int prevCp = i > 0 ? title.codePointBefore(i) : -1;
                if (Character.isLetter(prevCp) && Character.isLetter(nextCp)) {
                    out.appendCodePoint(cp);
                } else {
                    appendTitleSpace(out);
                }
                i = nextIndex;
                continue;
            }

            if (cp == '"' || cp == '“' || cp == '”' || cp == '„' || cp == '‘') {
                appendTitleSpace(out);
                i = nextIndex;
                continue;
            }

            if (cp == '&' || cp == '+') {
                if (lastNonSpaceCodePoint(out) != cp) {
                    out.append((char) cp);
                }
                i = nextIndex;
                continue;
            }

            int punctuation = cp == '…' ? '.' : cp;
            if (punctuation == '!' || punctuation == '?' || punctuation == '.'
                    || punctuation == ',' || punctuation == ':' || punctuation == ';') {
                int last = lastNonSpaceCodePoint(out);
                boolean repeated = last == punctuation
                        || ((last == '!' || last == '?')
                                && (punctuation == '!' || punctuation == '?'));
                if (!repeated) {
                    trimTitleTrailingSpace(out);
                    out.append((char) punctuation);
                }
                i = nextIndex;
                continue;
            }

            if (cp == '#' || cp == '@') {
                int prevCp = i > 0 ? title.codePointBefore(i) : -1;
                if (Character.isLetterOrDigit(prevCp) || Character.isDigit(nextCp)) {
                    out.append((char) cp);
                } else {
                    appendTitleSpace(out);
                }
                i = nextIndex;
                continue;
            }

            out.appendCodePoint(cp);
            i = nextIndex;
        }

        String cleaned = tidyImportedTitle(out.toString());
        boolean hasLetterOrDigit = false;
        boolean hasLetter = false;
        boolean hasLowerCase = false;
        for (int j = 0; j < cleaned.length();) {
            int cp = cleaned.codePointAt(j);
            if (Character.isLetterOrDigit(cp)) hasLetterOrDigit = true;
            if (Character.isLetter(cp)) hasLetter = true;
            if (Character.isLowerCase(cp)) hasLowerCase = true;
            j += Character.charCount(cp);
        }
        if (!hasLetterOrDigit) {
            return original;
        }
        if (hasLetter && !hasLowerCase) {
            return titleCaseImportedTitle(cleaned);
        }
        return cleaned;
    }

    private static boolean isDecorativeSymbol(int cp) {
        // Degree and ordinal signs are symbols but carry meaning ("350°F").
        if (cp == 0x00B0 || cp == 0x00AA || cp == 0x00BA) return false;
        if (cp >= 0x1F000 && cp <= 0x1FAFF) return true; // emoji and pictographs
        if (cp >= 0x2190 && cp <= 0x2BFF) return true; // arrows, dingbats, stars
        if (cp >= 0x2300 && cp <= 0x23FF) return true; // miscellaneous technical
        if (cp >= 0xFE00 && cp <= 0xFE0F) return true; // variation selectors
        if (cp == 0x200D || cp == 0x20E3 || cp == 0x203C || cp == 0x2049
                || cp == 0x2122 || cp == 0x2139 || cp == 0x3030 || cp == 0x303D
                || cp == 0x3297 || cp == 0x3299) return true;
        return Character.getType(cp) == Character.OTHER_SYMBOL;
    }

    private static boolean isDecorativeSeparator(int cp) {
        return cp == '|' || cp == '•' || cp == '·' || cp == '~' || cp == '*'
                || cp == '=' || cp == '^' || cp == '\\' || cp == '_' || cp == '`'
                || cp == '<' || cp == '>' || cp == '—' || cp == '–' || cp == '―'
                || cp == '«' || cp == '»' || cp == '‹' || cp == '›' || cp == '¦';
    }

    /** Collapses spacing, drops empty brackets, and trims edge punctuation. */
    private static String tidyImportedTitle(String text) {
        String result = collapseTitleWhitespace(text);
        for (int pass = 0; pass < 3; pass++) {
            String before = result;
            result = result.replace("()", "").replace("[]", "").replace("{}", "")
                    .replace("( )", "").replace("[ ]", "").replace("{ }", "");
            StringBuilder spaced = new StringBuilder(result.length());
            for (int i = 0; i < result.length(); i++) {
                char c = result.charAt(i);
                if (c == ' ' && i + 1 < result.length()) {
                    char next = result.charAt(i + 1);
                    char prev = spaced.length() > 0 ? spaced.charAt(spaced.length() - 1) : 0;
                    if (next == '.' || next == ',' || next == '!' || next == '?'
                            || next == ':' || next == ';' || next == ')' || next == ']'
                            || next == '}' || prev == '(' || prev == '[' || prev == '{') {
                        continue;
                    }
                }
                // Collapse punctuation runs left behind once spaces are gone.
                if ((c == '!' || c == '?' || c == '.' || c == ',' || c == ':' || c == ';')
                        && spaced.length() > 0) {
                    char prev = spaced.charAt(spaced.length() - 1);
                    if (prev == c || ((prev == '!' || prev == '?') && (c == '!' || c == '?'))) {
                        continue;
                    }
                }
                spaced.append(c);
            }
            result = collapseTitleWhitespace(spaced.toString());
            result = trimImportedTitleEdges(result);
            result = unwrapImportedTitleBrackets(result);
            if (result.equals(before)) break;
        }
        return result;
    }

    private static String trimImportedTitleEdges(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && ".,!?:;-)]}>/'\"".indexOf(text.charAt(start)) >= 0) start++;
        while (end > start && ".,:;-<([{'\"".indexOf(text.charAt(end - 1)) >= 0) end--;
        return collapseTitleWhitespace(text.substring(start, end));
    }

    private static String unwrapImportedTitleBrackets(String text) {
        String result = text;
        while (result.length() >= 2) {
            char open = result.charAt(0);
            char close = open == '(' ? ')' : open == '[' ? ']' : open == '{' ? '}' : 0;
            if (close == 0 || result.charAt(result.length() - 1) != close) break;
            int depth = 0;
            boolean wrapsWholeTitle = true;
            for (int i = 0; i < result.length(); i++) {
                char c = result.charAt(i);
                if (c == open) depth++;
                if (c == close) depth--;
                if (depth == 0 && i < result.length() - 1) {
                    wrapsWholeTitle = false;
                    break;
                }
            }
            if (!wrapsWholeTitle || depth != 0) break;
            result = collapseTitleWhitespace(result.substring(1, result.length() - 1));
            result = trimImportedTitleEdges(result);
        }
        return result;
    }

    private static String titleCaseImportedTitle(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(lower.length());
        boolean capitalizeNext = true;
        int previousCp = -1;
        for (int i = 0; i < lower.length();) {
            int cp = lower.codePointAt(i);
            if (previousCp == '°' && Character.isLetter(cp)) {
                // Keep temperature units upper-case ("350°F", not "350°f").
                out.appendCodePoint(Character.toUpperCase(cp));
                capitalizeNext = false;
            } else if (capitalizeNext && Character.isLetter(cp)) {
                out.appendCodePoint(Character.toTitleCase(cp));
                capitalizeNext = false;
            } else {
                out.appendCodePoint(cp);
                capitalizeNext = cp == ' ' || cp == '-' || cp == '/' || cp == '('
                        || cp == '[' || cp == '{' || cp == '&';
            }
            previousCp = cp;
            i += Character.charCount(cp);
        }
        return out.toString();
    }

    private static String collapseTitleWhitespace(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                appendTitleSpace(out);
            } else {
                out.appendCodePoint(cp);
            }
            i += Character.charCount(cp);
        }
        return out.toString().trim();
    }

    private static void appendTitleSpace(StringBuilder out) {
        if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') {
            out.append(' ');
        }
    }

    private static void trimTitleTrailingSpace(StringBuilder out) {
        if (out.length() > 0 && out.charAt(out.length() - 1) == ' ') {
            out.setLength(out.length() - 1);
        }
    }

    private static int lastNonSpaceCodePoint(StringBuilder out) {
        int end = out.length();
        if (end > 0 && out.charAt(end - 1) == ' ') end--;
        return end > 0 ? Character.codePointBefore(out, end) : -1;
    }

    private static int skipTitleWhitespace(String text, int from) {
        int i = from;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)) break;
            i += Character.charCount(cp);
        }
        return i;
    }

    static String cleanHtmlTextPreservingNewlines(String text) {
        return cleanHtmlTextInternal(text, true);
    }

    static String cleanHtmlText(String text) {
        return cleanHtmlTextInternal(text, false);
    }

    /**
     * Strips real HTML tags and decodes HTML entities (named, decimal, and
     * hex) in a single linear pass. Decoded text is never rescanned, so
     * double-encoded input such as {@code &amp;#39;} decodes once to
     * {@code &#39;}, and {@code &lt;b&gt;} stays literal text instead of
     * being treated as a tag. Malformed or unknown entities (missing
     * semicolon, bad digits, out-of-range code points) are left as-is, as is
     * a stray {@code <} that does not start a real tag, e.g. "1 < 2".
     * Whitespace runs collapse to one space; when {@code preserveNewlines}
     * is set, line breaks (including {@code &#10;} and {@code <br>}) are
     * kept, with at most one blank line.
     */
    private static String cleanHtmlTextInternal(String text, boolean preserveNewlines) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder out = new StringBuilder(text.length());
        int lastGreaterThan = text.lastIndexOf('>');
        boolean pendingSpace = false;
        int pendingNewlines = 0;
        // 0 = last break was content, 1 = literal newline, 2 = <br>/</p> tag.
        // A source newline next to a line-break tag is formatting, not an
        // extra blank line, and vice versa.
        int lastBreakSource = 0;
        boolean swallowLineFeed = false;
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '<' && i < lastGreaterThan) {
                int tagEnd = scanTagEnd(text, i);
                if (tagEnd >= 0) {
                    if (preserveNewlines && isLineBreakTag(text, i)) {
                        if (lastBreakSource != 1) {
                            pendingNewlines = Math.min(2, pendingNewlines + 1);
                        }
                        pendingSpace = false;
                        lastBreakSource = 2;
                    } else if (pendingNewlines == 0) {
                        pendingSpace = true;
                    }
                    swallowLineFeed = false;
                    i = tagEnd + 1;
                    continue;
                }
            }

            int codePoint;
            if (c == '&') {
                int[] entity = scanEntity(text, i);
                if (entity != null) {
                    codePoint = entity[0];
                    i = entity[1];
                } else {
                    codePoint = '&';
                    i++;
                }
            } else {
                codePoint = text.codePointAt(i);
                i += Character.charCount(codePoint);
            }

            if (codePoint == '\n' && swallowLineFeed) {
                swallowLineFeed = false;
                continue;
            }
            swallowLineFeed = codePoint == '\r';

            if (codePoint == '\n' || codePoint == '\r'
                    || codePoint == 0x2028 || codePoint == 0x2029) {
                if (preserveNewlines) {
                    if (lastBreakSource != 2) {
                        pendingNewlines = Math.min(2, pendingNewlines + 1);
                    }
                    pendingSpace = false;
                    lastBreakSource = 1;
                } else if (pendingNewlines == 0) {
                    pendingSpace = true;
                }
                continue;
            }
            if (codePoint == 0x200B || codePoint == 0xFEFF) {
                continue; // zero-width space / BOM: drop without adding a space
            }
            if (isSpaceLike(codePoint)) {
                if (pendingNewlines == 0) {
                    pendingSpace = true;
                }
                continue;
            }

            if (out.length() > 0) {
                if (pendingNewlines > 0) {
                    for (int n = 0; n < pendingNewlines; n++) {
                        out.append('\n');
                    }
                } else if (pendingSpace) {
                    out.append(' ');
                }
            }
            pendingNewlines = 0;
            pendingSpace = false;
            lastBreakSource = 0;
            out.append(Character.toChars(codePoint));
        }
        return out.toString();
    }

    private static boolean isSpaceLike(int codePoint) {
        return Character.isWhitespace(codePoint)
                || codePoint == 0x00A0 // no-break space
                || codePoint == 0x2007 // figure space
                || codePoint == 0x202F; // narrow no-break space
    }

    /**
     * If a real tag starts at {@code start} ({@code <name ...>},
     * {@code </name>}, {@code <!...>}, {@code <?...>}), returns the index of
     * its closing {@code >}; otherwise returns -1 so the {@code <} is kept
     * as literal text. A {@code <} before the closing {@code >} means this
     * was not a tag after all.
     */
    private static int scanTagEnd(String text, int start) {
        int i = start + 1;
        if (i >= text.length()) return -1;
        char first = text.charAt(i);
        if (first == '/') {
            i++;
            if (i >= text.length() || !HtmlEntityDecoder.isAsciiLetter(text.charAt(i))) return -1;
        } else if (first == '!' || first == '?') {
            i++;
        } else if (!HtmlEntityDecoder.isAsciiLetter(first)) {
            return -1;
        }
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '>') return i;
            if (c == '<') return -1;
            i++;
        }
        return -1;
    }

    private static boolean isLineBreakTag(String text, int start) {
        int i = start + 1;
        boolean closing = i < text.length() && text.charAt(i) == '/';
        if (closing) i++;
        int nameStart = i;
        while (i < text.length() && HtmlEntityDecoder.isAsciiLetterOrDigit(text.charAt(i))) {
            i++;
        }
        String name = text.substring(nameStart, i).toLowerCase(Locale.ROOT);
        return name.equals("br") || (closing && name.equals("p"));
    }

    /**
     * If a valid entity reference starts at {@code start}, returns
     * {codePoint, index just past the ';'}; otherwise returns null and the
     * caller leaves the text as-is. Numeric references to NUL, C0/C1
     * controls (other than tab/newline/form feed), surrogates, or values
     * above U+10FFFF are treated as malformed.
     */
    private static int[] scanEntity(String text, int start) {
        return HtmlEntityDecoder.scanEntity(text, start);
    }
}
