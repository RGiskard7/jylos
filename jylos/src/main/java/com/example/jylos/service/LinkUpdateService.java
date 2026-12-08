package com.example.jylos.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.models.Note;
import com.example.jylos.util.AttachmentType;

/**
 * Keeps a folder vault's links pointing where they did when its files are renamed or moved:
 * finds the notes and canvases that linked to a file that moved (or that moved themselves)
 * and writes them again with those links pointing to it (see {@link LinkUpdates}): a note's
 * text and its properties, a canvas's cards, backgrounds and text cards. Works after the
 * moves are done, from the vault as it is then. Private notes are left as they are.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
public final class LinkUpdateService {

    private static final Logger logger = LoggerConfig.getLogger(LinkUpdateService.class);

    private final NoteService notes;

    public LinkUpdateService(NoteService notes) {
        this.notes = notes;
    }

    /**
     * The notes and canvases that {@link #update} would write after {@code moves} (old path to
     * new path, as the vault names them), by path; none outside a folder vault.
     */
    public List<String> affected(Map<String, String> moves) {
        return changes(moves).stream().map(Change::id).toList();
    }

    /**
     * Writes again the notes and canvases whose links {@code moves} left pointing elsewhere,
     * and returns their paths. A file that cannot be read or written is skipped (and logged);
     * the others are written.
     */
    public List<String> update(Map<String, String> moves) {
        List<String> written = new ArrayList<>();
        for (Change change : changes(moves)) {
            try {
                Note note = notes.getNoteById(change.id()).orElse(null);
                if (note == null) {
                    continue;
                }
                note.setContent(change.text());
                notes.updateNote(note);
                written.add(change.id());
            } catch (RuntimeException e) {
                logger.warning("Could not update the links of " + change.id() + ": " + e.getMessage());
            }
        }
        return written;
    }

    /** A file to write again: its path and its whole new text. */
    private record Change(String id, String text) {
    }

    private List<Change> changes(Map<String, String> moves) {
        if (moves == null || moves.isEmpty() || notes.getStorageRoot().isEmpty()) {
            return List.of();
        }
        // Built from the listing as it is now: the warm index may not have seen a folder renamed.
        List<Note> all = notes.getAllNotes();
        LinkUpdates.Vault vault = notes.buildLinkIndex(all).afterMoves(moves);
        List<Change> out = new ArrayList<>();
        for (Note listed : all) {
            String id = listed == null ? null : listed.getId();
            if (id == null || listed.isPrivate() || !mayLinkToAMove(listed, vault)) {
                continue;
            }
            AttachmentType type = AttachmentType.fromName(id);
            boolean canvas = type == AttachmentType.CANVAS;
            if (!canvas && !id.toLowerCase(Locale.ROOT).endsWith(".md")) {
                continue;
            }
            Optional<String> text = fileText(id);
            if (text.isEmpty()) {
                continue;
            }
            String updated = canvas ? LinkUpdates.rewriteCanvas(text.get(), id, vault)
                    : LinkUpdates.rewriteMarkdown(text.get(), id, vault);
            if (updated != null && !updated.equals(text.get())) {
                out.add(new Change(id, updated));
            }
        }
        out.sort((a, b) -> a.id().compareToIgnoreCase(b.id()));
        return out;
    }

    /**
     * Whether a listed note may have a link to one of the files that moved: it moved itself,
     * one of the links the vault listed for it reached a moved file, or its links are unknown.
     */
    private static boolean mayLinkToAMove(Note listed, LinkUpdates.Vault vault) {
        String path = listed.getId();
        String before = vault.formerPath(path);
        if (!before.equals(path)) {
            return true;
        }
        List<String> links = listed.getLinkTargets();
        List<String> files = listed.getFileLinkTargets();
        if (links == null || files == null) {
            return true;
        }
        for (List<String> some : List.of(links, files)) {
            for (String link : some) {
                if (vault.before().resolve(link, before).filter(vault.moves()::containsKey).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The whole text of a file of the vault, properties included, or empty when it cannot be read. */
    private Optional<String> fileText(String id) {
        Optional<Path> file = notes.getNoteFilePath(id);
        if (file.isEmpty() || !Files.isRegularFile(file.get())) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readString(file.get(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            logger.warning("Could not read " + id + " to update its links: " + e.getMessage());
            return Optional.empty();
        }
    }
}
