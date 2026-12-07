package com.example.jylos.ui.controller;

import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.CanvasReferences;
import com.example.jylos.service.NoteService;
import com.example.jylos.ui.components.CanvasView;
import com.example.jylos.util.AttachmentType;

/**
 * Creates the note a canvas text card is converted into (Convert to note): next to the canvas,
 * with the card's text; a name already taken gets a number. Gives the path the card names the
 * note by, or {@code null} after telling {@code onFailure} why it could not.
 */
final class CanvasNoteSupport implements BiFunction<String, String, String> {

    private static final Logger logger = LoggerConfig.getLogger(CanvasNoteSupport.class);

    private final NoteService notes;
    private final CanvasReferences refs;
    private final String folderPrefix;
    private final Consumer<Note> onCreated;
    private final Consumer<String> onFailure;

    /**
     * @param canvasId  the canvas's id in the vault ({@code Folder/Board.canvas})
     * @param onCreated told of each note created
     * @param onFailure told the name asked for when the note cannot be created
     */
    CanvasNoteSupport(NoteService notes, CanvasReferences refs, String canvasId,
            Consumer<Note> onCreated, Consumer<String> onFailure) {
        this.notes = notes;
        this.refs = refs;
        String id = canvasId != null ? canvasId : "";
        this.folderPrefix = id.substring(0, id.lastIndexOf('/') + 1);
        this.onCreated = onCreated;
        this.onFailure = onFailure;
    }

    /**
     * Lets the canvas {@code view} of the file {@code path} convert its text cards into notes
     * (through a {@link CanvasNoteSupport} with these arguments) and name its exported pictures
     * after the canvas.
     */
    static void attach(CanvasView view, Path path, NoteService notes, CanvasReferences refs, String canvasId,
            Consumer<Note> onCreated, Consumer<String> onFailure) {
        view.setExportName(path.getFileName().toString().replaceFirst("\\.canvas$", ""));
        view.setNoteCreator(new CanvasNoteSupport(notes, refs, canvasId, onCreated, onFailure));
    }

    @Override
    public String apply(String name, String text) {
        if (AttachmentType.isAttachment(name)) { // "x.pdf" would become an attachment, not a note
            onFailure.accept(name);
            return null;
        }
        try {
            Note created = notes.createNote(new Note(folderPrefix + name, name, text));
            onCreated.accept(created);
            return refs.refOfNote(created.getId());
        } catch (RuntimeException e) {
            logger.warning("Could not create the note of a canvas card: " + e.getMessage());
            onFailure.accept(name);
            return null;
        }
    }
}
