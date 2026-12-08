package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.VaultSettings;
import com.example.jylos.data.models.VaultSettings.LinkUpdate;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.LinkUpdateService;
import com.example.jylos.service.NoteService;

/**
 * After a file or a folder is renamed or moved in the app, the links that led to it are
 * updated as the vault's setting says: asking first (and remembering the answer when asked
 * to), always, or never; the notes written are announced, and the status bar says how many.
 */
class LinkUpdateSupportTest {

    @TempDir
    Path vault;
    private NoteService notes;
    private AtomicReference<VaultSettings> settings;
    private List<String> asked;
    private LinkUpdateSupport.Answer answer;
    private List<Set<String>> announced;
    private List<String> status;
    private LinkUpdateSupport support;

    @BeforeEach
    void setUp() throws Exception {
        Files.createDirectories(vault.resolve("Notes"));
        write("Plan.md", "# Plan");
        write("Notes/Ref.md", "See [[Plan]].");
        write("Other.md", "Read [[Notes/Ref]].");
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        settings = new AtomicReference<>(VaultSettings.defaults());
        asked = new ArrayList<>();
        answer = new LinkUpdateSupport.Answer(true, false);
        announced = new ArrayList<>();
        status = new ArrayList<>();
        support = new LinkUpdateSupport(new LinkUpdateService(notes), notes, settings::get, settings::set,
                (what, files) -> {
                    asked.add(what + " " + files);
                    return answer;
                }, announced::add, status::add, key -> key, Runnable::run, Runnable::run, flush -> { });
    }

    @Test
    void askedTheLinksToARenamedNoteAreUpdated() throws Exception {
        rename("Plan.md", "Plan v2");

        support.noteMoved("Plan.md", "Plan v2.md");
        support.flush();

        assertEquals(List.of("Plan v2 1"), asked);
        assertEquals("See [[Plan v2]].", read("Notes/Ref.md"));
        assertEquals(List.of(Set.of("Notes/Ref.md")), announced);
        assertEquals(List.of("links.updated"), status);
    }

    @Test
    void notUpdatingLeavesTheLinksAndRememberingKeepsTheAnswer() throws Exception {
        rename("Plan.md", "Plan v2");
        answer = new LinkUpdateSupport.Answer(false, true);

        support.noteMoved("Plan.md", "Plan v2.md");
        support.flush();

        assertEquals("See [[Plan]].", read("Notes/Ref.md"));
        assertEquals(LinkUpdate.NEVER, settings.get().linkUpdate());
        assertEquals(List.of(), announced);

        rename("Notes/Ref.md", "Ref v2");
        support.noteMoved("Notes/Ref.md", "Notes/Ref v2.md");
        support.flush();
        assertEquals(1, asked.size(), "never is not asked again");
        assertEquals("Read [[Notes/Ref]].", read("Other.md"), "never is never updated either");
    }

    @Test
    void alwaysUpdatesWithoutAskingAndNothingToUpdateAsksNothing() throws Exception {
        settings.set(settings.get().withLinkUpdate(LinkUpdate.ALWAYS));
        rename("Plan.md", "Plan v2");

        support.noteMoved("Plan.md", "Plan v2.md");
        support.flush();
        assertEquals("See [[Plan v2]].", read("Notes/Ref.md"));

        settings.set(settings.get().withLinkUpdate(LinkUpdate.ASK));
        rename("Other.md", "Another");
        support.noteMoved("Other.md", "Another.md");
        support.flush();
        assertEquals(List.of(), asked, "no link led to Other");
    }

    @Test
    void aRenamedFolderTakesTheLinksToTheNotesInIt() throws Exception {
        FolderService folders = new FolderService(new FolderDAOFileSystem(vault.toString()),
                new NoteDAOFileSystem(vault.toString()), null, null);
        folders.setFolderMovedListener(support::folderMoved);
        folders.renameFolder(new FolderDAOFileSystem(vault.toString()).getFolderById("Notes"), "Apuntes");
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        support = new LinkUpdateSupport(new LinkUpdateService(notes), notes, settings::get, settings::set,
                (what, files) -> {
                    asked.add(what + " " + files);
                    return answer;
                }, announced::add, status::add, key -> key, Runnable::run, Runnable::run, flush -> { });
        support.folderMoved("Notes", "Apuntes");

        support.flush();

        assertEquals(List.of("Apuntes 1"), asked);
        assertEquals("Read [[Apuntes/Ref]].", read("Other.md"));
    }

    private void rename(String id, String title) {
        Note note = notes.getNoteById(id).orElseThrow();
        note.setTitle(title);
        notes.updateNote(note);
    }

    private void write(String name, String text) throws Exception {
        Files.writeString(vault.resolve(name), text, StandardCharsets.UTF_8);
    }

    private String read(String name) throws Exception {
        return Files.readString(vault.resolve(name), StandardCharsets.UTF_8);
    }
}
