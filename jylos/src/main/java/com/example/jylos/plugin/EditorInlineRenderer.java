package com.example.jylos.plugin;

import com.example.jylos.data.models.Note;

/**
 * Renders a span of inline code into HTML shown in its place in the editor's Live Preview,
 * as {@link EditorBlockRenderer} does for fenced blocks: {@code `= this.file.name`} shows its
 * value while the cursor is elsewhere, and its source while the cursor is in it.
 *
 * <p>Called on a background thread with the same rules as {@link EditorBlockRenderer}: the
 * result is inserted as-is, so anything taken from note content must be escaped, and
 * {@code null} leaves the code showing.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
public interface EditorInlineRenderer {
    /**
     * Renders one span.
     *
     * @param note      the note it is in (may be {@code null} when unknown)
     * @param code      the code between the backticks, trimmed, prefix included
     * @param darkTheme whether the editor is dark
     * @return HTML to show in place of the code, or {@code null} to leave it
     */
    String render(Note note, String code, boolean darkTheme);
}
