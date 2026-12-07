package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import com.example.jylos.util.Transclusion;

class TransclusionTest {

    /** Mirrors the preview pipeline: protect (expand to tokens) then restore (tokens → HTML). */
    private static String render(String markdown, Map<String, String> notes) {
        Function<String, String> resolver = notes::get;
        Transclusion.Result r = Transclusion.protect(markdown, resolver, notes.keySet());
        return Transclusion.restore(r.markdown(), r.embeds());
    }

    @Test
    void embedExpandsNoteContentIntoCard() {
        String out = render("![[Target]]", Map.of("Target", "# Hello\n\nBody text"));
        assertTrue(out.contains("class=\"embed\""), out);
        assertTrue(out.contains("class=\"embed-title\""));
        assertTrue(out.contains("Hello"));
        assertTrue(out.contains("Body text"));
        assertFalse(out.contains("![[Target]]"), "the embed syntax must be consumed");
    }

    @Test
    void missingNoteRendersNotice() {
        String out = render("![[Ghost]]", Map.of());
        assertTrue(out.contains("embed-missing"), out);
        assertTrue(out.contains("note not found"));
    }

    @Test
    void cyclicEmbedIsBroken() {
        // A embeds itself — must degrade to a notice, not loop forever.
        String out = render("![[A]]", Map.of("A", "intro ![[A]] outro"));
        assertTrue(out.contains("circular embed"), out);
    }

    @Test
    void embedHeadingExtractsOnlyThatSection() {
        String doc = "# One\nalpha\n## Two\nbeta\n# Three\ngamma";
        String out = render("![[Doc#Two]]", Map.of("Doc", doc));
        assertTrue(out.contains("beta"), out);
        assertFalse(out.contains("alpha"), "content before the section must be excluded");
        assertFalse(out.contains("gamma"), "content after the section must be excluded");
    }

    @Test
    void missingSectionRendersNotice() {
        String out = render("![[Doc#Nope]]", Map.of("Doc", "# One\nalpha"));
        assertTrue(out.contains("embed-missing"));
        assertTrue(out.contains("section not found"));
    }

    @Test
    void wikiLinksInsideEmbedAreResolved() {
        String out = render("![[T]]", Map.of("T", "see [[Other]]"));
        assertTrue(out.contains("jylos://open-note/"), out);
    }

    @Test
    void plainMarkdownIsUntouched() {
        String md = "# Heading\n\nA paragraph with [[a link]] but no embeds.";
        assertEquals(md, render(md, Map.of()));
    }

    @Test
    void nestedEmbedsExpand() {
        String out = render("![[A]]", Map.of("A", "alpha ![[B]]", "B", "beta-content"));
        assertTrue(out.contains("alpha"), out);
        assertTrue(out.contains("beta-content"));
    }
    private static final String BOARD = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"Card <one>"},
              {"id":"b","type":"text","x":400,"y":0,"width":200,"height":100,"text":"Card two"}
            ],"edges":[{"id":"ab","fromNode":"a","toNode":"b"}]}""";

    @Test
    void anEmbeddedCanvasIsDrawnAsAPictureNotItsJson() {
        String out = render("Before\n\n![[Board.canvas]]\n\nAfter", Map.of("Board.canvas", BOARD));
        assertTrue(out.contains("class=\"embed canvas-embed\""), out);
        assertTrue(out.contains("<svg") && out.contains("class=\"canvas-mini-card\"")
                && out.contains("class=\"canvas-mini-edge\""), out);
        assertTrue(out.contains("Card &lt;one&gt;") && out.contains("Card two"), out);
        assertTrue(out.contains("data-target=\"Board.canvas\"") && out.contains(">Board</a>"), out);
        assertFalse(out.contains("\"nodes\"") || out.contains("fromNode"), out);
        assertTrue(out.contains("Before") && out.contains("After"), out);
    }

    @Test
    void anEmbeddedCanvasInsideAnEmbeddedNoteIsDrawnToo() {
        String out = render("![[Note]]", Map.of("Note", "Intro\n\n![[Board.canvas]]", "Board.canvas", BOARD));
        assertTrue(out.contains("Intro") && out.contains("class=\"canvas-mini-card\""), out);
    }

    @Test
    void anEmptyMissingOrPrivateCanvasShowsANoticeAndNothingOfIt() {
        String empty = render("![[Empty.canvas]]", Map.of("Empty.canvas", "{\"nodes\":[],\"edges\":[]}"));
        assertTrue(empty.contains("embed-empty") && empty.contains("empty canvas") && !empty.contains("<svg"), empty);
        String missing = render("![[Ghost.canvas]]", Map.of());
        assertTrue(missing.contains("embed-missing") && !missing.contains("<svg"), missing);
        String secret = render("![[Secret.canvas]]", Map.of("Secret.canvas", "JENC1:topsecretmarker"));
        assertTrue(secret.contains("embed-private") && !secret.contains("topsecretmarker") && !secret.contains("<svg"),
                secret);
    }
}
