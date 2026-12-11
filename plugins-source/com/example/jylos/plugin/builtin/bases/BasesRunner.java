package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Reads a base, runs each of its views and draws them: shared by the reading view and Live
 * Preview, so a base looks the same in both.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesRunner {

    private BasesRunner() {
    }

    /**
     * Which of a base's views to draw.
     *
     * @param view      the one view to draw, by name ({@code ![[Books.base#View]]}), or {@code null}
     *                  for all of them, with tabs
     * @param selected  the view shown first among all of them (past the last, the first)
     * @param tabAction the link a tab tells the plugin it was chosen with, by view index, or
     *                  {@code null}
     */
    record Show(String view, int selected, IntFunction<String> tabAction, BasesRenderer.Actions actions) {
        static final Show ALL = new Show(null, 0, null, null);

        Show(String view, int selected, IntFunction<String> tabAction) {
            this(view, selected, tabAction, null);
        }

        static Show view(String name) {
            return new Show(name, 0, null, null);
        }
    }

    /**
     * The HTML of the base {@code yaml}, or of the error that keeps it from being shown.
     *
     * @param thisFile the note showing the base ({@code this}), or {@code null}
     * @param cells    draws Markdown in cells, or {@code null} to show it as text
     */
    static String render(String yaml, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells) {
        return render(yaml, source, thisFile, cells, Show.ALL);
    }

    /** Same, drawing the views {@code show} says. */
    static String render(String yaml, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells, Show show) {
        BaseSpec spec;
        try {
            spec = BaseSpec.parse(yaml);
        } catch (BasesException e) {
            return BasesRenderer.error(e.getMessage());
        }
        return render(spec, source, thisFile, cells, show);
    }

    static String render(BaseSpec spec, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells) {
        return render(spec, source, thisFile, cells, Show.ALL);
    }

    static String render(BaseSpec spec, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells,
            Show show) {
        List<BaseSpec.View> views = spec.views();
        if (show.view() != null) {
            BaseSpec.View named = named(views, show.view());
            if (named == null) {
                return BasesRenderer.error(BasesPlugin.tr("error.noView", "The base has no view named {0}.")
                        .replace("{0}", show.view()));
            }
            views = List.of(named);
        }
        List<BasesRenderer.Drawn> drawn = new ArrayList<>();
        for (BaseSpec.View view : views) {
            try {
                drawn.add(new BasesRenderer.Drawn(view, BasesQuery.run(spec, view, source, thisFile), null));
            } catch (BasesException e) {
                drawn.add(new BasesRenderer.Drawn(view, null, e.getMessage()));
            } catch (RuntimeException e) {
                // A vault in an odd state (a property of a shape no one expected) shows as a
                // message in the view, never takes the note around it down.
                drawn.add(new BasesRenderer.Drawn(view, null,
                        e.getMessage() == null ? e.toString() : e.getMessage()));
            }
        }
        int selected = show.selected() >= 0 && show.selected() < drawn.size() ? show.selected() : 0;
        return BasesRenderer.render(spec, drawn, cells, selected, show.tabAction(), show.actions());
    }

    /** The view named {@code name}, its case aside; {@code null} without one. */
    static BaseSpec.View named(List<BaseSpec.View> views, String name) {
        String wanted = name.strip();
        for (BaseSpec.View view : views) {
            if (view.name() != null && view.name().strip().equalsIgnoreCase(wanted)) {
                return view;
            }
        }
        return null;
    }
}
