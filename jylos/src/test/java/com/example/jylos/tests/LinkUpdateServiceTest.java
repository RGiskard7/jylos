package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.LinkUpdateService;
import com.example.jylos.service.NoteService;
import com.example.jylos.service.NoteTitleIndex;
import com.example.jylos.util.CanvasModel;

/**
 * After a note or a file of a folder vault is renamed or moved, the notes and canvases that
 * linked to it are found and written again pointing to it: the text, the properties and the
 * cards; nothing else of them changes, and the files that did not link to it are not written.
 */
class LinkUpdateServiceTest {

    @TempDir
    Path vault;
    private NoteService notes;
    private LinkUpdateService updates;

    @BeforeEach
    void setUp() throws Exception {
        Files.createDirectories(vault.resolve("Notes"));
        write("Plan.md", "# Plan\n\n## Second\n");
        write("Notes/Ref.md", "---\n# kept as written\nrelated: \"[[Plan]]\"\nother: \"[[Other]]\"\n---\n\nSee [[Plan#Second|it]].\n");
        write("Other.md", "Nothing about it: [[Notes/Ref]]\n");
        write("Board.canvas", "{\"nodes\":["
                + "{\"id\":\"f\",\"type\":\"file\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"file\":\"Plan.md\"},"
                + "{\"id\":\"g\",\"type\":\"group\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"background\":\"banner.png\"},"
                + "{\"id\":\"t\",\"type\":\"text\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"text\":\"[[Plan]]\"}"
                + "],\"edges\":[]}");
        Files.write(vault.resolve("banner.png"), new byte[] {1});
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        updates = new LinkUpdateService(notes);
    }

    @Test
    void theFilesThatLinkedARenamedNoteAreFoundAndPointToItAgain() throws Exception {
        String other = read("Other.md");
        Note plan = notes.getNoteById("Plan.md").orElseThrow();
        plan.setTitle("Plan v2");
        notes.updateNote(plan);
        Map<String, String> moves = Map.of("Plan.md", "Plan v2.md");

        assertEquals(List.of("Board.canvas", "Notes/Ref.md"), updates.affected(moves));
        assertEquals(List.of("Board.canvas", "Notes/Ref.md"), updates.update(moves));

        assertEquals("---\n# kept as written\nrelated: '[[Plan v2]]'\nother: \"[[Other]]\"\n---\n\nSee [[Plan v2#Second|it]].\n",
                read("Notes/Ref.md"));
        List<CanvasModel.CanvasNode> cards = CanvasModel.parse(read("Board.canvas")).nodes();
        assertEquals(List.of("Plan v2.md", "banner.png", "[[Plan v2]]"),
                List.of(cards.get(0).file(), cards.get(1).background(), cards.get(2).text()));
        assertEquals(other, read("Other.md"));
        assertEquals(List.of(), updates.affected(moves), "nothing is left to update");
    }

    @Test
    void aMovedFileIsFoundAgainByTheCanvasThatShowsIt() throws Exception {
        Files.createDirectories(vault.resolve("img"));
        Files.move(vault.resolve("banner.png"), vault.resolve("img/back.png"));
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        updates = new LinkUpdateService(notes);

        assertEquals(List.of("Board.canvas"), updates.update(Map.of("banner.png", "img/back.png")));

        assertEquals("img/back.png", CanvasModel.parse(read("Board.canvas")).nodes().get(1).background());
    }

    @Test
    void nothingMovedOrAMoveNoLinkCaresAboutWritesNothing() throws Exception {
        assertEquals(List.of(), updates.update(Map.of()));
        Files.move(vault.resolve("Other.md"), vault.resolve("Notes/Other.md"));
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        updates = new LinkUpdateService(notes);

        assertEquals(List.of(), updates.update(Map.of("Other.md", "Notes/Other.md")),
                "[[Other]] still finds it by its name");
    }

    /** A note moved deeper gets its relative links back, though none of them led to a moved file. */
    @Test
    void aMovedNoteGetsItsRelativeLinksBack() throws Exception {
        write("Notes/Rel.md", "Up to [the plan](../Plan.md).\n");
        Files.createDirectories(vault.resolve("Notes/Deep"));
        Files.move(vault.resolve("Notes/Rel.md"), vault.resolve("Notes/Deep/Rel.md"));
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        updates = new LinkUpdateService(notes);

        assertEquals(List.of("Notes/Deep/Rel.md"), updates.update(Map.of("Notes/Rel.md", "Notes/Deep/Rel.md")));

        assertEquals("Up to [the plan](../../Plan.md).\n", read("Notes/Deep/Rel.md"));
    }

    /** The vault as it is now decides, even when the warm index still has the folder's old name. */
    @Test
    void aRenamedFolderIsFollowedEvenWithAWarmIndexThatHasNotSeenIt() throws Exception {
        write("ByName.md", "Just [[Ref]].\n");
        FolderDAOFileSystem folderDAO = new FolderDAOFileSystem(vault.toString());
        NoteDAOFileSystem noteDAO = new NoteDAOFileSystem(vault.toString());
        notes = new NoteService(noteDAO, folderDAO);
        updates = new LinkUpdateService(notes);
        NoteTitleIndex index = NoteTitleIndex.getInstance();
        try {
            index.wire(notes, null);
            notes.setNoteTitleIndex(index);
            assertEquals("Notes/Ref.md", notes.linkIndex().pathOf("Notes/Ref.md"));
            new FolderService(folderDAO, noteDAO, null, null).renameFolder(folderDAO.getFolderById("Notes"), "Apuntes");

            assertEquals(List.of("Other.md"), updates.update(Map.of("Notes/Ref.md", "Apuntes/Ref.md")));

            assertEquals("Nothing about it: [[Apuntes/Ref]]\n", read("Other.md"));
            assertEquals("Just [[Ref]].\n", read("ByName.md"), "[[Ref]] still finds it by its name");
        } finally {
            index.shutdown();
        }
    }

    private void write(String name, String text) throws Exception {
        Files.writeString(vault.resolve(name), text, StandardCharsets.UTF_8);
    }

    private String read(String name) throws Exception {
        return Files.readString(vault.resolve(name), StandardCharsets.UTF_8);
    }
}
