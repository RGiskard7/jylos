package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;

/**
 * A base's view as text: its table with tabs between the cells, one row a line, its columns'
 * names first, for the clipboard; and the names of its views.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesTable {

    private BasesTable() {
    }

    /**
     * The rows of the view at {@code view} (past the last, the first) as text separated by tabs.
     *
     * @throws BasesException when the base does not read or its view cannot be worked out
     */
    static String tsv(String yaml, BasesSource source, BasesFile thisFile, int view) {
        BaseSpec spec = BaseSpec.parse(yaml);
        List<BaseSpec.View> views = spec.views();
        BaseSpec.View chosen = views.get(view >= 0 && view < views.size() ? view : 0);
        BasesResult result = BasesQuery.run(spec, chosen, source, thisFile);
        StringBuilder out = new StringBuilder();
        List<String> header = new ArrayList<>();
        for (String column : result.columns()) {
            header.add(cell(spec.displayName(column)));
        }
        out.append(String.join("\t", header)).append('\n');
        for (BasesResult.Group group : result.groups()) {
            for (BasesResult.Row row : group.rows()) {
                List<String> cells = new ArrayList<>();
                for (String column : result.columns()) {
                    Object value = row.cells().get(column);
                    if (column.equals("file.name") && value instanceof String && row.file().isNote()) {
                        // As the table shows it: a note by its name, without ".md".
                        value = row.file().basename();
                    }
                    cells.add(cell(value instanceof BasesResult.CellError error ? error.message()
                            : BasesValues.text(value)));
                }
                out.append(String.join("\t", cells)).append('\n');
            }
        }
        return out.toString();
    }

    /** The names of the base's views, an unnamed one by its place; none when it does not read. */
    static List<String> viewNames(String yaml) {
        List<String> names = new ArrayList<>();
        try {
            List<BaseSpec.View> views = BaseSpec.parse(yaml).views();
            for (int i = 0; i < views.size(); i++) {
                String name = views.get(i).name();
                names.add(name != null ? name : BasesPlugin.tr("view.untitled", "View") + " " + (i + 1));
            }
        } catch (BasesException e) {
            return List.of();
        }
        return names;
    }

    /** A cell on one line, without the tabs that separate them. */
    private static String cell(String text) {
        return text == null ? "" : text.replaceAll("[\\t\\r\\n]+", " ").strip();
    }
}
