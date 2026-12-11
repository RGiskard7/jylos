package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Editing a base from its tab: each view has a bar (sort, filter, properties, new view), each
 * property of a note an edit mark, and what is chosen becomes the YAML the base's file gets.
 * In a block or an embed there is neither.
 */
public final class BasesEditsTest {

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

    private static Map<String, Object> props(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], BasesValues.fromProperty(keyValues[i + 1]));
        }
        return map;
    }

    private static final BasesFile DUNE = new BasesFile("Libros/Dune.md", "Libros/Dune.md",
            props("autor", "Herbert", "paginas", 600, "estado", "leído"), List.of("libro"), List.of(), null, null, 10);
    private static final BasesFile HOBBIT = new BasesFile("Libros/Hobbit.md", "Libros/Hobbit.md",
            props("autor", "Tolkien", "año", 1937), List.of("libro"), List.of(), null, null, 10);
    private static final BasesFile OTRA = new BasesFile("Otra.base", "Otra.base", props(), List.of("libro"),
            List.of(), null, null, 10);
    private static final List<BasesFile> FILES = List.of(DUNE, HOBBIT, OTRA);

    private static final BasesSource VAULT = new BasesSource() {
        @Override
        public List<BasesFile> files() {
            return FILES;
        }

        @Override
        public BasesFile resolve(BasesLink link, BasesFile from) {
            return null;
        }

        @Override
        public List<BasesFile> backlinks(BasesFile file) {
            return List.of();
        }

        @Override
        public LocalDateTime now() {
            return LocalDateTime.of(2024, 6, 1, 12, 0);
        }

        @Override
        public boolean spanish() {
            return false;
        }
    };

    private static final String YAML = """
            filters: file.hasTag("libro")
            formulas:
              doble: "paginas * 2"
            views:
              - type: table
                name: Libros
                filters: 'estado == "leído"'
                order: [file.name, autor, formula.doble, file.mtime, tags]
                sort:
                  - property: file.name
                    direction: ASC
              - type: cards
                name: Tarjetas
                filters:
                  or:
                    - 'autor == "Herbert"'
                    - file.hasTag("x")
                order: [file.name, note.autor]
            """;

    private static final BasesRenderer.Actions ACTIONS = new BasesRenderer.Actions() {
        @Override
        public String tool(String tool, int view) {
            return "act:" + tool + ":" + view;
        }

        @Override
        public String edit(BasesFile file, String property) {
            return "edit:" + file.path() + ":" + property;
        }
    };

    public static void main(String[] args) {
        String tab = BasesRunner.render(YAML, VAULT, null, null, new BasesRunner.Show(null, 0, i -> "tab:" + i, ACTIONS));
        for (String tool : List.of("sort", "filter", "properties", "view")) {
            checkEquals("each view's bar has " + tool, 2, count(tab, "data-jylos-action=\"act:" + tool + ":"));
        }
        check("for its own view", tab.contains("act:sort:0") && tab.contains("act:sort:1"));
        check("a note's property can be edited", tab.contains("data-jylos-action=\"edit:Libros/Dune.md:autor\""));
        check("written as note.x too", tab.contains("data-jylos-action=\"edit:Libros/Dune.md:autor\"")
                && !tab.contains("edit:Libros/Dune.md:note.autor"));
        check("not its name, a formula, a file field or its tags", !tab.contains(":file.name\"")
                && !tab.contains(":formula.doble\"") && !tab.contains(":file.mtime\"") && !tab.contains(":tags\""));
        String all = BasesRunner.render("filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n    order: [file.name, autor]\n",
                VAULT, null, null, new BasesRunner.Show(null, 0, null, ACTIONS));
        check("a file that is not a note has no properties to edit", all.contains(">Otra.base<")
                && !all.contains("edit:Otra.base") && all.contains("edit:Libros/Hobbit.md:autor"));
        String block = BasesRunner.render(YAML, VAULT, null, null, BasesRunner.Show.ALL);
        check("a block has no bar and no edit marks", !block.contains("data-jylos-action"));

        // What the bar writes.
        BaseSpec spec = BaseSpec.parse(YAML);
        checkEquals("a sort chosen goes first, the others stay after it",
                List.of(Map.of("property", "autor", "direction", "DESC"), Map.of("property", "file.name", "direction", "ASC")),
                BasesEdits.sorted(spec.views().get(0), "autor", true));
        checkEquals("a sort chosen again moves first, once",
                List.of(Map.of("property", "file.name", "direction", "DESC")),
                BasesEdits.sorted(spec.views().get(0), "file.name", true));
        checkEquals("a view's filter, a line a condition", List.of("estado == \"leído\""),
                BasesEdits.filterLines(spec.views().get(0)));
        checkEquals("a filter with or is not shown as lines", null, BasesEdits.filterLines(spec.views().get(1)));
        checkEquals("conditions written as lines", Map.of("and", List.of("a > 1", "b")),
                BasesEdits.filterValue(List.of(" a > 1 ", "", "b")));
        checkEquals("no lines, no filter", null, BasesEdits.filterValue(List.of(" ", "")));
        checkEquals("the properties to choose: the view's first, then the files', the base's formulas and file fields",
                List.of("file.name", "autor", "formula.doble", "file.mtime", "tags", "año", "estado", "paginas",
                        "file.ctime", "file.folder", "file.path", "file.size", "file.ext"),
                BasesEdits.candidates(spec, spec.views().get(0), VAULT, null));
        checkEquals("a new view", Map.of("type", "cards", "name", "Galería"), BasesEdits.newView("Galería", "cards"));
        checkEquals("a property of a note", "autor", BasesEdits.editable("autor"));
        checkEquals("written as note.x", "autor", BasesEdits.editable("note.autor"));
        checkEquals("not a file field", null, BasesEdits.editable("file.name"));
        checkEquals("not a formula", null, BasesEdits.editable("formula.doble"));
        checkEquals("not the tags", null, BasesEdits.editable("tags"));

        // Into the file, round trip.
        String sorted = BaseYamlEdit.setViewKey(YAML, 0, "sort", BasesEdits.sorted(spec.views().get(0), "autor", true));
        BaseSpec.Sort first = BaseSpec.parse(sorted).views().get(0).sort().get(0);
        check("the sort is in the file", first.property().equals("autor") && first.descending());
        check("and the rest of the file is as written", sorted.startsWith(YAML.substring(0, YAML.indexOf("    sort:")))
                && sorted.endsWith(YAML.substring(YAML.indexOf("  - type: cards"))));

        // A dialog accepted as it was leaves the file as it is written.
        String same = BaseYamlEdit.setViewKey(YAML, 0, "sort", BasesEdits.sorted(spec.views().get(0), "file.name", false));
        check("the same sort written in another form is not written", !same.equals(YAML)
                && !BasesEdits.worthWriting(YAML, spec, same));
        check("a change is", BasesEdits.worthWriting(YAML, spec, sorted));
        check("nothing changed is not", !BasesEdits.worthWriting(YAML, spec, YAML));

        System.out.println("\n-- Bases edits --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }
}
