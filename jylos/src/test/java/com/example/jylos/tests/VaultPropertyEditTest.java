package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;

/**
 * Changing a property of a note (from the properties panel, a base or a plugin) writes that
 * property only: the others stay as the user wrote them, with their comments, quotes, order,
 * style ({@code [a, b]} or one per line) and line ends. A list written in one line stays in one
 * line; a property added goes at the end, one taken out goes with its lines.
 */
class VaultPropertyEditTest {

    @TempDir
    Path vault;

    private static final String HEAD = """
            ---
            # Ficha del libro
            autor: 'Frank Herbert'   # el autor
            tags: [libro, scifi]
            paginas: 600
            lista:
                - a
                - b
            nota: |
              línea uno
              línea dos
            fin: "sí"
            ---

            """;

    private String file(String name) throws Exception {
        return Files.readString(vault.resolve(name), StandardCharsets.UTF_8);
    }

    private Note write(String content) throws Exception {
        Files.writeString(vault.resolve("Nota.md"), content, StandardCharsets.UTF_8);
        return new NoteDAOFileSystem(vault.toString()).getNoteById("Nota.md");
    }

    private void save(Note note) {
        new NoteDAOFileSystem(vault.toString()).updateNote(note);
    }

    private void setProperty(Note note, String key, String value) {
        Map<String, String> custom = new LinkedHashMap<>(note.getCustomProperties());
        custom.put(key, value);
        note.setCustomProperties(custom);
    }

    @Test
    void aChangedPropertyIsTheOnlyOneWritten() throws Exception {
        Note note = write(HEAD + "texto\n");
        setProperty(note, "paginas", "610");
        save(note);

        assertEquals(HEAD.replace("paginas: 600", "paginas: 610") + "texto\n", file("Nota.md"));
    }

    @Test
    void aValueOverLinesIsReplacedWithItsLines() throws Exception {
        Note note = write(HEAD + "texto\n");
        setProperty(note, "lista", "[a, b, c]");
        save(note);
        assertEquals(HEAD.replace("lista:\n    - a\n    - b\n", "lista:\n  - a\n  - b\n  - c\n") + "texto\n",
                file("Nota.md"));

        Note again = new NoteDAOFileSystem(vault.toString()).getNoteById("Nota.md");
        setProperty(again, "nota", "otra");
        save(again);
        assertEquals(HEAD.replace("lista:\n    - a\n    - b\n", "lista:\n  - a\n  - b\n  - c\n")
                .replace("nota: |\n  línea uno\n  línea dos\n", "nota: otra\n") + "texto\n", file("Nota.md"));
    }

    @Test
    void aListInOneLineStaysInOneLine() throws Exception {
        Note note = write(HEAD + "texto\n");
        note.addTag(new Tag("nuevo"));
        save(note);

        assertEquals(HEAD.replace("tags: [libro, scifi]", "tags: [libro, scifi, nuevo]") + "texto\n", file("Nota.md"));
    }

    @Test
    void aPropertyAddedGoesAtTheEndAndOneTakenOutGoesWithItsLines() throws Exception {
        Note note = write(HEAD + "texto\n");
        setProperty(note, "estado", "leído");
        save(note);
        assertEquals(HEAD.replace("fin: \"sí\"\n", "fin: \"sí\"\nestado: leído\n") + "texto\n", file("Nota.md"));

        Note again = new NoteDAOFileSystem(vault.toString()).getNoteById("Nota.md");
        Map<String, String> custom = new LinkedHashMap<>(again.getCustomProperties());
        custom.remove("lista");
        again.setCustomProperties(custom);
        save(again);
        assertEquals(HEAD.replace("fin: \"sí\"\n", "fin: \"sí\"\nestado: leído\n")
                .replace("lista:\n    - a\n    - b\n", "") + "texto\n", file("Nota.md"));
    }

    @Test
    void windowsLineEndsStay() throws Exception {
        String crlf = HEAD.replace("\n", "\r\n");
        Note note = write(crlf + "texto\r\n");
        setProperty(note, "lista", "[x]");
        setProperty(note, "nuevo", "1");
        save(note);

        assertEquals(crlf.replace("lista:\r\n    - a\r\n    - b\r\n", "lista:\r\n  - x\r\n")
                .replace("fin: \"sí\"\r\n", "fin: \"sí\"\r\nnuevo: 1\r\n") + "texto\r\n", file("Nota.md"));
    }

    /** Properties written all in one line ({@code {a: 1}}) are written again, one a line, with their values. */
    @Test
    void propertiesWrittenInOneLineAreWrittenAgain() throws Exception {
        Note note = write("---\n{autor: Herbert, paginas: 600}\n---\ntexto\n");
        setProperty(note, "paginas", "610");
        save(note);

        assertEquals("---\nautor: Herbert\npaginas: 610\n---\ntexto\n", file("Nota.md"));
        Note reread = new NoteDAOFileSystem(vault.toString()).getNoteById("Nota.md");
        assertEquals(List.of("Herbert", "610"),
                List.of(reread.getCustomProperties().get("autor"), reread.getCustomProperties().get("paginas")));
    }
}
