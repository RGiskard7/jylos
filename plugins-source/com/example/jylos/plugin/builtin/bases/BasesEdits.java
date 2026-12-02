package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What the bar of a base's view writes into the base: a sort, a filter, the properties shown, a
 * new view; and which properties of a note can be edited from a cell.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesEdits {

    /** The fields of every file, offered after the files' own properties. */
    private static final List<String> FILE_FIELDS = List.of("file.name", "file.ctime", "file.mtime", "file.folder",
            "file.path", "file.size", "file.ext");

    private BasesEdits() {
    }

    /** The view's sorts with {@code property} first; the others stay after it, as they were. */
    static List<Map<String, Object>> sorted(BaseSpec.View view, String property, boolean descending) {
        List<Map<String, Object>> sorts = new ArrayList<>();
        sorts.add(sort(property, descending));
        for (BaseSpec.Sort sort : view.sort()) {
            if (!sort.property().equals(property)) {
                sorts.add(sort(sort.property(), sort.descending()));
            }
        }
        return sorts;
    }

    private static Map<String, Object> sort(String property, boolean descending) {
        Map<String, Object> sort = new LinkedHashMap<>();
        sort.put("property", property);
        sort.put("direction", descending ? "DESC" : "ASC");
        return sort;
    }

    /**
     * The view's own filter as lines, a condition each, all of which must hold; {@code null}
     * when it is not that shape ({@code or}, {@code not}, nested), to be edited as text.
     */
    static List<String> filterLines(BaseSpec.View view) {
        BaseSpec.Filter filter = view.filters();
        if (filter == null) {
            return List.of();
        }
        if (filter instanceof BaseSpec.Filter.Statement statement) {
            return List.of(statement.source());
        }
        if (filter instanceof BaseSpec.Filter.And and) {
            List<String> lines = new ArrayList<>();
            for (BaseSpec.Filter each : and.filters()) {
                if (!(each instanceof BaseSpec.Filter.Statement statement)) {
                    return null;
                }
                lines.add(statement.source());
            }
            return lines;
        }
        return null;
    }

    /** The filter of {@code lines}, all of which must hold; {@code null} (no filter) without any. */
    static Object filterValue(List<String> lines) {
        List<String> conditions = new ArrayList<>();
        for (String line : lines) {
            if (line != null && !line.isBlank()) {
                conditions.add(line.strip());
            }
        }
        if (conditions.isEmpty()) {
            return null;
        }
        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("and", conditions);
        return filter;
    }

    /**
     * The properties a view can show, in order: the ones it shows, those of the files the base
     * takes, its formulas, and the fields of every file.
     */
    static List<String> candidates(BaseSpec spec, BaseSpec.View view, BasesSource source, BasesFile thisFile) {
        Set<String> candidates = new LinkedHashSet<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String column : view.order()) {
            if (seen.add(canonical(column))) {
                candidates.add(column);
            }
        }
        BasesEvaluator base = BasesEvaluator.forBase(source, spec.formulas(), thisFile);
        Map<String, BasesExpr> parsed = new HashMap<>();
        List<String> properties = new ArrayList<>();
        for (BasesFile file : source.files()) {
            try {
                if (!BasesQuery.passes(spec.filters(), base.forRow(file), parsed)) {
                    continue;
                }
            } catch (BasesException e) {
                continue;
            }
            for (String key : file.properties().keySet()) {
                if (!properties.contains(key)) {
                    properties.add(key);
                }
            }
        }
        properties.sort(BasesValues::compareText);
        List<String> rest = new ArrayList<>(properties);
        for (String formula : spec.formulas().keySet()) {
            rest.add("formula." + formula);
        }
        rest.addAll(FILE_FIELDS);
        for (String property : rest) {
            if (seen.add(canonical(property))) {
                candidates.add(property);
            }
        }
        return List.copyOf(candidates);
    }

    private static String canonical(String id) {
        return id.startsWith("note.") ? id.substring("note.".length()) : id;
    }

    /**
     * Whether {@code after} is worth writing over {@code before}: it says something else, not
     * the same in another form (a dialog accepted as it was), which would rewrite what the user
     * wrote for nothing.
     */
    static boolean worthWriting(String before, BaseSpec spec, String after) {
        return after != null && !after.equals(before) && !BaseSpec.parse(after).equals(spec);
    }

    /** A new view of {@code type}, named {@code name} (no name when blank). */
    static Map<String, Object> newView(String name, String type) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("type", type);
        if (name != null && !name.isBlank()) {
            view.put("name", name.strip());
        }
        return view;
    }

    /**
     * The property of a note a column shows, when a cell can edit it ({@code autor},
     * {@code note.autor}); {@code null} for a file field, a formula or the tags.
     */
    static String editable(String column) {
        if (column == null) {
            return null;
        }
        String key = canonical(column.strip());
        String lower = key.toLowerCase(Locale.ROOT);
        if (key.isEmpty() || lower.startsWith("file.") || lower.startsWith("formula.") || lower.startsWith("this.")
                || lower.equals("tags") || lower.equals("tag") || !key.matches("[^()\\[\\]\"' ]+")) {
            return null;
        }
        return key;
    }
}
