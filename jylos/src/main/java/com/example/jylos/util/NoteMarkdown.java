package com.example.jylos.util;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.PreviewContext;
import com.example.jylos.service.LinkIndex;
import com.example.jylos.service.NoteService;

/**
 * Markdown drawn as the reading view draws it, written in a given note of the vault: links
 * resolve from that note, embedded notes are found by path from it, and images beside it are
 * inlined. The reading view and {@code PluginContext.renderMarkdown} share it, so a plugin
 * draws exactly what the page around it does.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
public final class NoteMarkdown {

    private NoteMarkdown() {
    }

    /**
     * The body HTML of {@code markdown} written in {@code source}: formatting, {@code #tags}
     * as links, links to the vault's notes, embeds (with their cycles and depth bounded) and
     * images. What plugins add to the reading view is not run on it.
     *
     * @param notes    the vault, or {@code null} to draw the Markdown alone
     * @param markdown the text (may be {@code null})
     * @param source   the note it is written in, or {@code null}
     * @param dark     whether the page around it is dark, for the colour of emoji
     */
    public static String renderBody(NoteService notes, String markdown, Note source, boolean dark) {
        if (markdown == null) {
            return "";
        }
        return MarkdownPreview.renderBody(markdown, dark, true, options(notes, source, dark));
    }

    /** What the reading view needs to draw a note of the vault, without the page's own settings. */
    public static MarkdownPreview.PreviewOptions options(NoteService notes, Note source, boolean dark) {
        LinkIndex links = notes != null ? notes.linkIndex() : null;
        return new MarkdownPreview.PreviewOptions(baseDir(notes, source), link -> embedContent(notes, link, source),
                new PreviewContext(source, dark), false, 0, containmentRoot(notes), links, null)
                .withImageLocator(imageLocator(notes, source != null ? source.getId() : null));
    }

    /** The Markdown of an embedded note: its link as written, resolved by path from {@code source}. */
    public static String embedContent(NoteService notes, String link, Note source) {
        if (notes == null || link == null || link.isBlank()) {
            return null;
        }
        return notes.resolveLink(link, source != null ? source.getId() : null)
                .flatMap(note -> notes.getNoteById(note.getId()))
                .map(Note::getContent)
                .orElse(null);
    }

    /** Finds an image not where its path says by its name: in the note's folder first, else in the vault. */
    public static Function<String, Optional<Path>> imageLocator(NoteService notes, String noteId) {
        return name -> notes != null ? notes.resolveAttachmentPath(name, noteId) : Optional.empty();
    }

    /** The folder of the note, where its relative image paths start; {@code null} without a file. */
    public static Path baseDir(NoteService notes, Note note) {
        if (notes == null || note == null || note.getId() == null) {
            return null;
        }
        return notes.getNoteFilePath(note.getId()).map(Path::getParent).orElse(null);
    }

    /**
     * Bound of the local images a note may inline: the vault root; {@code null} (SQLite)
     * contains the lookup to the note's own folder.
     */
    public static Path containmentRoot(NoteService notes) {
        return notes != null ? notes.getStorageRoot().orElse(null) : null;
    }
}
