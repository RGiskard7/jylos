package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.NoteService;

/**
 * {@link PluginContext#registerFileView}: a plugin draws a kind of file of the vault where a
 * note embeds it ({@code ![[Libros.base]]}, {@code ![[Libros.base#Vista]]}), in the reading view,
 * in what {@link PluginContext#renderMarkdown} draws and in the editor's embeds; the drawing
 * goes when the plugin does.
 */
class PluginFileViewTest {

    @TempDir
    Path vault;

    private final List<FileViewRequest> seen = new ArrayList<>();

    @AfterEach
    void forget() {
        FileViews.unregisterAll("files-a");
        FileViews.unregisterAll("files-b");
    }

    private NoteService notes() throws Exception {
        Files.writeString(vault.resolve("Libros.base"), "views: [tabla]\n", StandardCharsets.UTF_8);
        Files.writeString(vault.resolve("Lecturas.md"), "Mis lecturas\n\n![[Libros.base#Por leer]]\n",
                StandardCharsets.UTF_8);
        return new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
    }

    private static PluginContext context(String id, NoteService notes) {
        return new PluginContext(id, notes, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private FileViewRenderer recording(String mark) {
        return request -> {
            seen.add(request);
            return "<div class=\"" + mark + "\">" + request.content().strip() + "</div>";
        };
    }

    @Test
    void anEmbeddedFileIsDrawnByThePluginForItsExtension() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        plugin.registerFileView("BASE", recording("dibujo"));
        Note host = notes.getNoteById("Lecturas.md").orElseThrow();

        String html = plugin.renderMarkdown(host.getContent(), host, true);

        assertTrue(html.contains("<div class=\"dibujo\">views: [tabla]</div>"), html);
        assertFalse(html.contains("embed-missing"), html);
        assertEquals(1, seen.size());
        FileViewRequest request = seen.get(0);
        assertEquals("Libros.base", request.file());
        assertEquals("Por leer", request.subpath());
        assertEquals("Lecturas.md", request.source().getId(), "the note showing it");
        assertTrue(request.darkTheme());
    }

    @Test
    void withoutASubpathThereIsNone() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        plugin.registerFileView("base", recording("dibujo"));

        plugin.renderMarkdown("![[Libros.base]]", null, false);

        assertEquals(1, seen.size());
        assertNull(seen.get(0).subpath());
        assertFalse(seen.get(0).darkTheme());
    }

    @Test
    void aFileThatIsNotThereIsANotice() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        plugin.registerFileView("base", recording("dibujo"));

        String html = plugin.renderMarkdown("![[Otra.base]]", null, false);

        assertTrue(html.contains("embed-missing"), html);
        assertTrue(seen.isEmpty(), "nothing to draw");
    }

    @Test
    void aViewThatFailsIsANoticeAndTheRestOfThePageStays() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        plugin.registerFileView("base", request -> {
            throw new IllegalStateException("roto");
        });

        String html = plugin.renderMarkdown("antes\n\n![[Libros.base]]\n\ndespués", null, false);

        assertTrue(html.contains("antes") && html.contains("después"), html);
        assertTrue(html.contains("embed-error"), html);
    }

    @Test
    void aViewThatEmbedsItselfStops() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        AtomicInteger calls = new AtomicInteger();
        plugin.registerFileView("base", request -> {
            calls.incrementAndGet();
            return "<p>vuelta</p>" + plugin.renderMarkdown("![[Libros.base]]", null, false);
        });

        String html = plugin.renderMarkdown("![[Libros.base]]", null, false);

        assertTrue(calls.get() >= 1 && calls.get() <= 3, "drawn a few times, not forever: " + calls.get());
        assertTrue(html.contains("embed-too-deep"), html);
    }

    @Test
    void theViewGoesWithThePlugin() throws Exception {
        NoteService notes = notes();
        PluginContext plugin = context("files-a", notes);
        plugin.registerFileView("base", recording("dibujo"));
        assertTrue(FileViews.has("base"));

        plugin.unregisterFileViews();

        assertFalse(FileViews.has("base"));
        String html = plugin.renderMarkdown("![[Libros.base]]", null, false);
        assertFalse(html.contains("dibujo"), html);
    }

    @Test
    void anotherPluginsViewIsLeftAlone() throws Exception {
        NoteService notes = notes();
        context("files-a", notes).registerFileView("base", recording("a"));
        context("files-b", notes).registerFileView("canvas", recording("b"));

        FileViews.unregisterAll("files-a");

        assertFalse(FileViews.has("base"));
        assertTrue(FileViews.has("canvas"));
    }

    @Test
    void aChangeIsHeard() throws Exception {
        NoteService notes = notes();
        AtomicInteger changes = new AtomicInteger();
        Runnable listener = changes::incrementAndGet;
        FileViews.addListener(listener);
        try {
            PluginContext plugin = context("files-a", notes);
            plugin.registerFileView("base", recording("dibujo"));
            plugin.refreshFileViews();
            plugin.unregisterFileViews();
        } finally {
            FileViews.removeListener(listener);
        }
        assertEquals(3, changes.get(), "registered, asked to draw again, removed");
    }

    /** A plugin that forgets to remove its view on shutdown loses it all the same when turned off. */
    @Test
    void turningThePluginOffTakesItsViewAway() throws Exception {
        Preferences node = Preferences.userRoot().node("jylos-test-file-views-" + System.nanoTime());
        try {
            PluginManager manager = new PluginManager(null, null, null, null, null, null, null, null, null, null,
                    null, note -> {
                    }, null, null, null);
            manager.usePreferences(node);
            manager.registerPlugin(new Plugin() {
                @Override
                public String getId() {
                    return "files-a";
                }

                @Override
                public String getName() {
                    return "Files";
                }

                @Override
                public String getVersion() {
                    return "1.0.0";
                }

                @Override
                public void initialize(PluginContext context) {
                    context.registerFileView("base", recording("dibujo"));
                }

                @Override
                public void shutdown() {
                }
            });
            manager.initializeAll();
            assertTrue(FileViews.has("base"), "registered when it starts");

            manager.disablePlugin("files-a");

            assertFalse(FileViews.has("base"));
        } finally {
            node.removeNode();
        }
    }
}
