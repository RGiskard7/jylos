package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs one view of a base over the vault: keeps the files its filters let through, sorts them,
 * keeps as many as its limit, groups them and works out its columns and summaries.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesQuery {

    /** Where a row keeps its card's cover (the view's {@code image}), beside its columns. */
    static final String COVER = "\u0000cover";

    private BasesQuery() {
    }

    /**
     * @param thisFile the note showing the base ({@code this}), or {@code null}
     * @throws BasesException when a filter cannot be worked out
     */
    static BasesResult run(BaseSpec spec, BaseSpec.View view, BasesSource source, BasesFile thisFile) {
        BasesEvaluator base = BasesEvaluator.forBase(source, spec.formulas(), thisFile);
        Map<String, BasesExpr> parsed = new HashMap<>();

        Map<BasesFile, BasesEvaluator> rows = new LinkedHashMap<>();
        for (BasesFile file : source.files()) {
            BasesEvaluator row = base.forRow(file);
            if (passes(spec.filters(), row, parsed) && passes(view.filters(), row, parsed)) {
                rows.put(file, row);
            }
        }

        List<BasesFile> files = new ArrayList<>(rows.keySet());
        Comparator<BasesFile> byName = Comparator
                .comparing(BasesFile::basename, BasesValues::compareText)
                .thenComparing(BasesFile::path);
        Comparator<BasesFile> order = null;
        for (BaseSpec.Sort sort : view.sort()) {
            Comparator<BasesFile> next = (a, b) -> directed(
                    value(rows.get(a), sort.property()), value(rows.get(b), sort.property()), sort.descending());
            order = order == null ? next : order.thenComparing(next);
        }
        files.sort(order == null ? byName : order.thenComparing(byName));
        if (view.limit() != null && files.size() > view.limit()) {
            files = new ArrayList<>(files.subList(0, view.limit()));
        }

        List<String> columns = view.order().isEmpty() ? List.of("file.name") : view.order();
        List<BasesResult.Row> all = new ArrayList<>();
        for (BasesFile file : files) {
            BasesEvaluator row = rows.get(file);
            Map<String, Object> cells = new LinkedHashMap<>();
            for (String column : columns) {
                cells.put(column, value(row, column));
            }
            if (view.setting("image") instanceof String image && !image.isBlank()) {
                cells.put(COVER, value(row, image.strip()));
            }
            all.add(new BasesResult.Row(file, cells));
        }

        List<BasesResult.Group> groups = new ArrayList<>();
        if (view.groupBy() == null) {
            groups.add(new BasesResult.Group(null, all, summaries(spec, view, base, all, rows)));
        } else {
            groups = group(spec, view, base, all, rows);
        }
        return new BasesResult(view, columns, groups, summaries(spec, view, base, all, rows),
                view.groupBy() != null);
    }

    private static List<BasesResult.Group> group(BaseSpec spec, BaseSpec.View view, BasesEvaluator base,
            List<BasesResult.Row> all, Map<BasesFile, BasesEvaluator> evaluators) {
        List<Object> keys = new ArrayList<>();
        Map<Integer, List<BasesResult.Row>> byKey = new LinkedHashMap<>();
        for (BasesResult.Row row : all) {
            Object key = value(evaluators.get(row.file()), view.groupBy().property());
            if (key instanceof BasesResult.CellError) {
                key = null;
            }
            int at = indexOf(keys, key);
            if (at < 0) {
                keys.add(key);
                at = keys.size() - 1;
            }
            byKey.computeIfAbsent(at, ignored -> new ArrayList<>()).add(row);
        }
        List<Integer> order = new ArrayList<>(byKey.keySet());
        if (view.groupOrder() != null) {
            List<Integer> chosen = new ArrayList<>();
            for (Object wanted : view.groupOrder()) {
                for (int at : order) {
                    Object key = keys.get(at);
                    boolean match = wanted == null ? BasesValues.isEmpty(key)
                            : BasesValues.equal(key, BasesValues.fromProperty(wanted))
                                    || BasesValues.text(key).equals(String.valueOf(wanted));
                    if (match && !chosen.contains(at)) {
                        chosen.add(at);
                    }
                }
            }
            order = chosen;
        } else {
            boolean descending = view.groupBy().descending();
            order.sort((a, b) -> directed(keys.get(a), keys.get(b), descending));
        }
        List<BasesResult.Group> groups = new ArrayList<>();
        for (int at : order) {
            List<BasesResult.Row> rows = byKey.get(at);
            groups.add(new BasesResult.Group(keys.get(at), rows, summaries(spec, view, base, rows, evaluators)));
        }
        return groups;
    }

    private static int indexOf(List<Object> keys, Object key) {
        for (int i = 0; i < keys.size(); i++) {
            Object other = keys.get(i);
            if (BasesValues.isEmpty(other) && BasesValues.isEmpty(key)) {
                return i;
            }
            if (!BasesValues.isEmpty(other) && BasesValues.equal(other, key)) {
                return i;
            }
        }
        return -1;
    }

    /** Ascending or descending, empty values last either way. */
    private static int directed(Object a, Object b, boolean descending) {
        boolean aEmpty = BasesValues.isEmpty(a) || a instanceof BasesResult.CellError;
        boolean bEmpty = BasesValues.isEmpty(b) || b instanceof BasesResult.CellError;
        if (aEmpty || bEmpty) {
            return Boolean.compare(aEmpty, bEmpty);
        }
        int order = BasesValues.sortOrder(a, b);
        return descending ? -order : order;
    }

    private static Map<String, Object> summaries(BaseSpec spec, BaseSpec.View view, BasesEvaluator base,
            List<BasesResult.Row> rows, Map<BasesFile, BasesEvaluator> evaluators) {
        Map<String, Object> summaries = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : view.summaries().entrySet()) {
            String property = entry.getKey();
            List<Object> values = new ArrayList<>();
            for (BasesResult.Row row : rows) {
                Object value = value(evaluators.get(row.file()), property);
                values.add(value instanceof BasesResult.CellError ? null : value);
            }
            String name = entry.getValue();
            Object summary;
            String custom = spec.summaries().get(name);
            if (custom != null) {
                try {
                    summary = base.with(Map.of("values", values)).evaluate(BasesExpr.parse(custom));
                } catch (BasesException e) {
                    summary = new BasesResult.CellError(e.getMessage());
                }
            } else if (BasesSummaries.isDefault(name)) {
                summary = BasesSummaries.compute(name, values);
            } else {
                summary = new BasesResult.CellError("unknown summary " + name);
            }
            summaries.put(columnOf(view, property), summary);
        }
        return summaries;
    }

    /** The column a summary's property is under: {@code paginas} is {@code note.paginas}. */
    private static String columnOf(BaseSpec.View view, String property) {
        String canonical = canonical(property);
        for (String column : view.order()) {
            if (canonical(column).equals(canonical)) {
                return column;
            }
        }
        return property;
    }

    private static String canonical(String id) {
        return id.startsWith("note.") ? id.substring("note.".length()) : id;
    }

    private static Object value(BasesEvaluator row, String property) {
        try {
            return row.property(property);
        } catch (BasesException e) {
            return new BasesResult.CellError(e.getMessage());
        }
    }

    static boolean passes(BaseSpec.Filter filter, BasesEvaluator row, Map<String, BasesExpr> parsed) {
        if (filter == null) {
            return true;
        }
        return switch (filter) {
            case BaseSpec.Filter.Statement statement -> {
                BasesExpr expression = parsed.computeIfAbsent(statement.source(), BasesExpr::parse);
                try {
                    yield row.test(expression);
                } catch (BasesException e) {
                    throw new BasesException(e.getMessage() + " (filter: " + statement.source() + ")");
                }
            }
            case BaseSpec.Filter.And and -> {
                for (BaseSpec.Filter each : and.filters()) {
                    if (!passes(each, row, parsed)) {
                        yield false;
                    }
                }
                yield true;
            }
            case BaseSpec.Filter.Or or -> {
                for (BaseSpec.Filter each : or.filters()) {
                    if (passes(each, row, parsed)) {
                        yield true;
                    }
                }
                yield or.filters().isEmpty();
            }
            case BaseSpec.Filter.Not not -> {
                for (BaseSpec.Filter each : not.filters()) {
                    if (passes(each, row, parsed)) {
                        yield false;
                    }
                }
                yield true;
            }
        };
    }
}
