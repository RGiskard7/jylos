package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.CanvasReferences;
import com.example.jylos.service.NoteService;

/** The note a canvas card is converted into (Convert to note), created next to its canvas. */
class CanvasNoteSupportTest {

    @TempDir
    Path vault;

    private NoteService notes() {
        return new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
    }

    @Test
    void theNoteIsWrittenNextToTheCanvasWithTheCardsTextAndTheCardGetsItsPath() throws Exception {
        Files.createDirectories(vault.resolve("Boards"));
        Files.writeString(vault.resolve("Boards/Board.canvas"), "{\"nodes\":[],\"edges\":[]}");
        NoteService notes = notes();
        List<String> created = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        CanvasNoteSupport creator = new CanvasNoteSupport(notes, new CanvasReferences(notes, vault),
                "Boards/Board.canvas", n -> created.add(n.getId()), failures::add);

        String first = creator.apply("My idea", "# My idea\n\nThe text of the card.");
        String again = creator.apply("My idea", "Another card");

        assertEquals(List.of("Boards/My idea.md", "Boards/My idea (1).md"), List.of(first, again));
        assertEquals(List.of("Boards/My idea.md", "Boards/My idea (1).md"), created);
        assertEquals(List.of(), failures);
        assertEquals("# My idea\n\nThe text of the card.",
                bodyOf(Files.readString(vault.resolve("Boards/My idea.md"), StandardCharsets.UTF_8)));
        assertEquals("Another card",
                bodyOf(Files.readString(vault.resolve("Boards/My idea (1).md"), StandardCharsets.UTF_8)));
    }

    @Test
    void aCanvasAtTheRootPutsTheNoteAtTheRoot() throws Exception {
        Files.writeString(vault.resolve("Board.canvas"), "{\"nodes\":[],\"edges\":[]}");
        NoteService notes = notes();
        CanvasNoteSupport creator = new CanvasNoteSupport(notes, new CanvasReferences(notes, vault),
                "Board.canvas", n -> { }, m -> { });

        assertEquals("Root idea.md", creator.apply("Root idea", "text"));
        assertEquals(true, Files.isRegularFile(vault.resolve("Root idea.md")));
    }

    @Test
    void aNameThatWouldMakeAnAttachmentIsRefusedAndNothingIsWritten() throws Exception {
        Files.writeString(vault.resolve("Board.canvas"), "{\"nodes\":[],\"edges\":[]}");
        NoteService notes = notes();
        List<Note> created = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        CanvasNoteSupport creator = new CanvasNoteSupport(notes, new CanvasReferences(notes, vault),
                "Board.canvas", created::add, failures::add);

        String ref = creator.apply("report.pdf", "text");

        assertEquals(null, ref);
        assertEquals(List.of(), created);
        assertEquals(1, failures.size());
        assertEquals(false, Files.exists(vault.resolve("report.pdf")));
    }

    /** The file's text without a frontmatter block, if the vault writes one. */
    private static String bodyOf(String file) {
        if (file.startsWith("---\n")) {
            int end = file.indexOf("\n---\n", 4);
            return file.substring(end + 5).strip();
        }
        return file.strip();
    }
}
