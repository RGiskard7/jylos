package com.example.jylos.plugin.builtin.bases;

import java.util.function.BiFunction;
import java.util.function.Function;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.FileViewRenderer;
import com.example.jylos.plugin.FileViewRequest;

/**
 * Draws a base file ({@code .base}): in its own tab, every view with tabs, the last one chosen
 * first and {@code this} the base itself; where a note embeds it, every view or the one the
 * embed names ({@code ![[Books.base#View]]}), {@code this} the note embedding it.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesFileView implements FileViewRenderer {

    /** Draws Markdown in the cells, for the note showing the base. */
    @FunctionalInterface
    interface CellsFor {
        BasesRenderer.Cells of(Note source, boolean dark);
    }

    private final BasesSource source;
    private final Function<Note, BasesFile> thisOf;
    private final CellsFor cells;
    private final BasesSelection selection;
    private final BiFunction<String, Integer, String> tabLink;
    private final Function<String, BasesRenderer.Actions> actions;

    /**
     * @param thisOf    the file of a note, for {@code this}
     * @param selection the view last chosen in each base's tab
     * @param tabLink   the link a tab of a base's own tab tells the plugin it was chosen with:
     *                  for the base's path and the view's index
     */
    BasesFileView(BasesSource source, Function<Note, BasesFile> thisOf, CellsFor cells, BasesSelection selection,
            BiFunction<String, Integer, String> tabLink) {
        this(source, thisOf, cells, selection, tabLink, file -> null);
    }

    /** @param actions what a base's own tab lets do (its views' bars, editing cells), by the base's path */
    BasesFileView(BasesSource source, Function<Note, BasesFile> thisOf, CellsFor cells, BasesSelection selection,
            BiFunction<String, Integer, String> tabLink, Function<String, BasesRenderer.Actions> actions) {
        this.actions = actions;
        this.source = source;
        this.thisOf = thisOf;
        this.cells = cells;
        this.selection = selection;
        this.tabLink = tabLink;
    }

    @Override
    public String render(FileViewRequest request) {
        Note shownIn = request.source();
        String file = request.file();
        boolean ownTab = shownIn != null && file != null && file.equals(shownIn.getId());
        BasesRunner.Show show;
        if (request.subpath() != null) {
            show = BasesRunner.Show.view(request.subpath());
        } else if (ownTab) {
            show = new BasesRunner.Show(null, selection.of(file), index -> tabLink.apply(file, index),
                    actions.apply(file));
        } else {
            show = BasesRunner.Show.ALL;
        }
        return BasesRenderer.styles(request.darkTheme())
                + BasesRunner.render(request.content(), source, thisOf.apply(shownIn),
                        cells.of(shownIn, request.darkTheme()), show);
    }
}
