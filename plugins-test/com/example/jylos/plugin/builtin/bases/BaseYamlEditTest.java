package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Changes made to a base from its view (sort, filter, properties shown, a new view) are written
 * into its YAML where they go, and the rest of the text stays as it was written: comments,
 * quotes, order and spacing of every other key and every other view.
 */
public final class BaseYamlEditTest {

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
            failures.add(name + ":\n--- expected\n" + expected + "\n--- but was\n" + actual);
        }
    }

    private static final String BASE = """
            # Mis libros
            filters:
              and:
                - file.hasTag("libro")   # solo libros
            views:
              - type: table
                name: "Todos"
                order:
                  - file.name
                  - autor   # quien
                limit: 10
              - type: list
                name: Leídos
                filters: 'estado == "leído"'
            """;

    private static Map<String, Object> sort(String property, String direction) {
        Map<String, Object> sort = new LinkedHashMap<>();
        sort.put("property", property);
        sort.put("direction", direction);
        return sort;
    }

    public static void main(String[] args) {
        // A key a view has: its value, and nothing else, changes.
        String order = BaseYamlEdit.setViewKey(BASE, 0, "order", List.of("file.name", "paginas", "autor"));
        checkEquals("a list a view has is replaced where it is", BASE.replace("""
                    order:
                      - file.name
                      - autor   # quien
                """, """
                    order: [file.name, paginas, autor]   # quien
                """), order);
        checkEquals("and reads back", List.of("file.name", "paginas", "autor"),
                BaseSpec.parse(order).views().get(0).order());

        // A key a view has not: added after its last key, at its keys' indentation.
        String sorted = BaseYamlEdit.setViewKey(BASE, 0, "sort", List.of(sort("paginas", "DESC")));
        checkEquals("a key is added at the end of the view", BASE.replace("""
                    limit: 10
                """, """
                    limit: 10
                    sort: [{property: paginas, direction: DESC}]
                """), sorted);
        BaseSpec.View first = BaseSpec.parse(sorted).views().get(0);
        check("and reads back", first.sort().size() == 1 && first.sort().get(0).property().equals("paginas")
                && first.sort().get(0).descending());

        // The last view, the last key of the text.
        String filtered = BaseYamlEdit.setViewKey(BASE, 1, "filters",
                Map.of("and", List.of("estado == \"leído\"", "paginas > 300")));
        checkEquals("a scalar is replaced by a filter", BASE.replace("""
                    filters: 'estado == "leído"'
                """, """
                    filters: {and: [estado == "leído", paginas > 300]}
                """), filtered);
        check("the filter reads back", BaseSpec.parse(filtered).views().get(1).filters() instanceof BaseSpec.Filter.And);

        // A key taken out: its lines go.
        String unlimited = BaseYamlEdit.setViewKey(BASE, 0, "limit", null);
        checkEquals("a key taken out goes with its line", BASE.replace("    limit: 10\n", ""), unlimited);
        String noOrder = BaseYamlEdit.setViewKey(BASE, 0, "order", null);
        checkEquals("a block taken out goes with its lines", BASE.replace("""
                    order:
                      - file.name
                      - autor   # quien
                """, ""), noOrder);
        checkEquals("taking out a key it does not have changes nothing", BASE,
                BaseYamlEdit.setViewKey(BASE, 1, "limit", null));

        // A view written in one line.
        String flow = "views:\n  - {type: table, name: A}\n";
        checkEquals("a key added to a view in one line", "views:\n  - {type: table, name: A, limit: 5}\n",
                BaseYamlEdit.setViewKey(flow, 0, "limit", 5));
        checkEquals("a key replaced in a view in one line", "views:\n  - {type: table, name: B}\n",
                BaseYamlEdit.setViewKey(flow, 0, "name", "B"));

        // Text that needs quotes is quoted.
        String named = BaseYamlEdit.setViewKey(BASE, 1, "name", "Leídos: 2024, #fav");
        checkEquals("a name with signs reads back", "Leídos: 2024, #fav", BaseSpec.parse(named).views().get(1).name());

        // A new view, at the end of the views, as the others are written.
        Map<String, Object> cards = new LinkedHashMap<>();
        cards.put("type", "cards");
        cards.put("name", "Galería");
        String added = BaseYamlEdit.addView(BASE, cards);
        checkEquals("a new view goes after the last", BASE + "  - type: cards\n    name: Galería\n", added);
        checkEquals("three views read back", 3, BaseSpec.parse(added).views().size());
        checkEquals("a base with no views gets them", "filters: file.hasTag(\"x\")\nviews:\n  - type: cards\n    name: Galería\n",
                BaseYamlEdit.addView("filters: file.hasTag(\"x\")\n", cards));
        checkEquals("a base with no line end at its end", "views:\n  - type: table\n  - type: cards\n    name: Galería\n",
                BaseYamlEdit.addView("views:\n  - type: table", cards));
        checkEquals("views written in one line", "views: [{type: table}, {type: cards, name: Galería}]\n",
                BaseYamlEdit.addView("views: [{type: table}]\n", cards));
        checkEquals("an empty base", "views:\n  - type: cards\n    name: Galería\n", BaseYamlEdit.addView("", cards));

        // Windows line ends stay.
        String crlf = BASE.replace("\n", "\r\n");
        String crlfSorted = BaseYamlEdit.setViewKey(crlf, 0, "sort", List.of(sort("autor", "ASC")));
        check("Windows line ends stay", crlfSorted.contains("    limit: 10\r\n    sort: [{property: autor, direction: ASC}]\r\n")
                && !crlfSorted.replace("\r\n", "").contains("\n"));

        // What cannot be done says so.
        check("a view that is not there", fails(() -> BaseYamlEdit.setViewKey(BASE, 5, "limit", 1)));
        check("a base that does not read", fails(() -> BaseYamlEdit.setViewKey("views: [", 0, "limit", 1)));

        System.out.println("\n-- Bases YAML edits --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static boolean fails(Runnable edit) {
        try {
            edit.run();
            return false;
        } catch (BasesException e) {
            return true;
        }
    }
}
