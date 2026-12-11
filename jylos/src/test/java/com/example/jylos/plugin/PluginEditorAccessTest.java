package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

import com.example.jylos.data.models.Note;

/**
 * {@link PluginContext#getOpenNote} and {@link PluginContext#insertText}: a plugin's command
 * knows the note open in the editor and writes at its cursor, through what the window gives
 * the plugin manager; without a window, there is none and nothing is written.
 */
class PluginEditorAccessTest {

    private static Plugin plugin(String id, List<PluginContext> contexts) {
        return new Plugin() {
            @Override
            public String getId() {
                return id;
            }

            @Override
            public String getName() {
                return id;
            }

            @Override
            public String getVersion() {
                return "1.0.0";
            }

            @Override
            public void initialize(PluginContext context) {
                contexts.add(context);
            }

            @Override
            public void shutdown() {
            }
        };
    }

    @Test
    void aPluginSeesTheOpenNoteAndWritesAtTheCursor() throws Exception {
        Preferences node = Preferences.userRoot().node("jylos-test-editor-access-" + System.nanoTime());
        try {
            PluginManager manager = new PluginManager(null, null, null, null, null, null, null, null, null, null,
                    null, note -> {
                    }, null, null, null);
            manager.usePreferences(node);
            Note open = new Note("Lecturas", "texto");
            open.setId("Lecturas.md");
            List<String> written = new ArrayList<>();
            manager.setOpenNote(() -> open);
            manager.setTextInserter(text -> written.add(text));
            List<PluginContext> contexts = new ArrayList<>();
            manager.registerPlugin(plugin("editor-access", contexts));
            manager.initializeAll();
            PluginContext context = contexts.get(0);

            assertEquals(Optional.of(open), context.getOpenNote());
            assertTrue(context.insertText("![[Libros.base]]"));
            assertEquals(List.of("![[Libros.base]]"), written);
        } finally {
            node.removeNode();
        }
    }

    @Test
    void withNoEditorThereIsNoNoteAndNothingIsWritten() {
        PluginContext context = new PluginContext("solo", null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null);

        assertEquals(Optional.empty(), context.getOpenNote());
        assertFalse(context.insertText("x"));
    }

    @Test
    void anEditorThatTakesNothingSaysSo() throws Exception {
        Preferences node = Preferences.userRoot().node("jylos-test-editor-access-" + System.nanoTime());
        try {
            PluginManager manager = new PluginManager(null, null, null, null, null, null, null, null, null, null,
                    null, note -> {
                    }, null, null, null);
            manager.usePreferences(node);
            manager.setTextInserter(text -> false);
            List<PluginContext> contexts = new ArrayList<>();
            manager.registerPlugin(plugin("editor-access", contexts));
            manager.initializeAll();

            assertFalse(contexts.get(0).insertText("x"), "no note open for editing");
        } finally {
            node.removeNode();
        }
    }
}
