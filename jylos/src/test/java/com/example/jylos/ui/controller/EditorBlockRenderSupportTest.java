package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.EditorBlockRenderer;

/**
 * Guards the fenced-block contract the editor's Live Preview shares with the host: both
 * sides must find the same blocks and derive the same lookup key, or plugin-rendered
 * blocks silently never appear.
 */
class EditorBlockRenderSupportTest {

    private static final Path LIVE_PREVIEW = Path.of("editor-web", "src", "live-preview.js");

    @Test
    void extractsFencedBlocksWithAnInfoString() {
        List<EditorBlockRenderSupport.Block> blocks = EditorBlockRenderSupport.extractBlocks("""
                Intro paragraph.

                ```dataview
                TABLE rating
                FROM #book
                ```

                ```java
                int x = 1;
                ```

                Trailing text.
                """);

        assertEquals(2, blocks.size(), "Both fenced blocks should be found");
        assertEquals("dataview", blocks.get(0).language());
        assertEquals("TABLE rating\nFROM #book", blocks.get(0).body(),
                "The body should exclude the fences and be trimmed");
        assertEquals("java", blocks.get(1).language());
    }

    @Test
    void ignoresFencesWithoutAnInfoStringAndUnclosedBlocks() {
        assertTrue(EditorBlockRenderSupport.extractBlocks("```\nplain\n```").isEmpty(),
                "A fence with no info string belongs to no renderer");
        assertTrue(EditorBlockRenderSupport.extractBlocks("```dataview\nLIST").isEmpty(),
                "A half-typed block must keep showing its source rather than render");
    }

    @Test
    void keyIsLowercasedLanguageThenNewlineThenTrimmedBody() {
        assertEquals("dataview\nLIST", EditorBlockRenderSupport.blockKey("DataView", "\n  LIST  \n"),
                "Key normalisation must match the editor's fencedBlockKey()");
        assertEquals(EditorBlockRenderSupport.blockKey("dataview", "LIST"),
                EditorBlockRenderSupport.extractBlocks("```dataview\nLIST\n```").get(0).key());
    }

    @Test
    void tildeFencesAndIndentedFencesAreSupported() {
        List<EditorBlockRenderSupport.Block> tilde =
                EditorBlockRenderSupport.extractBlocks("~~~dataview\nLIST\n~~~");
        assertEquals(1, tilde.size(), "Tilde fences are valid CommonMark and must work too");
        assertEquals("LIST", tilde.get(0).body());

        List<EditorBlockRenderSupport.Block> indented =
                EditorBlockRenderSupport.extractBlocks("  ```dataview\n  LIST\n  ```");
        assertEquals(1, indented.size(), "Up to three leading spaces still opens a fence");
    }

    @Test
    void editorSideDerivesTheSameKeyShape() throws IOException {
        // The two implementations cannot share code across the Java/JavaScript boundary,
        // so this checks the editor still builds `language + "\n" + trimmed body` and
        // still requires the closing fence to repeat the opening one.
        String livePreview = Files.readString(LIVE_PREVIEW, StandardCharsets.UTF_8);

        assertTrue(livePreview.contains("${open.language.toLowerCase()}\\n${open.body.join(\"\\n\").trim()}"),
                "live-preview.js should build the block key as lowercased language + newline + trimmed body");
        assertTrue(livePreview.contains("close[1] === open.marker"),
                "live-preview.js should pair fences exactly, matching the host's backreference");
        assertTrue(livePreview.contains("`inline\\n${source.replace(/^`+/, \"\").replace(/`+$/, \"\").trim()}`"),
                "live-preview.js should key inline code as \"inline\" + newline + the trimmed code, as inlineKey()");
        assertEquals("inline\n= 1 + 1", EditorBlockRenderSupport.inlineKey("  = 1 + 1 "));
    }

    private static Map<String, String> renderNow(EditorBlockRenderSupport support, String markdown) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Map<String, String>> result = new AtomicReference<>();
        support.requestRender(null, markdown, true, rendered -> {
            result.set(rendered);
            done.countDown();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS), "rendered");
        return result.get();
    }

    @Test
    void inlineCodeWithARegisteredPrefixRendersUnderItsOwnKey() throws Exception {
        EditorBlockRenderSupport support = new EditorBlockRenderSupport();
        support.registerInlineRenderer("plug", "=", (note, code, dark) -> "<b>" + code + "|" + dark + "</b>");
        support.setDarkTheme(true);

        Map<String, String> rendered = renderNow(support,
                "Value `= 1 + 1` here, `plain`, ``= two`` and `=` alone.\n```\n`= fenced`\n```\n");

        assertEquals("<b>= 1 + 1|true</b>", rendered.get("inline\n= 1 + 1"), String.valueOf(rendered));
        assertEquals("<b>= two|true</b>", rendered.get("inline\n= two"), "double backticks: " + rendered);
        assertTrue(!rendered.containsKey("inline\nplain"), "code without the prefix stays: " + rendered);
        assertTrue(!rendered.containsKey("inline\n= fenced"), "code inside a fenced block stays: " + rendered);
        assertEquals(2, rendered.size(), "only the spans that start with the prefix, and not the prefix alone: " + rendered);

        support.unregisterRenderers("plug");
        assertTrue(renderNow(support, "Value `= 1 + 1`").isEmpty(), "gone with the plugin's renderers");
        support.shutdown();
    }

    @Test
    void addingOrRemovingARendererAsksForTheNoteToBeDrawnAgain() {
        EditorBlockRenderSupport support = new EditorBlockRenderSupport();
        List<String> changes = new ArrayList<>();
        support.onRenderersChanged(() -> changes.add("changed"));

        support.registerEditorBlockRenderer("plug", "probe", (note, source) -> "x");
        support.registerEditorInlineRenderer("plug", "=", (note, code, dark) -> "y");
        support.unregisterEditorBlockRenderers("plug");

        assertEquals(3, changes.size(), "one redraw per change: " + changes);
        assertTrue(support.isEmpty(), "both kinds removed with the plugin");
        support.shutdown();
    }

    @Test
    void anActionLinkReachesThePluginThatRegisteredIt() {
        EditorBlockRenderSupport support = new EditorBlockRenderSupport();
        List<Map<String, String>> received = new ArrayList<>();
        support.registerActionHandler("dataview", "toggle", received::add);

        assertTrue(support.runAction("jylos://plugin/dataview/toggle?note=Folder%2FTrip.md&line=3&text=Pack%20%23travel"));
        assertEquals(List.of(Map.of("note", "Folder/Trip.md", "line", "3", "text", "Pack #travel")), received);

        assertTrue(!support.runAction("jylos://plugin/dataview/other?x=1"), "an action nobody registered");
        assertTrue(!support.runAction("jylos://plugin/publish/toggle?x=1"), "another plugin's action");
        assertTrue(!support.runAction("https://example.com"), "not an action link");
        support.unregisterEditorBlockRenderers("dataview");
        assertTrue(!support.runAction("jylos://plugin/dataview/toggle?line=1"), "gone with the plugin");
        assertEquals(1, received.size());
        support.shutdown();
    }

    @Test
    void blockRenderersAreToldWhetherTheEditorIsDark() throws Exception {
        EditorBlockRenderSupport support = new EditorBlockRenderSupport();
        support.registerRenderer("plug", "probe", new EditorBlockRenderer() {
            @Override
            public String render(Note note, String source) {
                return "no theme";
            }

            @Override
            public String render(Note note, String source, boolean darkTheme) {
                return "dark=" + darkTheme;
            }
        });
        assertEquals("dark=false", renderNow(support, "```probe\nx\n```").get("probe\nx"));
        support.setDarkTheme(true);
        assertEquals("dark=true", renderNow(support, "```probe\nx\n```").get("probe\nx"));
        support.shutdown();
    }

    /**
     * When the app closes, the editor stops its render thread and then each plugin, shutting
     * down, unregisters its renderers, which asks for one more render. That request has nothing
     * left to do: it must be dropped, not thrown on the UI thread.
     */
    @Test
    void aRenderAskedForAfterShutdownIsDroppedQuietly() throws Exception {
        EditorBlockRenderSupport support = new EditorBlockRenderSupport();
        java.util.concurrent.CountDownLatch delivered = new java.util.concurrent.CountDownLatch(1);
        support.requestRender(null, "```dataview\nLIST\n```", true, rendered -> delivered.countDown());
        assertTrue(delivered.await(5, java.util.concurrent.TimeUnit.SECONDS), "renders while running");

        support.shutdown();
        java.util.concurrent.atomic.AtomicInteger after = new java.util.concurrent.atomic.AtomicInteger();
        support.requestRender(null, "```dataview\nLIST\n```", true, rendered -> after.incrementAndGet());
        support.requestRender(null, "```dataview\nLIST\n```", false, rendered -> after.incrementAndGet());
        Thread.sleep(500);
        assertEquals(0, after.get(), "nothing is rendered or delivered after shutdown");
    }
}
