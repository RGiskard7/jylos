package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;

/**
 * A base ({@code .base}) in a vault of folders: listed with the notes, read and written as the
 * text it is, byte for byte, with no frontmatter and nothing of Jylos's in it.
 */
class BaseFileDAOTest {

    /** Comments, quotes and an odd spacing: what a hand-written base has and must keep. */
    private static final String BASE = """
            # Mis libros
            filters:
              and:
                - file.hasTag("libro")   # solo libros
            views:
              - type: table
                name: "Por leer"
                order: [file.name, autor]
            """;

    @TempDir
    Path vault;

    private NoteDAOFileSystem dao;

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(vault.resolve("Libros.base"), BASE, StandardCharsets.UTF_8);
        Files.writeString(vault.resolve("Nota.md"), "texto\n", StandardCharsets.UTF_8);
        dao = new NoteDAOFileSystem(vault.toString());
    }

    @Test
    void aBaseIsListedByItsFileName() {
        Note listed = dao.fetchAllNotes().stream().filter(n -> "Libros.base".equals(n.getId())).findFirst()
                .orElse(null);
        assertNotNull(listed, "the base is listed with the notes");
        assertEquals("Libros.base", listed.getTitle());
        assertTrue(listed.getContent() == null || listed.getContent().isEmpty(),
                "a listing does not read the file");
        assertEquals(2, dao.fetchAllNotes().size());
    }

    @Test
    void aBaseIsReadAsItsText() {
        Note base = dao.getNoteById("Libros.base");
        assertNotNull(base);
        assertEquals(BASE, base.getContent());
        assertTrue(base.isContentComplete());
    }

    @Test
    void aBaseIsWrittenAsItsTextByteForByte() throws Exception {
        Note base = dao.getNoteById("Libros.base");
        String edited = BASE.replace("Por leer", "Leídos") + "  # final\n";
        base.setContent(edited);
        dao.updateNote(base);

        assertEquals(edited, Files.readString(vault.resolve("Libros.base"), StandardCharsets.UTF_8));
        assertEquals(edited, new NoteDAOFileSystem(vault.toString()).getNoteById("Libros.base").getContent());
    }

    @Test
    void anEmptiedBaseIsWrittenEmpty() throws Exception {
        Note base = dao.getNoteById("Libros.base");
        base.setContent("");
        dao.updateNote(base);

        assertEquals("", Files.readString(vault.resolve("Libros.base"), StandardCharsets.UTF_8));
    }

    @Test
    void aMarkOnAListedBaseLeavesItsText() throws Exception {
        Note listed = dao.fetchAllNotes().stream().filter(n -> "Libros.base".equals(n.getId())).findFirst()
                .orElseThrow();
        listed.setFavorite(true);
        dao.updateNote(listed);

        assertEquals(BASE, Files.readString(vault.resolve("Libros.base"), StandardCharsets.UTF_8));
        Note reopened = new NoteDAOFileSystem(vault.toString()).getNoteById("Libros.base");
        assertTrue(reopened.isFavorite(), "the mark is kept outside the file");
        assertFalse(Files.readString(vault.resolve("Libros.base")).contains("favorite"));
    }

    @Test
    void aNewBaseIsWrittenAsGiven() throws Exception {
        String id = dao.createNote(new Note("Nueva.base", BASE));

        assertEquals("Nueva.base", id);
        assertEquals(BASE, Files.readString(vault.resolve("Nueva.base"), StandardCharsets.UTF_8));
    }
}
