package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * A base as its YAML defines it: the filters every view shares, the formulas, the settings of
 * properties (their display names), the custom summaries, and the views.
 *
 * <pre>
 * filters:
 *   and:
 *     - file.hasTag("book")
 * formulas:
 *   ppu: "(price / age).toFixed(2)"
 * properties:
 *   status:
 *     displayName: Status
 * views:
 *   - type: table
 *     name: Books
 *     order: [file.name, status, formula.ppu]
 * </pre>
 *
 * @param filters      the filter of every view, or {@code null} for none
 * @param formulas     each formula's source, by name
 * @param properties   each property's settings, by its id as written
 * @param summaries    each custom summary's formula, by name
 * @param views        the views, at least one
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
record BaseSpec(Filter filters, Map<String, String> formulas, Map<String, Map<String, Object>> properties,
        Map<String, String> summaries, List<View> views) {

    /** A filter: a statement, or {@code and}, {@code or} or {@code not} over others. */
    sealed interface Filter {

        /** A statement: an expression that is true or false for a file. */
        record Statement(String source) implements Filter {
        }

        /** Every one is true. */
        record And(List<Filter> filters) implements Filter {
        }

        /** At least one is true. */
        record Or(List<Filter> filters) implements Filter {
        }

        /** None is true. */
        record Not(List<Filter> filters) implements Filter {
        }
    }

    /** A sort of a view's rows: by a property, ascending or descending. */
    record Sort(String property, boolean descending) {
    }

    /**
     * A view: how it shows the rows ({@code type}), and which ones.
     *
     * @param type       {@code table}, {@code list}, {@code cards}…
     * @param name       its name, or {@code null}
     * @param limit      the most rows it shows, or {@code null} for all
     * @param groupBy    the property it groups by, or {@code null}
     * @param groupOrder the groups it shows, in order; {@code null} to show them all
     * @param filters    its own filter, added to the base's, or {@code null}
     * @param order      the properties it shows, in order
     * @param sort       how it sorts its rows, first sort first
     * @param summaries  the summary of each property that has one
     * @param settings   every key of the view as written, for those of one kind of view (a card's
     *                   {@code image}, {@code cardSize}…)
     */
    record View(String type, String name, Integer limit, Sort groupBy, List<Object> groupOrder, Filter filters,
            List<String> order, List<Sort> sort, Map<String, String> summaries, Map<String, Object> settings) {

        /** A setting of the view, as written; {@code null} without it. */
        Object setting(String key) {
            return settings.get(key);
        }
    }

    /**
     * Reads a base's YAML.
     *
     * @throws BasesException when it is not valid YAML or not the shape of a base
     */
    static BaseSpec parse(String yaml) {
        Object root;
        try {
            root = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml == null ? "" : yaml);
        } catch (YAMLException e) {
            String message = e.getMessage() == null ? "" : e.getMessage().lines().findFirst().orElse("");
            throw new BasesException("The base is not valid YAML: " + message);
        }
        if (root == null) {
            root = Map.of();
        }
        if (!(root instanceof Map<?, ?> map)) {
            throw new BasesException("A base is a set of keys (filters, formulas, views…), not a "
                    + (root instanceof List<?> ? "list" : "value"));
        }
        Filter filters = filter(map.get("filters"));
        Map<String, String> formulas = strings(map.get("formulas"), "formulas");
        Map<String, String> summaries = strings(map.get("summaries"), "summaries");
        Map<String, Map<String, Object>> properties = new LinkedHashMap<>();
        if (map.get("properties") instanceof Map<?, ?> settings) {
            for (Map.Entry<?, ?> entry : settings.entrySet()) {
                Map<String, Object> values = new LinkedHashMap<>();
                if (entry.getValue() instanceof Map<?, ?> own) {
                    own.forEach((key, value) -> values.put(String.valueOf(key), value));
                }
                properties.put(String.valueOf(entry.getKey()), values);
            }
        }
        List<View> views = new ArrayList<>();
        Object rawViews = map.get("views");
        if (rawViews instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> view) {
                    views.add(view(view));
                }
            }
        } else if (rawViews != null) {
            throw new BasesException("'views' is a list of views");
        }
        if (views.isEmpty()) {
            views.add(new View("table", null, null, null, null, null, List.of(), List.of(), Map.of(), Map.of()));
        }
        return new BaseSpec(filters, formulas, properties, summaries, List.copyOf(views));
    }

    /**
     * The name a view shows for a property: its {@code displayName}, else the property's
     * own ({@code price} for {@code note.price}, {@code ppu} for {@code formula.ppu}).
     */
    String displayName(String id) {
        Object name = setting(id, "displayName");
        if (name != null && !String.valueOf(name).isBlank()) {
            return String.valueOf(name);
        }
        if (id.startsWith("note.")) {
            return id.substring("note.".length());
        }
        if (id.startsWith("formula.")) {
            return id.substring("formula.".length());
        }
        if (id.startsWith("file.")) {
            return "file " + id.substring("file.".length());
        }
        return id;
    }

    private Object setting(String id, String key) {
        Map<String, Object> own = properties.get(id);
        if (own == null && id.startsWith("note.")) {
            own = properties.get(id.substring("note.".length()));
        }
        if (own == null && !id.contains(".")) {
            own = properties.get("note." + id);
        }
        return own == null ? null : own.get(key);
    }

    private static View view(Map<?, ?> view) {
        String type = text(view.get("type"));
        Integer limit = null;
        if (view.get("limit") instanceof Number number && number.intValue() > 0) {
            limit = number.intValue();
        }
        Sort groupBy = null;
        if (view.get("groupBy") instanceof Map<?, ?> group && group.get("property") != null) {
            groupBy = sort(group);
        } else if (view.get("groupBy") instanceof String property && !property.isBlank()) {
            groupBy = new Sort(property.trim(), false);
        }
        List<Object> groupOrder = null;
        if (view.get("groupOrder") instanceof List<?> order) {
            groupOrder = new ArrayList<>(order);
        }
        List<String> order = new ArrayList<>();
        if (view.get("order") instanceof List<?> properties) {
            for (Object property : properties) {
                if (property != null) {
                    order.add(String.valueOf(property).trim());
                }
            }
        }
        List<Sort> sorts = new ArrayList<>();
        if (view.get("sort") instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> sort && sort.get("property") != null) {
                    sorts.add(sort(sort));
                }
            }
        }
        Map<String, String> summaries = strings(view.get("summaries"), "summaries");
        return new View(type == null || type.isBlank() ? "table" : type.trim(), text(view.get("name")), limit,
                groupBy, groupOrder, filter(view.get("filters")), List.copyOf(order), List.copyOf(sorts), summaries,
                settings(view));
    }

    private static Map<String, Object> settings(Map<?, ?> view) {
        Map<String, Object> settings = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : view.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                settings.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(settings);
    }

    private static Sort sort(Map<?, ?> sort) {
        String direction = text(sort.get("direction"));
        return new Sort(String.valueOf(sort.get("property")).trim(),
                direction != null && direction.trim().toUpperCase(Locale.ROOT).startsWith("DESC"));
    }

    private static Filter filter(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Map<?, ?> map) {
            if (map.size() != 1) {
                throw new BasesException("A filter has one key, and, or or not; this one has " + map.keySet());
            }
            Map.Entry<?, ?> entry = map.entrySet().iterator().next();
            String key = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
            List<Filter> filters = new ArrayList<>();
            if (entry.getValue() instanceof List<?> list) {
                for (Object element : list) {
                    Filter filter = filter(element);
                    if (filter != null) {
                        filters.add(filter);
                    }
                }
            } else {
                Filter filter = filter(entry.getValue());
                if (filter != null) {
                    filters.add(filter);
                }
            }
            return switch (key) {
                case "and" -> new Filter.And(List.copyOf(filters));
                case "or" -> new Filter.Or(List.copyOf(filters));
                case "not" -> new Filter.Not(List.copyOf(filters));
                default -> throw new BasesException("Unknown filter '" + entry.getKey() + "': use and, or or not");
            };
        }
        if (raw instanceof List<?>) {
            throw new BasesException("A list of filters goes under and, or or not");
        }
        String statement = String.valueOf(raw).trim();
        return statement.isEmpty() ? null : new Filter.Statement(statement);
    }

    private static Map<String, String> strings(Object raw, String section) {
        Map<String, String> strings = new LinkedHashMap<>();
        if (raw == null) {
            return strings;
        }
        if (!(raw instanceof Map<?, ?> map)) {
            throw new BasesException("'" + section + "' is a set of names and values");
        }
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getValue() != null) {
                strings.put(String.valueOf(entry.getKey()).trim(), String.valueOf(entry.getValue()));
            }
        }
        return strings;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
