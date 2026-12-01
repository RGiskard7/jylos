package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.jylos.util.MarkdownPreview;
import com.example.jylos.util.ThemePalette;

/**
 * The reading view takes the colours of the theme in use; without a palette it keeps its own.
 */
class PreviewThemePaletteTest {

    private static final ThemePalette GRUVBOX = new ThemePalette("#282828", "#32302f", "#3c3836", "#ebdbb2",
            "#bdae93", "#928374", "#504945", "#3c3836", "#d79921", "#d79921");

    @Test
    void anExternalThemesColoursPaintThePage() {
        String html = MarkdownPreview.buildPreviewHtml("# Título\n\n> cita\n\n[[Otra]]", true, List.of(),
                MarkdownPreview.PreviewOptions.none().withPalette(GRUVBOX));

        String rules = html.substring(html.lastIndexOf("/* theme palette */"));
        assertTrue(rules.contains("background-color: #282828"), "the page's background");
        assertTrue(rules.contains("color: #ebdbb2"), "the text");
        assertTrue(rules.contains("#d79921"), "links and quotes in the accent");
        assertTrue(rules.contains("#504945"), "borders");
        assertTrue(rules.contains("code:not(pre code) { background-color: #32302f; color: #ebdbb2; }"),
                "inline code in the text colour: the accent is for links");
        assertTrue(html.indexOf("/* theme palette */") > html.indexOf("#18191d"),
                "after the built-in colours, so they win");
    }

    @Test
    void withoutAPaletteThePageIsAsBefore() {
        MarkdownPreview.PreviewOptions none = MarkdownPreview.PreviewOptions.none();

        String dark = MarkdownPreview.buildPreviewHtml("# Título", true, List.of(), none);
        String light = MarkdownPreview.buildPreviewHtml("# Título", false, List.of(), none);

        assertFalse(dark.contains("/* theme palette */"));
        assertFalse(light.contains("/* theme palette */"));
        assertTrue(dark.contains("background-color: #18191d"));
        assertTrue(light.contains("background-color: #fafafa"));
    }

    @Test
    void theEmptyPageTakesThePaletteToo() {
        String themed = MarkdownPreview.buildEmptyHtml(true, GRUVBOX);

        assertTrue(themed.contains("background-color: #282828"));
        assertFalse(themed.contains("#18191d"));
        assertEquals(MarkdownPreview.buildEmptyHtml(true), MarkdownPreview.buildEmptyHtml(true, null));
    }

    @Test
    void aLinkToAMissingNoteKeepsItsOwnColourUnderThePalette() {
        String html = MarkdownPreview.buildPreviewHtml("[[No existe]]", true, List.of(),
                MarkdownPreview.PreviewOptions.none().withPalette(GRUVBOX));
        String rules = html.substring(html.lastIndexOf("/* theme palette */"));
        rules = rules.substring(0, rules.indexOf("</style>"));

        // Every palette rule that colours a link selector must leave .wikilink-new out, or it would
        // paint the missing note's link (red) in the accent, as later rules of equal weight win.
        for (String rule : rules.split("}")) {
            if (!rule.contains("{") || !rule.substring(rule.indexOf('{')).contains("color:")) {
                continue;
            }
            for (String selector : rule.substring(0, rule.indexOf('{')).split(",")) {
                String sel = selector.strip();
                boolean link = sel.equals("a") || sel.startsWith("a:") || sel.startsWith("a.wikilink");
                assertFalse(link && !sel.contains(":not(.wikilink-new)") && !sel.startsWith("a.rich-link"),
                        "'" + sel + "' recolours the link to a missing note");
            }
        }
    }

    @Test
    void thePageGivesPluginsTheThemesColoursAsCssVariables() {
        String html = MarkdownPreview.buildPreviewHtml("texto", true, List.of(),
                MarkdownPreview.PreviewOptions.none().withPalette(GRUVBOX));
        String rules = html.substring(html.lastIndexOf("/* theme palette */"));

        // The same names the editor gives them, so a plugin styles both with one stylesheet.
        assertTrue(rules.contains("--jylos-accent: #d79921;"), rules);
        assertTrue(rules.contains("--jylos-muted: #bdae93;"), rules);
        assertTrue(rules.contains("--jylos-border: #504945;"), rules);
        assertTrue(rules.contains("--jylos-panel: #32302f;"), rules);
    }
}
