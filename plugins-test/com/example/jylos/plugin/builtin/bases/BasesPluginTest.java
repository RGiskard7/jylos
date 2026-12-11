package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * Behaviour of the Bases plugin over a small vault held in memory: reading a base's YAML,
 * filtering, sorting, grouping, limiting, formulas, summaries, {@code this}, and the HTML of
 * its table and list views.
 */
public final class BasesPluginTest {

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
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (same) {
            passed++;
        } else {
            failures.add(name + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    // ── A vault in memory ───────────────────────────────────────────────────

    private static Map<String, Object> props(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], BasesValues.fromProperty(keyValues[i + 1]));
        }
        return map;
    }

    private static final BasesFile DUNE = new BasesFile("dune", "Libros/Dune.md",
            props("autor", "Frank Herbert", "paginas", 600, "estado", "leído", "leido", "2024-03-01"),
            List.of("libro"), List.of(new BasesLink("Herbert", null, false)),
            LocalDateTime.of(2024, 1, 1, 10, 0), LocalDateTime.of(2024, 3, 1, 9, 0), 1200);
    private static final BasesFile HOBBIT = new BasesFile("hobbit", "Libros/Hobbit.md",
            props("autor", "Tolkien <J.R.R.>", "paginas", 300, "estado", "leyendo"),
            List.of("libro", "libro/fantasia"), List.of(),
            LocalDateTime.of(2024, 2, 1, 10, 0), LocalDateTime.of(2024, 2, 5, 9, 0), 800);
    private static final BasesFile HERBERT = new BasesFile("herbert", "Notas/Herbert.md",
            props(), List.of(), List.of(new BasesLink("Dune", null, false)),
            null, null, 100);
    private static final BasesFile DIARIO = new BasesFile("diario", "Notas/Diario.md",
            props("estado", "leído"), List.of("diario/2024"), List.of(), null, null, 50);

    private static final List<BasesFile> FILES = List.of(DUNE, HOBBIT, HERBERT, DIARIO);

    private static final BasesSource VAULT = new BasesSource() {
        @Override
        public List<BasesFile> files() {
            return FILES;
        }

        @Override
        public BasesFile resolve(BasesLink link, BasesFile from) {
            for (BasesFile file : FILES) {
                if (file.isNamed(link.target())) {
                    return file;
                }
            }
            return null;
        }

        @Override
        public List<BasesFile> backlinks(BasesFile file) {
            List<BasesFile> sources = new ArrayList<>();
            for (BasesFile source : FILES) {
                for (BasesLink link : source.links()) {
                    if (file.isNamed(link.target())) {
                        sources.add(source);
                    }
                }
            }
            return sources;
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

    private static List<String> names(BasesResult result) {
        List<String> names = new ArrayList<>();
        for (BasesResult.Group group : result.groups()) {
            for (BasesResult.Row row : group.rows()) {
                names.add(row.file().basename());
            }
        }
        return names;
    }

    private static BasesResult run(String yaml) {
        BaseSpec spec = BaseSpec.parse(yaml);
        return BasesQuery.run(spec, spec.views().get(0), VAULT, null);
    }

    private static BasesResult run(String yaml, BasesFile thisFile) {
        BaseSpec spec = BaseSpec.parse(yaml);
        return BasesQuery.run(spec, spec.views().get(0), VAULT, thisFile);
    }

    public static void main(String[] args) {
        // Reading the YAML.
        BaseSpec spec = BaseSpec.parse("""
                filters:
                  or:
                    - file.hasTag("libro")
                    - and:
                        - 'estado == "leído"'
                    - not:
                        - file.inFolder("Notas")
                formulas:
                  ppp: "paginas / 100"
                properties:
                  paginas:
                    displayName: Páginas
                summaries:
                  media: 'values.mean().round(1)'
                views:
                  - type: table
                    name: Libros
                    limit: 10
                    groupBy:
                      property: note.estado
                      direction: DESC
                    order:
                      - file.name
                      - paginas
                    sort:
                      - property: paginas
                        direction: DESC
                    summaries:
                      paginas: Sum
                  - type: list
                    name: Lista
                """);
        check("the top filter is an or", spec.filters() instanceof BaseSpec.Filter.Or);
        checkEquals("formulas by name", "paginas / 100", spec.formulas().get("ppp"));
        checkEquals("display names", "Páginas", spec.displayName("paginas"));
        checkEquals("display name of note.x is that of x", "Páginas", spec.displayName("note.paginas"));
        checkEquals("custom summaries", "values.mean().round(1)", spec.summaries().get("media"));
        checkEquals("two views", 2, spec.views().size());
        BaseSpec.View view = spec.views().get(0);
        checkEquals("view type", "table", view.type());
        checkEquals("view name", "Libros", view.name());
        checkEquals("view limit", 10, view.limit());
        checkEquals("group by", "note.estado", view.groupBy().property());
        check("group by descending", view.groupBy().descending());
        checkEquals("order", List.of("file.name", "paginas"), view.order());
        checkEquals("sort property", "paginas", view.sort().get(0).property());
        check("sort descending", view.sort().get(0).descending());
        checkEquals("view summaries", "Sum", view.summaries().get("paginas"));
        checkEquals("second view type", "list", spec.views().get(1).type());
        checkEquals("a base without views has a table", "table", BaseSpec.parse("filters: 'paginas > 1'").views().get(0).type());

        // Filters.
        checkEquals("no filter: every file, by name", List.of("Diario", "Dune", "Herbert", "Hobbit"),
                names(run("views:\n  - type: table\n")));
        checkEquals("a statement as the whole filter", List.of("Dune", "Hobbit"),
                names(run("filters: file.hasTag(\"libro\")\n")));
        checkEquals("nested tags count", List.of("Hobbit"),
                names(run("filters: file.hasTag(\"libro/fantasia\")\n")));
        checkEquals("a tag takes in the tags nested in it", List.of("Diario"),
                names(run("filters: file.hasTag(\"#diario\")\n")));
        checkEquals("and", List.of("Dune"),
                names(run("filters:\n  and:\n    - file.hasTag(\"libro\")\n    - 'paginas > 400'\n")));
        checkEquals("or", List.of("Diario", "Dune", "Hobbit"),
                names(run("filters:\n  or:\n    - file.hasTag(\"libro\")\n    - file.hasTag(\"diario\")\n")));
        checkEquals("not: none of them", List.of("Dune", "Hobbit"),
                names(run("filters:\n  not:\n    - file.inFolder(\"Notas\")\n")));
        checkEquals("view filters add to the base's", List.of("Hobbit"),
                names(run("filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n    filters: 'paginas < 400'\n")));

        // Sort and limit.
        checkEquals("sort descending", List.of("Dune", "Hobbit"),
                names(run("filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n    sort:\n      - property: paginas\n        direction: DESC\n")));
        checkEquals("sort ascending", List.of("Hobbit", "Dune"),
                names(run("filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n    sort:\n      - property: note.paginas\n        direction: ASC\n")));
        checkEquals("empty values sort last", List.of("Hobbit", "Dune", "Diario", "Herbert"),
                names(run("views:\n  - type: table\n    sort:\n      - property: paginas\n        direction: ASC\n")));
        checkEquals("limit", List.of("Hobbit"),
                names(run("filters: file.hasTag(\"libro\")\nviews:\n  - type: table\n    limit: 1\n    sort:\n      - property: paginas\n        direction: ASC\n")));

        // Formulas and columns.
        BasesResult withFormula = run("""
                filters: file.hasTag("libro")
                formulas:
                  ppp: "paginas / 100"
                  doble: "formula.ppp * 2"
                views:
                  - type: table
                    order: [file.name, formula.doble, autor]
                    sort:
                      - property: formula.ppp
                        direction: DESC
                """);
        checkEquals("columns as ordered", List.of("file.name", "formula.doble", "autor"), withFormula.columns());
        BasesResult.Row dune = withFormula.groups().get(0).rows().get(0);
        checkEquals("a formula using another", 12.0, dune.cells().get("formula.doble"));
        checkEquals("sort by a formula", "Dune", dune.file().basename());
        checkEquals("a view without order shows the file name", List.of("file.name"),
                run("views:\n  - type: table\n").columns());
        BasesResult circular = run("formulas:\n  a: 'formula.b'\n  b: 'formula.a'\nviews:\n  - type: table\n    order: [formula.a]\n");
        Object loop = circular.groups().get(0).rows().get(0).cells().get("formula.a");
        check("a formula that refers to itself is an error in its cell, not a crash",
                loop instanceof BasesResult.CellError error && error.message().contains("refers to itself"));

        // Grouping.
        BasesResult grouped = run("""
                filters: 'estado != null'
                views:
                  - type: table
                    groupBy:
                      property: estado
                      direction: ASC
                """);
        checkEquals("one group per value", 2, grouped.groups().size());
        checkEquals("groups in order", "leído", BasesValues.text(grouped.groups().get(0).key()));
        checkEquals("rows of a group", List.of("Diario", "Dune"),
                grouped.groups().get(0).rows().stream().map(r -> r.file().basename()).toList());
        BasesResult ordered = run("""
                filters: 'estado != null'
                views:
                  - type: table
                    groupBy:
                      property: estado
                      direction: ASC
                    groupOrder:
                      - leyendo
                """);
        checkEquals("groupOrder keeps and orders the groups listed", 1, ordered.groups().size());
        checkEquals("groupOrder's group", "leyendo", BasesValues.text(ordered.groups().get(0).key()));

        // Summaries.
        BasesResult summed = run("""
                filters: file.hasTag("libro")
                summaries:
                  media: 'values.mean().round(1)'
                views:
                  - type: table
                    order: [file.name, paginas, autor]
                    summaries:
                      paginas: Sum
                      autor: media
                """);
        checkEquals("default summary", 900.0, summed.summaries().get("paginas"));
        check("a custom summary over values with no number gives no value", summed.summaries().get("autor") == null);
        BasesResult averaged = run("filters: file.hasTag(\"libro\")\nsummaries:\n  media: 'values.mean().round(1)'\n"
                + "views:\n  - type: table\n    order: [paginas]\n    summaries:\n      paginas: media\n");
        checkEquals("custom summary", 450.0, averaged.summaries().get("paginas"));
        checkEquals("Average", 450.0, BasesSummaries.compute("Average", List.of(600.0, 300.0)));
        checkEquals("Median", 2.0, BasesSummaries.compute("Median", List.of(1.0, 2.0, 30.0)));
        checkEquals("Range", 300.0, BasesSummaries.compute("Range", List.of(600.0, 300.0)));
        checkEquals("Filled", 2.0, BasesSummaries.compute("Filled", List.of("a", "", 1.0)));
        checkEquals("Empty", 1.0, BasesSummaries.compute("Empty", List.of("a", "", 1.0)));
        checkEquals("Unique", 2.0, BasesSummaries.compute("Unique", List.of("a", "a", 1.0)));
        checkEquals("Checked", 2.0, BasesSummaries.compute("Checked", List.of(true, true, false)));
        checkEquals("Earliest", LocalDateTime.of(2024, 1, 1, 0, 0),
                BasesSummaries.compute("Earliest", List.of(LocalDateTime.of(2024, 3, 1, 0, 0), LocalDateTime.of(2024, 1, 1, 0, 0))));

        // this, links and files.
        checkEquals("this is the note showing the base", List.of("Dune"),
                names(run("filters: file.hasLink(this.file)\n", HERBERT)));
        checkEquals("this.file.name", List.of("Herbert"),
                names(run("filters: 'file.name == this.file.name'\n", HERBERT)));
        checkEquals("backlinks", List.of("Dune"),
                names(run("filters: 'file.backlinks.length > 0 && file.inFolder(\"Libros\")'\n")));
        checkEquals("a date property compared with a date", List.of("Dune"),
                names(run("filters: 'leido < date(\"2024-06-01\")'\n")));
        checkEquals("file.ext and file.folder", List.of("Diario", "Herbert"),
                names(run("filters: 'file.ext == \"md\" && file.folder == \"Notas\"'\n")));

        // Rendering.
        BaseSpec shown = BaseSpec.parse("""
                filters: file.hasTag("libro")
                properties:
                  paginas:
                    displayName: Páginas
                views:
                  - type: table
                    name: Tabla
                    order: [file.name, paginas, autor]
                    summaries:
                      paginas: Sum
                  - type: list
                    name: Lista
                    order: [file.name, autor]
                """);
        String html = BasesRunner.render(shown, VAULT, null, null);
        check("the table has the display name as header", html.contains(">Páginas</th>"));
        check("file.name is a link to the note", html.contains("data-target=\"Libros/Dune\"") && html.contains(">Dune</a>"));
        check("text is escaped", html.contains("Tolkien &lt;J.R.R.&gt;") && !html.contains("<J.R.R.>"));
        check("a number is written without .0", html.contains(">600<") && !html.contains("600.0"));
        check("the summary is under its column", html.contains("bases-summary") && html.contains(">900<"));
        check("every view is drawn, each with its name", html.contains(">Tabla<") && html.contains(">Lista<"));
        check("the list view draws a list", html.contains("<ul class=\"bases-list\""));
        check("the views can be switched without scripts", html.contains("type=\"radio\"") && !html.contains("<script"));
        check("the block handles its own clicks in Live Preview", html.contains("data-jylos-interactive"));
        String averaged7 = BasesRunner.render("filters: file.hasTag(\"libro\")\nformulas:\n  septimo: 'paginas / 7'\n"
                + "views:\n  - type: table\n    order: [file.name, formula.septimo]\n    summaries:\n      formula.septimo: Average\n",
                VAULT, null, null);
        check("a summary is written with two decimals at most", averaged7.contains(">64.29<") && !averaged7.contains("64.2857"));

        // A date with a time zone (the app's file dates are in UTC) is the local time it stands for.
        TimeZone saved = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
        try {
            checkEquals("a UTC date in local time", LocalDateTime.of(2026, 12, 1, 15, 56, 54, 123_000_000),
                    BasesValues.parseDate("2026-12-01T14:56:54.123456Z"));
            checkEquals("a date with an offset in local time", LocalDateTime.of(2024, 7, 1, 12, 0),
                    BasesValues.parseDate("2024-07-01T08:00:00-02:00"));
            checkEquals("a date without a zone stays as written", LocalDateTime.of(2024, 7, 1, 8, 0),
                    BasesValues.parseDate("2024-07-01 08:00"));
        } finally {
            TimeZone.setDefault(saved);
        }

        String broken = BasesRunner.render("filters: [unclosed", VAULT, null, null);
        check("bad YAML shows an error", broken.contains("bases-error"));
        String unknown = BasesRunner.render("filters: 'nope(1)'", VAULT, null, null);
        check("an unknown function shows an error naming it", unknown.contains("bases-error") && unknown.contains("nope"));
        String empty = BasesRunner.render("filters: 'paginas > 10000'", VAULT, null, null);
        check("no results says so", empty.contains("bases-empty"));

        System.out.println("\n-- Bases plugin --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
