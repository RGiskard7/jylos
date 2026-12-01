package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;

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
     * The HTML of the base {@code yaml}, or of the error that keeps it from being shown.
     *
     * @param thisFile the note showing the base ({@code this}), or {@code null}
     * @param cells    draws Markdown in cells, or {@code null} to show it as text
     */
    static String render(String yaml, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells) {
        BaseSpec spec;
        try {
            spec = BaseSpec.parse(yaml);
        } catch (BasesException e) {
            return BasesRenderer.error(e.getMessage());
        }
        return render(spec, source, thisFile, cells);
    }

    static String render(BaseSpec spec, BasesSource source, BasesFile thisFile, BasesRenderer.Cells cells) {
        List<BasesRenderer.Drawn> drawn = new ArrayList<>();
        for (BaseSpec.View view : spec.views()) {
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
        return BasesRenderer.render(spec, drawn, cells);
    }
}
