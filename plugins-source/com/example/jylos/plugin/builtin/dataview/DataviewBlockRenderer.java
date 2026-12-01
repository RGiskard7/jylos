package com.example.jylos.plugin.builtin.dataview;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.EditorBlockRenderer;

/**
 * Renders a <code>```dataview</code> block inline in the editor's Live Preview.
 *
 * <p>The block's source arrives as plain text here — unlike the preview surface, nothing
 * has HTML-escaped it — so it goes straight to the shared runner.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DataviewBlockRenderer implements EditorBlockRenderer {

    private final DataviewRunner runner;
    private final DataviewRenderer.CellsFor cellsFor;

    DataviewBlockRenderer(DataviewRunner runner) {
        this(runner, null);
    }

    /** @param cellsFor draws Markdown in results as the page does; {@code null} keeps it as text */
    DataviewBlockRenderer(DataviewRunner runner, DataviewRenderer.CellsFor cellsFor) {
        this.runner = runner;
        this.cellsFor = cellsFor;
    }

    @Override
    public String render(Note note, String source) {
        return render(note, source, false);
    }

    @Override
    public String render(Note note, String source, boolean darkTheme) {
        // Styles travel with the markup: the editor styles the extension point generically
        // but knows nothing about Dataview's own classes, and must not be taught them.
        DataviewRenderer.Cells cells = cellsFor == null ? null : cellsFor.of(note, darkTheme);
        return DataviewRenderer.editorStyles() + runner.render(source, runner.resolvePage(note), cells);
    }
}
