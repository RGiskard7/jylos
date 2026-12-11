package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.NoteService;
import com.example.jylos.workspace.CanvasViewStore;
import com.example.jylos.workspace.CanvasViewStore.View;

/** The view kept of a canvas follows it when it, or its folder, is renamed or moved in the app. */
class CanvasViewSupportTest {

    @TempDir
    Path dir;
    private Path vault;
    private CanvasViewStore store;
    private NoteService notes;
    private FolderService folders;
    private Runnable stop = () -> { };

    @BeforeEach
    void setUp() throws Exception {
        vault = dir.resolve("vault");
        Files.createDirectories(vault.resolve("Proj"));
        Files.writeString(vault.resolve("Board.canvas"), "{}");
        Files.writeString(vault.resolve("Proj/Plan.canvas"), "{}");
        store = new CanvasViewStore(dir.resolve("canvas-views.json"));
        store.put(vault.resolve("Board.canvas"), new View(1, 2, 1));
        store.put(vault.resolve("Proj/Plan.canvas"), new View(3, 4, 2));
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        folders = new FolderService(new FolderDAOFileSystem(vault.toString()), new NoteDAOFileSystem(vault.toString()),
                null, null);
        stop = CanvasViewSupport.follow(store, notes, folders, EventBus.getInstance());
    }

    @AfterEach
    void tearDown() {
        stop.run();
    }

    private Optional<View> at(String path) {
        return new CanvasViewStore(dir.resolve("canvas-views.json")).get(vault.resolve(path));
    }

    private static void saved(String id, String previousId) {
        EventBus.getInstance().publishSync(new NoteEvents.NoteSavedEvent(new Note(id, "x", "{}"), previousId));
    }

    @Test
    void aRenamedCanvasKeepsItsView() {
        saved("Archivo/Tablero.canvas", "Board.canvas");

        assertEquals(List.of(Optional.empty(), Optional.of(new View(1, 2, 1))),
                List.of(at("Board.canvas"), at("Archivo/Tablero.canvas")));
    }

    @Test
    void aSaveThatMovesNothingLeavesTheViewsAlone() {
        saved("Board.canvas", null);
        saved("Board.canvas", "Board.canvas");

        assertEquals(Optional.of(new View(1, 2, 1)), at("Board.canvas"));
    }

    @Test
    void theCanvasesOfARenamedFolderKeepTheirViews() throws Exception {
        folders.renameFolder(new FolderDAOFileSystem(vault.toString()).getFolderById("Proj"), "Proyecto");

        assertEquals(List.of(Optional.empty(), Optional.of(new View(3, 4, 2)), Optional.of(new View(1, 2, 1))),
                List.of(at("Proj/Plan.canvas"), at("Proyecto/Plan.canvas"), at("Board.canvas")));
    }

    @Test
    void afterStoppingNothingIsFollowed() {
        stop.run();
        stop = () -> { };

        saved("Tablero.canvas", "Board.canvas");

        assertEquals(List.of(Optional.of(new View(1, 2, 1)), Optional.empty()),
                List.of(at("Board.canvas"), at("Tablero.canvas")));
    }
}
