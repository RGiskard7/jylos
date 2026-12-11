package com.example.jylos.ui.controller;

import java.nio.file.Path;
import java.util.function.Supplier;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.NoteService;
import com.example.jylos.ui.components.CanvasView;
import com.example.jylos.workspace.CanvasViewStore;

/**
 * Where each canvas was being looked at ({@link CanvasViewStore}): a canvas opens there, keeps
 * it as it is moved, and the view follows the canvas when it, or a folder holding it, is
 * renamed or moved in the app.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class CanvasViewSupport {

    /** Made when first needed: the app's data folder is known by then. */
    private CanvasViewStore store;
    private Runnable following = () -> { };

    /** The views kept, in the app's data. */
    synchronized CanvasViewStore store() {
        if (store == null) {
            store = new CanvasViewStore();
        }
        return store;
    }

    /** Follows the files and folders of the vault of {@code notes}, instead of the vault before. */
    void follow(NoteService notes, FolderService folders, EventBus bus) {
        stop();
        following = follow(store(), notes, folders, bus);
    }

    /** Stops following the vault. */
    void stop() {
        following.run();
        following = () -> { };
    }

    /**
     * Opens {@code view} where its canvas was left, and keeps in {@code store} where it is looked
     * at, under the canvas's path at the time ({@code path}: a rename while it is open moves it).
     * Nothing is kept without a store.
     */
    static void keep(CanvasViewStore store, CanvasView view, Supplier<Path> path) {
        if (store == null || view == null) {
            return;
        }
        store.get(path.get()).ifPresent(view::showView);
        view.setOnViewChanged(seen -> store.put(path.get(), seen));
    }

    /**
     * Follows the files and folders of the vault of {@code notes} renamed or moved in the app,
     * until the returned action is run. Nothing to follow for a storage without files.
     */
    static Runnable follow(CanvasViewStore store, NoteService notes, FolderService folders, EventBus bus) {
        Path root = notes != null ? notes.getStorageRoot().orElse(null) : null;
        if (store == null || root == null || bus == null) {
            return () -> { };
        }
        EventBus.Subscription saved = bus.subscribe(NoteEvents.NoteSavedEvent.class, event -> {
            Note note = event.getNote();
            String before = event.getPreviousNoteId();
            if (note != null && note.getId() != null && before != null) {
                store.moved(root.resolve(before), root.resolve(note.getId()));
            }
        });
        Runnable unfollow = folders != null
                ? folders.addFolderMovedListener((from, to) -> store.moved(root.resolve(from), root.resolve(to)))
                : () -> { };
        return () -> {
            saved.cancel();
            unfollow.run();
        };
    }
}
