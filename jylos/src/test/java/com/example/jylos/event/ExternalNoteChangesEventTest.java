package com.example.jylos.event;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.example.jylos.event.events.NoteEvents;

/**
 * A plugin that listens for changes made outside the editor reads which notes changed from the
 * event itself, with types of the plugin API only (the app's own {@code ExternalChanges} is
 * internal and a plugin cannot load it).
 */
class ExternalNoteChangesEventTest {

    @Test
    void tellsAPluginWhichNotesChanged() {
        NoteEvents.ExternalNoteChangesEvent event = new NoteEvents.ExternalNoteChangesEvent(
                Set.of("New.md"), Set.of("Edited.md"), Set.of("Gone.md", "Old.md"), true, Map.of("Old.md", "Moved/Old.md"));
        assertEquals(Set.of("New.md"), event.getCreated());
        assertEquals(Set.of("Edited.md"), event.getChanged());
        assertEquals(Set.of("Gone.md", "Old.md"), event.getDeleted());
        assertEquals(Map.of("Old.md", "Moved/Old.md"), event.getRenamed());
    }
}
