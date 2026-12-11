package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;
import com.example.jylos.service.NoteService;

/**
 * {@code NoteService.properties}: what a plugin reads as a note's properties, all of them (the
 * ones Jylos keeps in its own fields, such as tags or status, and the rest), by key and in the
 * order they are written.
 */
class NoteServicePropertiesTest {

    private static final NoteService SERVICE = new NoteService(null, null);

    @Test
    void everyPropertyOfTheNoteByKey() {
        Note note = new Note("id.md", "Libro", "Texto");
        note.addTag(new Tag("lectura"));
        note.setStatus("leyendo");
        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("paginas", 320);
        structured.put("autores", List.of("Ana", "Luis"));
        note.setStructuredFrontmatterProperties(structured);

        Map<String, Object> properties = SERVICE.properties(note);

        assertEquals(List.of("lectura"), properties.get("tags"));
        assertEquals("leyendo", properties.get("status"));
        assertEquals(320, properties.get("paginas"));
        assertEquals(List.of("Ana", "Luis"), properties.get("autores"));
    }

    @Test
    void aNoteWithoutPropertiesHasNone() {
        assertTrue(SERVICE.properties(new Note("id.md", "Vacía", "Solo texto")).isEmpty());
        assertTrue(SERVICE.properties(null).isEmpty());
    }
}
