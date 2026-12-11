package com.example.jylos.plugin.builtin.bases;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.AppEvent;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.McpToolResult;
import com.example.jylos.service.NoteService;

/**
 * What Bases offers agents through the MCP server: {@code query_base}, the rows of a base's
 * view as data, and {@code create_base}, a new base file from its YAML.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesAgentTools {

    private final NoteService notes;
    private final BasesIndex index;
    private final Consumer<AppEvent> publish;

    /** @param publish tells the app what a tool changed in the vault */
    BasesAgentTools(NoteService notes, BasesIndex index, Consumer<AppEvent> publish) {
        this.notes = notes;
        this.index = index;
        this.publish = publish;
    }

    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 1000;

    /** The arguments of {@code query_base}. */
    static Map<String, Object> querySchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("path", Map.of("type", "string", "description",
                "The base file, by its path in the vault (\"Books.base\" or \"Reading/Books\"). "
                        + "Give this or yaml."));
        properties.put("yaml", Map.of("type", "string", "description",
                "A base written in YAML, as in a ```base block of a note. Give this or path."));
        properties.put("view", Map.of("type", "string", "description",
                "The view, by its name (default: the first)."));
        properties.put("limit", Map.of("type", "integer", "description",
                "Maximum rows to return (default " + DEFAULT_LIMIT + ", at most " + MAX_LIMIT + ")."));
        return Map.of("type", "object", "properties", properties);
    }

    /** The arguments of {@code create_base}. */
    static Map<String, Object> createSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("path", Map.of("type", "string", "description",
                "Where the base goes in the vault, such as \"Reading/Books.base\" (.base is added if missing)."));
        properties.put("yaml", Map.of("type", "string", "description",
                "The base in YAML: filters, formulas, properties and views (type table, list or cards)."));
        return Map.of("type", "object", "properties", properties, "required", List.of("path", "yaml"));
    }

    /** The rows of a base's view, as data and as text. */
    McpToolResult query(Map<String, Object> arguments) {
        String path = text(arguments.get("path"));
        String yaml = text(arguments.get("yaml"));
        String base = null;
        BasesFile thisFile = null;
        if (path != null) {
            Optional<Note> found = baseFile(path);
            if (found.isEmpty()) {
                return McpToolResult.error("There is no base file " + path + " in the vault.");
            }
            base = found.get().getId();
            yaml = found.get().getContent();
            thisFile = index.fileFor(found.get());
        } else if (yaml == null) {
            return McpToolResult.error("Give the base's path or its yaml.");
        }
        try {
            BaseSpec spec = BaseSpec.parse(yaml);
            List<String> names = BasesTable.viewNames(yaml);
            int at = 0;
            String wanted = text(arguments.get("view"));
            if (wanted != null) {
                at = names.indexOf(wanted);
                if (at < 0) {
                    return McpToolResult.error("The base has no view " + wanted + ". Its views: "
                            + String.join(", ", names) + ".");
                }
            }
            BasesResult result = BasesQuery.run(spec, spec.views().get(at), index, thisFile);
            return rows(base, names, at, result, limit(arguments.get("limit")));
        } catch (BasesException e) {
            return McpToolResult.error(e.getMessage());
        }
    }

    private McpToolResult rows(String base, List<String> names, int at, BasesResult result, int limit) {
        List<Object> rows = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int total = 0;
        for (BasesResult.Group group : result.groups()) {
            for (BasesResult.Row row : group.rows()) {
                total++;
                if (rows.size() >= limit) {
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>();
                List<String> cells = new ArrayList<>();
                for (String column : result.columns()) {
                    Object value = row.cells().get(column);
                    if (column.equals("file.name") && value instanceof String && row.file().isNote()) {
                        value = row.file().basename(); // as the table shows it, without ".md"
                    }
                    values.put(column, json(value));
                    cells.add(value instanceof BasesResult.CellError error ? "error: " + error.message()
                            : BasesValues.text(value));
                }
                Map<String, Object> shown = new LinkedHashMap<>();
                shown.put("file", row.file().path());
                if (group.key() != null) {
                    shown.put("group", json(group.key()));
                }
                shown.put("values", values);
                rows.add(shown);
                text.append("- ").append(String.join(" | ", cells)).append('\n');
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (base != null) {
            data.put("base", base);
        }
        data.put("view", names.get(at));
        data.put("views", names);
        data.put("columns", result.columns());
        data.put("rows", rows);
        data.put("total", total);
        String head = (base != null ? "Base " + base + ", view " : "View ") + names.get(at) + ": " + total
                + " row(s)" + (rows.size() < total ? ", the first " + rows.size() : "") + ". Columns: "
                + String.join(", ", result.columns()) + ".\n";
        return McpToolResult.of(head + text, data);
    }

    /** A new base file from its YAML, which has to read as a base; never over a file that is there. */
    McpToolResult create(Map<String, Object> arguments) {
        String path = text(arguments.get("path"));
        String yaml = arguments.get("yaml") instanceof String written ? written : null;
        if (path == null || yaml == null || yaml.isBlank()) {
            return McpToolResult.error("Give the base's path and its yaml.");
        }
        if (notes.getStorageRoot().isEmpty()) {
            return McpToolResult.error("Base files are kept in a vault of folders; this vault keeps its notes in a "
                    + "database. Write the base in a ```base block of a note instead.");
        }
        String file = path.replace('\\', '/').strip();
        if (!file.toLowerCase(Locale.ROOT).endsWith(".base")) {
            file = file + ".base";
        }
        if (!insideVault(file)) {
            return McpToolResult.error("The path " + path + " is not a place inside the vault.");
        }
        try {
            BaseSpec.parse(yaml);
        } catch (BasesException e) {
            return McpToolResult.error("The base does not read, nothing was written: " + e.getMessage());
        }
        if (notes.getNoteById(file).isPresent()) {
            return McpToolResult.error("There is already a file " + file + "; nothing was written.");
        }
        int slash = file.lastIndexOf('/');
        if (slash > 0 && !Files.isDirectory(notes.getStorageRoot().get().resolve(file.substring(0, slash)))) {
            // The vault would put it at its root instead: say so rather than write it elsewhere.
            return McpToolResult.error("There is no folder " + file.substring(0, slash)
                    + " in the vault; create it first (create_folder), nothing was written.");
        }
        Note base = new Note(file.substring(slash + 1), yaml);
        if (slash > 0) {
            base.setId(file.substring(0, slash) + "/");
        }
        Note created = notes.createNote(base);
        if (created == null || created.getId() == null) {
            return McpToolResult.error("The base could not be written.");
        }
        index.invalidate(created.getId());
        publish.accept(new NoteEvents.ExternalNoteChangesEvent(Set.of(created.getId()), Set.of(), Set.of(), false,
                Map.of()));
        return McpToolResult.of("Created the base " + created.getId() + ".", Map.of("path", created.getId()));
    }

    /** The base file at {@code path}, with or without its extension. */
    private Optional<Note> baseFile(String path) {
        String file = path.replace('\\', '/').strip();
        if (!insideVault(file)) {
            return Optional.empty();
        }
        Optional<Note> found = notes.getNoteById(file);
        if (found.isEmpty() && !file.toLowerCase(Locale.ROOT).endsWith(".base")) {
            found = notes.getNoteById(file + ".base");
        }
        return found.filter(BasesPlugin::isBase);
    }

    /** A path of the vault: relative, with no {@code .} or {@code ..} steps and no empty ones. */
    private static boolean insideVault(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.contains(":")) {
            return false;
        }
        for (String part : path.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..")) {
                return false;
            }
        }
        return true;
    }

    /** A value as JSON has it: a whole number without decimals, a date as text, an error as an object. */
    private static Object json(Object value) {
        if (value == null || value instanceof Boolean || value instanceof String) {
            return value;
        }
        if (value instanceof Double number) {
            return number == Math.rint(number) && !number.isInfinite() && Math.abs(number) < 1e15
                    ? (Object) number.longValue() : number;
        }
        if (value instanceof Number) {
            return value;
        }
        if (value instanceof BasesResult.CellError error) {
            return Map.of("error", error.message());
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            list.forEach(item -> out.add(json(item)));
            return out;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((key, item) -> out.put(String.valueOf(key), json(item)));
            return out;
        }
        if (value instanceof BasesFile file) {
            return file.path();
        }
        return BasesValues.text(value);
    }

    private static int limit(Object value) {
        int limit = value instanceof Number number ? number.intValue() : DEFAULT_LIMIT;
        return Math.max(1, Math.min(MAX_LIMIT, limit));
    }

    private static String text(Object value) {
        return value instanceof String string && !string.isBlank() ? string.strip() : null;
    }
}
