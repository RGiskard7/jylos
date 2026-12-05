package com.example.jylos.plugin.builtin.bases;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.event.AppEvent;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.McpToolResult;
import com.example.jylos.service.NoteService;

/**
 * What Bases offers agents through MCP: {@code query_base} gives the rows of a base's view as
 * data (by the base's file or by its YAML), and {@code create_base} makes a base file from its
 * YAML, after checking it reads, and tells the app.
 */
public final class BasesAgentToolsTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    private static void checkEquals(String name, Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            passed++;
        } else {
            failures.add(name + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void write(Path vault, String path, String text) throws Exception {
        Path file = vault.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static final String BASE = """
            filters: file.hasTag("libro")
            views:
              - type: table
                name: Por páginas
                order: [file.name, autor, paginas]
                sort:
                  - property: paginas
                    direction: DESC
              - type: list
                name: Cortos
                filters: "paginas < 400"
                order: [file.name]
            """;

    private static Map<String, Object> dataOf(McpToolResult result) {
        return result == null || result.data() == null ? Map.of() : result.data();
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path vault = Files.createTempDirectory("bases-agent-");
        write(vault, "Libros/Dune.md", "---\ntags: [libro]\nautor: Herbert\npaginas: 600\n---\nTexto.\n");
        write(vault, "Libros/Hobbit.md", "---\ntags: [libro]\nautor: Tolkien\npaginas: 310\n---\nTexto.\n");
        write(vault, "Libros/Fundacion.md", "---\ntags: [libro]\nautor: Asimov\npaginas: 255\n---\nTexto.\n");
        write(vault, "Libros/Secreto.md", "---\ntags: [libro]\nprivate: true\npaginas: 999\n---\nCifrado.\n");
        write(vault, "Otra.md", "Sin etiqueta.\n");
        write(vault, "Libros.base", BASE);
        NoteService notes = new NoteService(new NoteDAOFileSystem(vault.toString()),
                new FolderDAOFileSystem(vault.toString()));
        List<AppEvent> told = new ArrayList<>();
        BasesAgentTools tools = new BasesAgentTools(notes, new BasesIndex(notes), told::add);

        // query_base, by the base's file.
        McpToolResult first = tools.query(Map.of("path", "Libros.base"));
        check("a base's rows", !first.error() && first.data() != null);
        Map<String, Object> data = dataOf(first);
        checkEquals("its first view by default", "Por páginas", data.get("view"));
        checkEquals("the base's views", List.of("Por páginas", "Cortos"), data.get("views"));
        checkEquals("the view's columns", List.of("file.name", "autor", "paginas"), data.get("columns"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.getOrDefault("rows", List.of());
        checkEquals("sorted as the view says, without private notes or other files",
                List.of("Libros/Dune.md", "Libros/Hobbit.md", "Libros/Fundacion.md"),
                rows.stream().map(row -> row.get("file")).toList());
        checkEquals("each row's values, a number as a number",
                Map.of("file.name", "Dune", "autor", "Herbert", "paginas", 600L),
                rows.isEmpty() ? null : rows.get(0).get("values"));
        checkEquals("how many rows there are", 3, data.get("total"));
        check("and as text for the agent to read", first.text() != null && first.text().contains("Dune")
                && first.text().contains("Herbert") && first.text().contains("Por páginas"));

        McpToolResult shortOnes = tools.query(Map.of("path", "Libros", "view", "Cortos"));
        checkEquals("a view by its name, the file without its extension (no sort: in any order)",
                List.of("Libros/Fundacion.md", "Libros/Hobbit.md"),
                ((List<Map<String, Object>>) dataOf(shortOnes).getOrDefault("rows", List.of())).stream()
                        .map(row -> String.valueOf(row.get("file"))).sorted().toList());
        McpToolResult limited = tools.query(Map.of("path", "Libros.base", "limit", 1));
        checkEquals("at most as many rows as asked", 1,
                ((List<?>) dataOf(limited).getOrDefault("rows", List.of())).size());
        checkEquals("saying how many there are in all", 3, dataOf(limited).get("total"));

        // query_base, by its YAML (a base block of a note).
        McpToolResult block = tools.query(Map.of("yaml", "filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n"));
        checkEquals("a base written as YAML", 3, dataOf(block).get("total"));

        // What it cannot do says so.
        check("a base that is not there", tools.query(Map.of("path", "Nada.base")).error());
        check("a note is not a base", tools.query(Map.of("path", "Otra.md")).error());
        McpToolResult noView = tools.query(Map.of("path", "Libros.base", "view", "Ninguna"));
        check("a view it does not have, naming those it has", noView.error() && noView.text().contains("Cortos"));
        check("a base that does not read", tools.query(Map.of("yaml", "views: [")).error());
        check("neither a file nor YAML", tools.query(Map.of()).error());
        check("nothing told the app", told.isEmpty());

        // create_base.
        String yaml = "filters: file.hasTag(\"libro\")\nviews:\n  - type: cards\n    name: Portadas\n";
        McpToolResult created = tools.create(Map.of("path", "Libros/Portadas", "yaml", yaml));
        check("a base is made", !created.error());
        checkEquals("in the folder and with the name given, as written",
                yaml, Files.exists(vault.resolve("Libros/Portadas.base"))
                        ? Files.readString(vault.resolve("Libros/Portadas.base"), StandardCharsets.UTF_8) : null);
        check("the app is told", told.size() == 1 && told.get(0) instanceof NoteEvents.ExternalNoteChangesEvent changes
                && changes.getCreated().equals(Set.of("Libros/Portadas.base")));
        checkEquals("and it can be asked at once", 3,
                dataOf(tools.query(Map.of("path", "Libros/Portadas.base"))).get("total"));
        check("one that is already there is not written over",
                tools.create(Map.of("path", "Libros.base", "yaml", yaml)).error()
                        && Files.readString(vault.resolve("Libros.base"), StandardCharsets.UTF_8).equals(BASE));
        check("YAML that does not read is not written",
                tools.create(Map.of("path", "Mala.base", "yaml", "views: [")).error()
                        && !Files.exists(vault.resolve("Mala.base")));
        McpToolResult noFolder = tools.create(Map.of("path", "Nada/Portadas", "yaml", yaml));
        check("nor in a folder that is not there, saying so",
                noFolder.error() && noFolder.text().contains("Nada") && !Files.exists(vault.resolve("Portadas.base")));
        check("nor outside the vault",
                tools.create(Map.of("path", "../Fuera.base", "yaml", yaml)).error()
                        && !Files.exists(vault.getParent().resolve("Fuera.base")));
        checkEquals("failed calls told the app nothing", 1, told.size());

        System.out.println("\n-- Bases tools for agents --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
