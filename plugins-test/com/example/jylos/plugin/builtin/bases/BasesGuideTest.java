package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The guide to the format of a base that agents read (an MCP resource) says only what Bases
 * does: its example reads and runs as a base, and the formulas it cites work.
 */
public final class BasesGuideTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    private static Map<String, Object> props(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], BasesValues.fromProperty(keyValues[i + 1]));
        }
        return map;
    }

    private static final List<BasesFile> FILES = List.of(
            new BasesFile("Reading/Dune.md", "Reading/Dune.md",
                    props("author", "Herbert", "pages", 600, "rating", 5, "status", "read", "cover", "#336699"),
                    List.of("book"), List.of(), LocalDateTime.of(2024, 1, 1, 10, 0),
                    LocalDateTime.of(2024, 5, 30, 9, 0), 100),
            new BasesFile("Reading/Hobbit.md", "Reading/Hobbit.md",
                    props("author", "Tolkien", "pages", 310, "rating", 4, "status", "reading"),
                    List.of("book", "a/b"), List.of(), LocalDateTime.of(2024, 2, 1, 10, 0),
                    LocalDateTime.of(2024, 2, 5, 9, 0), 100));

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

    /** Formulas the guide cites, each with how the guide writes it: each has to work. */
    private static final Map<String, String> CITED = new LinkedHashMap<>();

    static {
        CITED.put("file.hasTag(\"a\", \"b\")", "hasTag(\"a\", \"b\")");
        CITED.put("file.inFolder(\"Reading\")", "inFolder(\"Reading\")");
        CITED.put("file.hasProperty(\"name\")", "hasProperty(\"name\")");
        CITED.put("file.asLink()", "asLink()");
        CITED.put("today() + \"7d\"", "today() + \"7d\"");
        CITED.put("file.mtime > now() - \"1w\"", "file.mtime > now() - \"1w\"");
        CITED.put("duration(\"7d\")", "duration(\"7d\")");
        CITED.put("date(\"2024-01-15\").format(\"YYYY-MM-DD\")", "format(\"YYYY-MM-DD\")");
        CITED.put("(pages / rating).round(1)", "(pages / rating).round(1)");
        CITED.put("note[\"unit price\"]", "note[\"unit price\"]");
        CITED.put("\"abc\".title()", "`title`");
        CITED.put("number(\"3\")", "number(x)");
        CITED.put("list(1)", "list(x)");
        CITED.put("max(1, 2)", "`max`");
        CITED.put("if(pages > 300, \"long\", \"short\")", "if(condition, then, else)");
        CITED.put("[1, 2].sum()", "`sum`");
        CITED.put("[\"a\", \"b\"].join(\", \")", "`join`");
        CITED.put("file.links", "file.links");
        CITED.put("file.backlinks", "file.backlinks");
        CITED.put("now().relative()", "relative()");
    }

    public static void main(String[] args) {
        String guide = BasesGuide.TEXT;
        int start = guide.indexOf("```yaml\n");
        int end = start < 0 ? -1 : guide.indexOf("```", start + 8);
        String example = start < 0 || end < 0 ? "" : guide.substring(start + 8, end);
        try {
            BaseSpec spec = BaseSpec.parse(example);
            check("the example has its views", spec.views().size() == 2);
            for (BaseSpec.View view : spec.views()) {
                BasesResult result = BasesQuery.run(spec, view, VAULT, null);
                int rows = result.groups().stream().mapToInt(group -> group.rows().size()).sum();
                check("the example's view " + view.name() + " shows the books", rows == 2);
                for (BasesResult.Group group : result.groups()) {
                    for (BasesResult.Row row : group.rows()) {
                        row.cells().forEach((column, value) -> check(
                                "the example's " + column + " works: " + value,
                                !(value instanceof BasesResult.CellError)));
                    }
                }
            }
        } catch (BasesException e) {
            check("the example reads as a base: " + e.getMessage(), false);
        }
        check("and the base's keys are explained", guide.contains("`filters`") && guide.contains("`formulas`")
                && guide.contains("`groupBy`") && guide.contains("`imageAspectRatio`")
                && guide.contains("query_base") && guide.contains("create_base"));

        StringBuilder yaml = new StringBuilder("formulas:\n");
        List<String> formulas = new ArrayList<>(CITED.keySet());
        List<String> order = new ArrayList<>();
        for (int i = 0; i < formulas.size(); i++) {
            String formula = formulas.get(i);
            check("the guide cites " + CITED.get(formula), guide.contains(CITED.get(formula)));
            yaml.append("  f").append(i).append(": '").append(formula.replace("'", "''")).append("'\n");
            order.add("formula.f" + i);
        }
        yaml.append("views:\n  - type: table\n    order: [").append(String.join(", ", order)).append("]\n");
        BaseSpec cited = BaseSpec.parse(yaml.toString());
        BasesResult result = BasesQuery.run(cited, cited.views().get(0), VAULT, null);
        BasesResult.Row first = result.groups().get(0).rows().get(0);
        for (int i = 0; i < formulas.size(); i++) {
            Object value = first.cells().get("formula.f" + i);
            check("the cited formula " + formulas.get(i) + " works: " + value,
                    !(value instanceof BasesResult.CellError));
        }

        System.out.println("\n-- Bases guide --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
