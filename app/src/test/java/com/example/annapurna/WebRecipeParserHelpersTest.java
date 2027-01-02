// Copyright (c) 2026 Shashank Singh
// SPDX-License-Identifier: MIT

package com.example.annapurna;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Direct unit tests for the package-private helpers extracted from
 * {@link WebRecipeParserUtil}: {@link SchemaOrgRecipeExtractor},
 * {@link HtmlTextSanitizer}, {@link SocialCaptionParser}, and
 * {@link VideoDescriptionRecipeExtractor}.
 */
public class WebRecipeParserHelpersTest {

    @Test
    public void schemaOrgExtractorParsesGraphInstructionsAndDurations() throws Exception {
        String raw = "{\"@context\":\"https://schema.org\",\"@graph\":["
                + "{\"@type\":\"WebPage\",\"name\":\"Blog\"},"
                + "{\"@type\":\"Recipe\","
                + "\"name\":\"Masala Chai\","
                + "\"author\":{\"@type\":\"Person\",\"name\":\"Chef Asha\"},"
                + "\"prepTime\":\"PT5M\","
                + "\"cookTime\":\"PT10M30S\","
                + "\"recipeYield\":\"2 cups\","
                + "\"recipeIngredient\":[\"2 cups water\",\"1 tsp tea leaves\"],"
                + "\"recipeInstructions\":[{\"@type\":\"HowToSection\",\"name\":\"Brew\","
                + "\"itemListElement\":[{\"@type\":\"HowToStep\",\"text\":\"Boil water.\"}]}]"
                + "}]}";

        JSONObject node = SchemaOrgRecipeExtractor.findRecipeNode(raw);
        assertNotNull(node);

        WebRecipeParserUtil.ParsedWebRecipe out = new WebRecipeParserUtil.ParsedWebRecipe();
        SchemaOrgRecipeExtractor.populateFromJsonLd(node, out);

        assertEquals("Masala Chai", out.name);
        assertEquals("Chef Asha", out.chef);
        assertEquals(5, out.prepTimeMinutes);
        assertEquals(11, out.cookTimeMinutes);
        assertEquals(2, out.servings);
        assertTrue(out.ingredients.contains("2 cups water"));
        assertTrue(out.instructions.contains("Brew:"));
        assertTrue(out.instructions.contains("1. Boil water."));
        assertTrue(out.hasRichDetails);
        assertNull(SchemaOrgRecipeExtractor.findRecipeNode("{not valid json"));
    }

    @Test
    public void schemaOrgExtractorReadsMetaTitleAndJsonProperties() {
        String html = "<html><head>"
                + "<title>  Paneer &amp; Peas  </title>"
                + "<meta property=\"og:title\" content=\"Matar Paneer\">"
                + "</head><body><script>var x={\"ownerChannelName\":\"Home Kitchen\"};</script></body></html>";
        String lower = html.toLowerCase();

        assertEquals("Matar Paneer", SchemaOrgRecipeExtractor.extractMetaContent(html, lower, "property", "og:title"));
        assertEquals("  Paneer &amp; Peas  ", SchemaOrgRecipeExtractor.extractTitleTagText(html, lower));
        assertEquals("Home Kitchen", SchemaOrgRecipeExtractor.extractJsonStringProperty(html, "\"ownerChannelName\""));
    }

    @Test
    public void htmlTextSanitizerDecodesEntitiesCleansTitlesAndDetectsWalls() {
        assertEquals("1 < 2 & 'chai'", HtmlTextSanitizer.cleanHtmlText("1 &lt; 2 &amp; &#39;chai&#39;"));
        assertEquals("Line 1\nLine 2", HtmlTextSanitizer.cleanHtmlTextPreservingNewlines("Line 1<br>Line 2"));
        assertEquals("Crispy Dosa", HtmlTextSanitizer.cleanImportedTitle("🔥 [CRISPY DOSA] #southindian |"));
        assertTrue(HtmlTextSanitizer.isNoiseTitle("Log in • Instagram"));
        assertFalse(HtmlTextSanitizer.isNoiseTitle("Crispy Dosa"));
        assertTrue(HtmlTextSanitizer.isBlockedOrLoginWallHtml("<html>before you continue to youtube</html>"));

        WebRecipeParserUtil.ParsedWebRecipe noisy = new WebRecipeParserUtil.ParsedWebRecipe();
        noisy.name = "Log in to Instagram";
        noisy.chef = "Chef Meera";
        HtmlTextSanitizer.sanitizeNoiseFields(noisy);
        assertEquals("", noisy.name);
        assertEquals("Chef Meera", noisy.chef);
    }

    @Test
    public void socialCaptionParserCleansYouTubeAndInstagramCaptions() {
        assertEquals("Dal Tadka", SocialCaptionParser.cleanYouTubeTitle(
                "Dal Tadka - Recipe in Hindi | Chef Ranveer (Full Video) - YouTube", "Chef Ranveer"));

        String caption = "Crispy Aloo Paratha 🥔✨\n#breakfast #indianfood\n\nIngredients:\n2 potatoes";
        String cleaned = SocialCaptionParser.cleanInstagramCaption(caption);
        assertFalse(cleaned.contains("#breakfast"));
        assertTrue(cleaned.contains("Crispy Aloo Paratha"));
        assertEquals("Crispy Aloo Paratha", SocialCaptionParser.cleanInstagramTitle("Crispy Aloo Paratha #viral 🔥"));
        assertEquals("breakfast indianfood", SocialCaptionParser.extractHashtagWords(caption).trim());
    }

    @Test
    public void videoDescriptionExtractorParsesSectionsTimestampsAndHints() {
        String description = "Prep: 10 mins | Cook: 20 mins | Serves 4\n"
                + "Ingredients:\n"
                + "- 2 cups rice\n"
                + "- 1 tsp salt\n"
                + "Instructions:\n"
                + "00:15 Wash the rice thoroughly.\n"
                + "01:30 Cook until tender.";

        WebRecipeParserUtil.ParsedWebRecipe out = new WebRecipeParserUtil.ParsedWebRecipe();
        VideoDescriptionRecipeExtractor.extractRecipeFromVideoDescription(description, out, "en");

        assertEquals(4, out.servings);
        assertEquals(10, out.prepTimeMinutes);
        assertEquals(20, out.cookTimeMinutes);
        assertTrue(out.ingredients.contains("2 cups rice"));
        assertTrue(out.instructions.contains("Wash the rice thoroughly."));
        assertTrue(out.instructions.contains("Cook until tender."));
        assertTrue(VideoDescriptionRecipeExtractor.isQuantityFirst("2 cups rice"));
        assertEquals(4, VideoDescriptionRecipeExtractor.extractServingsHint("Serves 4"));
    }
}
