package com.example.jylos.plugin.builtin.dataview;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.PreviewContext;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.NoteService;

/**
 * Behavioural checks for the Dataview plugin, run by scripts/test-plugins.sh.
 *
 * <p>Lives outside the Maven module because plugin sources are compiled against the app
 * as an external JAR, not as part of it — the same way a third-party plugin would be. A
 * plain main() keeps the plugin build free of a test-framework dependency.</p>
 */
public final class DataviewPluginTest {

    private static int passed;
    private static int failed;

    static class FakeSource implements PageSource {
        private final List<Page> pages = new ArrayList<>();

        void add(String id, String title, String folder, String content) {
            Note note = new Note(id, title, content);
            note.setCreatedDate("2026-01-05T10:00:00Z");
            note.setModifiedDate("2026-02-10T12:30:00Z");
            pages.add(PageParser.parse(note, folder, id));
        }

        void linkUp() {
            for (Page source : pages) {
                for (Link out : source.outlinks()) {
                    Page target = pageByTitle(out.target());
                    if (target != null && target != source) {
                        target.addInlink(source.title());
                    }
                }
            }
        }

        @Override public List<Page> pages() { return pages; }

        @Override public Page pageByTitle(String title) {
            for (Page page : pages) {
                if (page.title().equalsIgnoreCase(title)) return page;
            }
            return null;
        }
    }

    private static FakeSource vault() {
        FakeSource source = new FakeSource();
        source.add("books/dune.md", "Dune", "books", """
                ---
                tags: [book, scifi]
                rating: 5
                author: Frank Herbert
                published: 1965-08-01
                genres: [scifi, classic]
                ---
                A desert planet. Links to [[Foundation]].

                status:: read
                - [ ] Re-read part two [due:: 2026-03-01]
                - [x] Write review
                """);
        source.add("books/foundation.md", "Foundation", "books", """
                ---
                tags:
                  - book
                  - scifi
                rating: 4
                author: Isaac Asimov
                ---
                Psychohistory. #classic

                - [ ] Finish trilogy
                """);
        source.add("notes/meeting.md", "Meeting", "notes", """
                ---
                tags: [work]
                rating: 2
                ---
                Discussed [[Dune]].
                priority:: high
                - [ ] Send summary
                """);
        source.add("archive/old.md", "Old Note", "archive", """
                ---
                tags: [book]
                rating: 1
                ---
                Archived.
                """);
        source.linkUp();
        return source;
    }

    private static String run(FakeSource source, String query, Page current) {
        return DataviewRenderer.render(new QueryEngine(source).run(DqlParser.parse(query), current));
    }

    private static Object eval(String expression, FakeSource source, Page page) {
        return new DqlEvaluator(source, page).evaluate(DqlParser.parseExpression(expression), DqlEvaluator.Row.of(page));
    }

    /** Whether {@code value} is the number {@code expected}; false for null, so a failure reports instead of crashing. */
    private static boolean isNumber(Object value, double expected) {
        Double number = DqlValue.asNumber(value);
        return number != null && number == expected;
    }

    private static void checkExpressionSyntax(FakeSource source, Page dune) {
        // and / or bind equally, left to right: (true or false) and false.
        check("and/or read left to right", Boolean.FALSE.equals(eval("true or false and false", source, dune)),
                String.valueOf(eval("true or false and false", source, dune)));
        check("and/or read left to right, the other way",
                Boolean.TRUE.equals(eval("false and false or true", source, dune)),
                String.valueOf(eval("false and false or true", source, dune)));

        // A lambda sees the fields of the page it was written on.
        Object scaled = eval("map([1, 2], (x) => x * rating)", source, dune);
        check("a lambda reads the page's fields", DqlValue.asList(scaled).size() == 2
                && isNumber(DqlValue.asList(scaled).get(1), 10.0), String.valueOf(scaled));
        Object reduced = eval("reduce([1, 2, 3, 4], (a, b) => a + b)", source, dune);
        check("reduce folds from the first element", isNumber(reduced, 10.0), String.valueOf(reduced));
        Object byOperator = eval("reduce([\"a\", \"b\"], \"+\")", source, dune);
        check("reduce with an operator", "ab".equals(byOperator), String.valueOf(byOperator));
        check("typeof a lambda is function", "function".equals(eval("typeof((x) => x)", source, dune)),
                String.valueOf(eval("typeof((x) => x)", source, dune)));
        String error = null;
        try {
            eval("(1)(2)", source, dune);
        } catch (DqlException e) {
            error = e.getMessage();
        }
        check("calling a number says only a function can be called",
                error != null && error.contains("only a function"), String.valueOf(error));

        // A name may hold a dash; with spaces around it, '-' still subtracts.
        Page withDash = PageParser.parse(new Note("Game.md", "Game", "time-played:: 12\ntime:: 5\nplayed:: 2"),
                "", "Game.md");
        check("a dash inside a name is part of it",
                isNumber(eval("time-played", source, withDash), 12.0),
                String.valueOf(eval("time-played", source, withDash)));
        check("a dash between spaces subtracts", isNumber(eval("time - played", source, withDash), 3.0),
                String.valueOf(eval("time - played", source, withDash)));

        // Date shorthands inside date(…).
        LocalDate today = LocalDate.now();
        check("date(som) is the first of the month", today.withDayOfMonth(1).equals(eval("date(som)", source, dune)),
                String.valueOf(eval("date(som)", source, dune)));
        check("date(start-of-year) is the first of the year",
                today.withDayOfYear(1).equals(eval("date(start-of-year)", source, dune)),
                String.valueOf(eval("date(start-of-year)", source, dune)));
        Object endOfMonth = eval("date(eom)", source, dune);
        check("date(eom) is the last day of the month", endOfMonth instanceof LocalDateTime end
                && end.toLocalDate().equals(today.withDayOfMonth(today.lengthOfMonth())), String.valueOf(endOfMonth));
        Object weekday = eval("date(sow).weekday", source, dune);
        check("date(sow) is a Monday", isNumber(weekday, 1.0), String.valueOf(weekday));
        check("date(2021-01-14) without quotes is that date",
                LocalDate.of(2021, 1, 14).equals(eval("date(2021-01-14)", source, dune)),
                String.valueOf(eval("date(2021-01-14)", source, dune)));

        // A column's header is what was written.
        String table = stripStyles(run(source, "TABLE WITHOUT ID length(file.tasks) FROM \"books\"", dune));
        check("a column header is the expression as written", table.contains(">length(file.tasks)<"), table);
    }

    /** Stands in for PluginContext.renderMarkdown: marks what it was handed. */
    private static final DataviewRenderer.Cells MARKED = markdown -> "<md>" + markdown + "</md>";

    private static void checkMarkdownCells() {
        FakeSource vault = new FakeSource();
        vault.add("Dune.md", "Dune", "", "---\ncover: \"![[dune.png]]\"\nplain: hello there\n"
                + "styled: \"**bold** <img src=x onerror=alert(1)>\"\n---\n#book\n");
        vault.add("Other.md", "Other", "", "#book\n");
        vault.linkUp();
        Page dune = vault.pageByTitle("Dune");
        QueryEngine engine = new QueryEngine(vault);

        String table = DataviewRenderer.render(engine.run(DqlParser.parse(
                "TABLE WITHOUT ID cover, plain, styled FROM #book WHERE file.name = \"Dune\""), dune), MARKED);
        check("a cell with an embed goes to the host's Markdown", table.contains("<md>![[dune.png]]</md>"), table);
        check("a cell of plain text stays plain", table.contains(">hello there<") && !table.contains("<md>hello"),
                table);
        check("Markdown in a cell keeps its HTML as text", table.contains("<md>**bold** &lt;img src=x")
                && !table.contains("<img src=x"), table);
        String plainTable = DataviewRenderer.render(engine.run(DqlParser.parse(
                "TABLE WITHOUT ID styled FROM #book WHERE file.name = \"Dune\""), dune));
        check("without the host, a cell is escaped text", plainTable.contains("**bold** &lt;img")
                && !plainTable.contains("<md>"), plainTable);

        String embedded = DataviewRenderer.render(engine.run(DqlParser.parse(
                "LIST WITHOUT ID embed(file.link) WHERE file.name = \"Other\""), dune), MARKED);
        check("embed(link) draws the note embedded", embedded.contains("<md>![[Other]]</md>"), embedded);
        String notEmbedded = DataviewRenderer.render(engine.run(DqlParser.parse(
                "LIST WITHOUT ID embed(file.link, false) WHERE file.name = \"Other\""), dune), MARKED);
        check("embed(link, false) is the plain link", !notEmbedded.contains("<md>")
                && notEmbedded.contains("jylos://open-note/Other"), notEmbedded);
        Object literal = new DqlEvaluator(vault, dune).evaluate(DqlParser.parseExpression("![[Other]]"),
                DqlEvaluator.Row.of(dune));
        check("![[link]] in an expression is an embedded link", literal instanceof Link link && link.embed()
                && "Other".equals(link.target()), String.valueOf(literal));

        DataviewRunner runner = new DataviewRunner(vault);
        String inline = runner.renderInline("= this.file.name", dune, MARKED);
        check("an inline query renders for Live Preview", inline != null && inline.contains("Dune")
                && inline.contains("dataview-inline"), String.valueOf(inline));
        check("a span that is not an expression is left as code", runner.renderInline("= 1 +", dune, MARKED) == null,
                String.valueOf(runner.renderInline("= 1 +", dune, MARKED)));
    }

    private static void checkFileFieldsAndFunctions() {
        FakeSource vault = new FakeSource();
        vault.add("Journal/2024-03-17 Sunday.md", "2024-03-17 Sunday", "Journal",
                "---\nRating: 5\naliases: [Sunday walk, Rest day]\n---\nWalk:: long\n");
        vault.add("Plan.md", "Plan", "", "---\ndate: 2025-01-02\n---\nbody\n");
        vault.linkUp();
        Page day = vault.pageByTitle("2024-03-17 Sunday");
        Page plan = vault.pageByTitle("Plan");
        check("file.ext", "md".equals(eval(vault, day, "file.ext")), String.valueOf(eval(vault, day, "file.ext")));
        check("file.aliases", String.valueOf(eval(vault, day, "file.aliases")).equals("[Sunday walk, Rest day]"),
                String.valueOf(eval(vault, day, "file.aliases")));
        check("file.day from the name", LocalDate.of(2024, 3, 17).equals(eval(vault, day, "file.day")),
                String.valueOf(eval(vault, day, "file.day")));
        check("file.day from a date field", LocalDate.of(2025, 1, 2).equals(eval(vault, plan, "file.day")),
                String.valueOf(eval(vault, plan, "file.day")));
        check("file.frontmatter has the properties only, as written",
                isNumber(eval(vault, day, "file.frontmatter[\"Rating\"]"), 5)
                        && eval(vault, day, "file.frontmatter.walk") == null,
                String.valueOf(eval(vault, day, "file.frontmatter")));
        check("product", isNumber(eval(vault, day, "product([2, 3, 4])"), 24),
                String.valueOf(eval(vault, day, "product([2, 3, 4])")));
        Object money = eval(vault, day, "currencyformat(1234.5, \"EUR\")");
        check("currencyformat", String.valueOf(money).contains("€") && String.valueOf(money).replaceAll("\\D", "")
                .startsWith("123450"), String.valueOf(money));
        check("durationformat", "1 days, 3 h".equals(eval(vault, day, "durationformat(dur(\"1 day 3 hours\"), \"d 'days', h 'h'\")")),
                String.valueOf(eval(vault, day, "durationformat(dur(\"1 day 3 hours\"), \"d 'days', h 'h'\")")));
        check("localtime keeps the clock time", LocalDate.of(2024, 3, 17)
                .equals(eval(vault, day, "localtime(date(2024-03-17))")), String.valueOf(eval(vault, day,
                        "localtime(date(2024-03-17))")));
        check("a large whole number reads without an exponent", "3041844187830523".equals(
                        DqlValue.toDisplayString(eval(vault, day, "hash(\"2024-03-17\", \"Home\")"))),
                DqlValue.toDisplayString(eval(vault, day, "hash(\"2024-03-17\", \"Home\")")));
        check("contains in text minds case, icontains does not",
                Boolean.FALSE.equals(eval(vault, day, "contains(\"Hello\", \"hello\")"))
                        && Boolean.TRUE.equals(eval(vault, day, "icontains(\"Hello\", \"hello\")")),
                String.valueOf(eval(vault, day, "contains(\"Hello\", \"hello\")")));
    }

    private static void checkListsAndTasks() {
        FakeSource vault = new FakeSource();
        vault.add("Plan.md", "Plan", "", String.join("\n",
                "# Trip",
                "- [ ] Pack #travel",
                "    - [x] Socks",
                "    - [ ] Charger",
                "        - note: the black one",
                "- [x] Book train ✅ 2026-02-01",
                "    - [x] Pay",
                "- plain item",
                "- [x] Done parent",
                "    - [ ] Open child",
                "",
                "city:: Madrid, Spain",
                "numbers:: 1, 2, 3"));
        vault.linkUp();
        Page plan = vault.pageByTitle("Plan");
        check("file.lists has every item, file.tasks the checkboxes",
                isNumber(eval(vault, plan, "length(file.lists)"), 9) && isNumber(eval(vault, plan, "length(file.tasks)"), 7),
                eval(vault, plan, "length(file.lists)") + " / " + eval(vault, plan, "length(file.tasks)"));
        check("children and parent", isNumber(eval(vault, plan, "length(file.tasks[0].children)"), 2)
                        && isNumber(eval(vault, plan, "file.tasks[1].parent"), 1)
                        && eval(vault, plan, "file.tasks[0].parent") == null,
                eval(vault, plan, "length(file.tasks[0].children)") + " / " + eval(vault, plan, "file.tasks[1].parent"));
        check("fullyCompleted needs every subtask done",
                Boolean.FALSE.equals(eval(vault, plan, "file.tasks[0].fullyCompleted"))
                        && Boolean.TRUE.equals(eval(vault, plan, "file.tasks[3].fullyCompleted"))
                        && Boolean.TRUE.equals(eval(vault, plan, "file.tasks[5].completed"))
                        && Boolean.FALSE.equals(eval(vault, plan, "file.tasks[5].fullyCompleted")),
                eval(vault, plan, "file.tasks[0].fullyCompleted") + " / " + eval(vault, plan, "file.tasks[3].fullyCompleted"));
        check("a task's section and tags", "Trip".equals(eval(vault, plan, "meta(file.tasks[0].section).subpath"))
                        && "[#travel]".equals(String.valueOf(eval(vault, plan, "file.tasks[0].tags"))),
                eval(vault, plan, "file.tasks[0].section") + " / " + eval(vault, plan, "file.tasks[0].tags"));
        check("a completion emoji is a date", LocalDate.of(2026, 2, 1).equals(eval(vault, plan, "file.tasks[3].completion")),
                String.valueOf(eval(vault, plan, "file.tasks[3].completion")));
        check("a value with commas that are not all values stays text",
                "Madrid, Spain".equals(eval(vault, plan, "city")), String.valueOf(eval(vault, plan, "city")));
        check("values separated by commas are a list", "[1.0, 2.0, 3.0]".equals(String.valueOf(eval(vault, plan, "numbers"))),
                String.valueOf(eval(vault, plan, "numbers")));

        String tasks = stripStyles(run(vault, "TASK WHERE !completed", plan));
        int pack = tasks.indexOf("Pack");
        int charger = tasks.indexOf("Charger");
        check("TASK nests a matching subtask under its matching parent, once",
                pack >= 0 && charger > pack && tasks.indexOf("Charger", charger + 1) < 0
                        && tasks.substring(pack, charger).contains("<ul"), tasks);
        check("TASK shows a matching task's subtasks even when they do not match",
                tasks.contains("Socks") && tasks.indexOf("Socks") > pack, tasks);
    }

    private static void checkTaskToggle() {
        String note = "---\nrating: 5\n---\n# Trip\n- [ ] Pack [due:: 2026-12-20]\n    - [x] Socks\n";
        // Lines count from the body, after the properties, as PageParser numbers them.
        String ticked = TaskToggle.toggle(note, 1, "Pack");
        check("ticking writes only the checkbox",
                ("---\nrating: 5\n---\n# Trip\n- [x] Pack [due:: 2026-12-20]\n    - [x] Socks\n").equals(ticked),
                String.valueOf(ticked));
        String unticked = TaskToggle.toggle(note, 2, "Socks");
        check("unticking a done task", ("---\nrating: 5\n---\n# Trip\n- [ ] Pack [due:: 2026-12-20]\n    - [ ] Socks\n")
                .equals(unticked), String.valueOf(unticked));
        check("a line that is no longer that task is left alone",
                TaskToggle.toggle(note, 1, "Unpack") == null && TaskToggle.toggle(note, 0, "Trip") == null
                        && TaskToggle.toggle(note, 9, "Pack") == null,
                TaskToggle.toggle(note, 1, "Unpack") + " / " + TaskToggle.toggle(note, 0, "Trip"));
        check("CRLF line ends are kept", "- [x] A\r\n- [ ] B\r\n".equals(TaskToggle.toggle("- [ ] A\r\n- [ ] B\r\n", 0, "A")),
                String.valueOf(TaskToggle.toggle("- [ ] A\r\n- [ ] B\r\n", 0, "A")));

        FakeSource vault = new FakeSource();
        vault.add("Trip.md", "Trip", "", note);
        vault.linkUp();
        String html = DataviewRenderer.render(new QueryEngine(vault).run(DqlParser.parse("TASK"), null), null,
                (page, task) -> "act:" + page.id() + ":" + task.line());
        check("a task's checkbox carries its action and is not disabled",
                html.contains("data-jylos-action=\"act:Trip.md:1\"") && !html.contains("disabled"), html);
    }

    private static void checkCalendar() {
        FakeSource vault = new FakeSource();
        vault.add("Launch.md", "Launch", "", "---\ndue: 2026-01-05\n---\nbody");
        vault.add("Review.md", "Review", "", "---\ndue: 2026-01-05\n---\nbody");
        vault.add("Trip.md", "Trip", "", "---\ndue: 2026-03-20\n---\nbody");
        vault.add("Undated.md", "Undated", "", "no date");
        vault.add("Odd.md", "Odd", "", "---\ndue: soon\n---\nbody");
        vault.linkUp();
        Ast.Query query = DqlParser.parse("CALENDAR due WHERE due");
        check("CALENDAR parses with its date field", query.kind() == Ast.Kind.CALENDAR && query.columns().size() == 1,
                String.valueOf(query));
        // A language whose weeks start on Sunday, so the Monday start is the calendar's own.
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.US);
        String html;
        try {
            html = DataviewRenderer.renderCalendar(new QueryEngine(vault).run(query, null), LocalDate.of(2026, 2, 15));
        } finally {
            Locale.setDefault(before);
        }
        int january = html.indexOf("data-month=\"2026-01\"");
        int february = html.indexOf("data-month=\"2026-02\"");
        int march = html.indexOf("data-month=\"2026-03\"");
        check("a month for each month with notes, and today's", january > 0 && february > january && march > february,
                january + " / " + february + " / " + march);
        check("no months without notes beyond today's", !html.contains("data-month=\"2026-04\"")
                && !html.contains("data-month=\"2025-12\""), html);
        check("today's month is the one shown first",
                html.matches("(?s).*<input[^>]* checked data-pick=\"2026-02\".*")
                        && html.split("<input[^>]* checked ", -1).length == 2, html);
        String day5 = html.substring(html.indexOf("data-day=\"2026-01-05\""));
        day5 = day5.substring(0, day5.indexOf("</td>"));
        check("each note is a link on its day", day5.contains("data-target=\"Launch\"")
                && day5.contains("data-target=\"Review\"") && day5.contains("title=\"Review\""), day5);
        String jan = html.substring(january, html.indexOf("data-day=\"2026-01-01\""));
        check("weeks start on Monday, as in the Calendar plugin (January 2026 starts on a Thursday)",
                jan.split("<td></td>", -1).length - 1 == 3, jan);
        check("notes without a date are left out", !html.contains("Undated") && !html.contains("data-target=\"Odd\""),
                html);
        check("the calendar handles its own clicks in the editor", html.contains("data-jylos-interactive"), "");
        String empty = DataviewRenderer.renderCalendar(new QueryEngine(vault).run(
                DqlParser.parse("CALENDAR due WHERE file.name = \"Nope\""), null), LocalDate.of(2026, 2, 15));
        check("with no notes, today's month alone", empty.contains("data-month=\"2026-02\"")
                && empty.split("data-month=", -1).length == 2, empty);
    }

    private static void checkCsvSource() {
        String csv = "name,age,city\nAna,34,\"Madrid, Spain\"\nLuis,28,Lima\n\"Eva \"\"E\"\"\",41,Quito\n";
        List<Page> rows = CsvRows.parse(csv, "people.csv");
        check("a CSV gives one row per line", rows.size() == 3, String.valueOf(rows.size()));
        check("quoted cells keep their commas and quotes", rows.size() == 3
                && "Madrid, Spain".equals(rows.get(0).resolve("city")) && "Eva \"E\"".equals(rows.get(2).resolve("name")),
                rows.isEmpty() ? "" : rows.get(0).resolve("city") + " / " + rows.get(rows.size() - 1).resolve("name"));
        check("numbers in a CSV are numbers", rows.size() == 3 && isNumber(rows.get(1).resolve("age"), 28),
                rows.isEmpty() ? "" : String.valueOf(rows.get(1).resolve("age")));

        FakeSource vault = new FakeSource() {
            @Override
            public List<Page> csvRows(String path) {
                return "people.csv".equals(path) ? CsvRows.parse(csv, path) : List.of();
            }
        };
        vault.add("Note.md", "Note", "", "body");
        String table = stripStyles(run(vault, "TABLE WITHOUT ID name, city FROM csv(\"people.csv\") WHERE age > 30 SORT age",
                null));
        check("FROM csv() queries the rows", table.contains(">Ana<") && table.contains(">Eva &quot;E&quot;<")
                && !table.contains(">Luis<") && table.indexOf(">Ana<") < table.indexOf(">Eva"), table);
        check("a missing CSV has no rows", stripStyles(run(vault, "LIST FROM csv(\"nope.csv\")", null))
                .contains("No results"), "");
    }

    private static void check(String name, boolean condition, String detail) {
        if (condition) {
            passed++;
            System.out.println("  PASS  " + name);
        } else {
            failed++;
            System.out.println("  FAIL  " + name + "  -> " + detail);
        }
    }

    public static void main(String[] args) {
        FakeSource source = vault();
        Page dune = source.pageByTitle("Dune");

        System.out.println("\n-- metadata extraction --");
        check("frontmatter scalar", "Frank Herbert".equals(dune.resolve("author")),
                String.valueOf(dune.resolve("author")));
        check("frontmatter number is numeric", DqlValue.asNumber(dune.resolve("rating")) == 5.0,
                String.valueOf(dune.resolve("rating")));
        check("frontmatter inline list", DqlValue.asList(dune.resolve("genres")).size() == 2,
                String.valueOf(dune.resolve("genres")));
        check("frontmatter block list (Foundation tags)",
                source.pageByTitle("Foundation").tags().contains("#book"),
                String.valueOf(source.pageByTitle("Foundation").tags()));
        check("frontmatter date typed", dune.resolve("published") instanceof java.time.LocalDate,
                String.valueOf(dune.resolve("published")));
        check("inline field key:: value", "read".equals(dune.resolve("status")),
                String.valueOf(dune.resolve("status")));
        check("body #tag collected", source.pageByTitle("Foundation").tags().contains("#classic"),
                String.valueOf(source.pageByTitle("Foundation").tags()));
        check("tasks parsed", dune.tasks().size() == 2, String.valueOf(dune.tasks().size()));
        check("task completion", dune.tasks().get(1).completed(), "second task should be done");
        check("task inline field", dune.tasks().get(0).fields().containsKey("due"),
                String.valueOf(dune.tasks().get(0).fields()));
        check("task text strips bracket field",
                !dune.tasks().get(0).text().contains("due::"), dune.tasks().get(0).text());
        check("outlinks", dune.outlinks().size() == 1 && dune.outlinks().get(0).target().equals("Foundation"),
                String.valueOf(dune.outlinks()));
        check("inlinks resolved", DqlValue.toDisplayString(
                        ((java.util.Map<?, ?>) dune.fileObject()).get("inlinks")).contains("Meeting"),
                String.valueOf(dune.fileObject().get("inlinks")));

        System.out.println("\n-- TABLE --");
        String table = run(source, "TABLE rating AS \"Score\" FROM #book SORT rating DESC", dune);
        check("table renders rows", table.contains("<table") && table.contains("Score"), table);
        check("table ordered desc", table.indexOf("Dune") < table.indexOf("Foundation"), table);
        check("table has file column", table.contains(">File<"), table);

        String withoutId = run(source, "TABLE WITHOUT ID rating FROM #book", dune);
        check("WITHOUT ID drops file column", !withoutId.contains(">File<"), withoutId);

        System.out.println("\n-- WHERE / operators --");
        String where = run(source, "TABLE rating FROM #book WHERE rating >= 4", dune);
        check("where numeric filter", where.contains("Dune") && where.contains("Foundation")
                && !where.contains("Old Note"), where);
        String andOr = run(source, "LIST WHERE rating > 3 AND contains(author, \"Herbert\")", dune);
        check("where AND + contains()", andOr.contains("Dune") && !andOr.contains("Foundation"), andOr);
        String negated = run(source, "LIST FROM #book AND -\"archive\"", dune);
        check("FROM negation excludes folder", !negated.contains("Old Note"), negated);

        System.out.println("\n-- FROM sources --");
        check("FROM folder", run(source, "LIST FROM \"books\"", dune).contains("Dune"), "");
        String incoming = run(source, "LIST FROM [[Dune]]", dune);
        check("FROM [[link]] = pages linking to it",
                incoming.contains("Meeting") && !incoming.contains("Foundation"), incoming);
        String outgoing = run(source, "LIST FROM outgoing([[Dune]])", dune);
        check("FROM outgoing()", outgoing.contains("Foundation") && !outgoing.contains("Meeting"), outgoing);

        System.out.println("\n-- LIMIT / GROUP BY / FLATTEN --");
        String limited = run(source, "LIST FROM #book LIMIT 1", dune);
        check("LIMIT caps rows", limited.split("<li>").length - 1 == 1, limited);
        String grouped = run(source, "TABLE rating FROM #book GROUP BY author", dune);
        check("GROUP BY buckets", grouped.contains("dataview-group-header")
                && grouped.contains("Frank Herbert"), grouped);
        String flattened = run(source, "LIST genre FROM #book FLATTEN genres AS genre WHERE genre = \"classic\"", dune);
        check("FLATTEN + filter on binding",
                flattened.contains("classic") && !flattened.contains("scifi"), flattened);

        // As in Dataview: LIST with a field shows each note's link and the value; WITHOUT ID,
        // only the value.
        String listField = run(source, "LIST author FROM #book WHERE file.name = \"Dune\"", dune);
        check("LIST field: the note's link, then its value",
                listField.matches("(?s).*<li><a class=\"wikilink\"[^>]*>Dune</a>: Frank Herbert</li>.*"), listField);
        String listWithoutId = run(source, "LIST WITHOUT ID author FROM #book WHERE file.name = \"Dune\"", dune);
        check("LIST WITHOUT ID field: only the value",
                listWithoutId.contains("<li>Frank Herbert</li>"), listWithoutId);

        System.out.println("\n-- TASK --");
        String tasks = run(source, "TASK WHERE !completed", dune);
        check("task query filters incomplete", tasks.contains("Re-read part two")
                && !tasks.contains("Write review"), tasks);
        check("task renders checkbox", tasks.contains("type=\"checkbox\""), tasks);
        check("tasks grouped by note", tasks.contains("dataview-group-header"), tasks);
        String taskField = run(source, "TASK WHERE due", dune);
        check("task inline field usable in WHERE", taskField.contains("Re-read"), taskField);

        System.out.println("\n-- functions & expressions --");
        check("length()", eval(source, dune, "length(genres)").equals(2.0), "");
        check("upper()", "DUNE".equals(eval(source, dune, "upper(file.name)")), "");
        check("default()", "n/a".equals(eval(source, dune, "default(missing, \"n/a\")")), "");
        check("choice()", "yes".equals(eval(source, dune, "choice(rating > 4, \"yes\", \"no\")")), "");
        check("round()", eval(source, dune, "round(7/3, 2)").equals(2.33),
                String.valueOf(eval(source, dune, "round(7/3, 2)")));
        check("join()", "scifi|classic".equals(eval(source, dune, "join(genres, \"|\")")), "");
        check("dateformat()", "1965".equals(eval(source, dune, "dateformat(published, \"yyyy\")")), "");
        check("a gap between dates is a duration in days",
                "duration".equals(eval(source, dune, "typeof(date(\"2026-01-10\") - date(\"2026-01-01\"))"))
                        && isNumber(eval(source, dune, "(date(\"2026-01-10\") - date(\"2026-01-01\")).days"), 9),
                String.valueOf(eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\")")));
        check("a month is a calendar month", "2026-02-28".equals(DqlValue.toDisplayString(
                        eval(source, dune, "date(\"2026-01-31\") + dur(1 month)"))),
                String.valueOf(eval(source, dune, "date(\"2026-01-31\") + dur(1 month)")));
        check("a duration reads as words", "2 days, 6 minutes".equals(
                        DqlValue.toDisplayString(eval(source, dune, "dur(\"2 days, 6 minutes\")"))),
                String.valueOf(eval(source, dune, "dur(\"2 days, 6 minutes\")")));
        check("dur() shifts a date",
                "2026-01-01".equals(DqlValue.toDisplayString(
                        eval(source, dune, "date(\"2026-01-08\") - dur(\"1 week\")"))),
                String.valueOf(eval(source, dune, "date(\"2026-01-08\") - dur(\"1 week\")")));
        // Kept from day-count durations: a number next to a date counts days, and a gap
        // between dates compares with a number of days.
        check("a date minus a number of days",
                "2026-01-01".equals(DqlValue.toDisplayString(eval(source, dune, "date(\"2026-01-08\") - 7"))),
                String.valueOf(eval(source, dune, "date(\"2026-01-08\") - 7")));
        check("dur() adds to a date", "2026-01-15".equals(DqlValue.toDisplayString(
                        eval(source, dune, "date(\"2026-01-08\") + dur(\"1 week\")"))),
                String.valueOf(eval(source, dune, "date(\"2026-01-08\") + dur(\"1 week\")")));
        check("a gap between dates equals its days", Boolean.TRUE.equals(
                        eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\") = 9")),
                String.valueOf(eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\") = 9")));
        check("a gap between dates compares with days", Boolean.TRUE.equals(
                        eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\") > 5")
                ) && Boolean.FALSE.equals(eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\") > 10")),
                String.valueOf(eval(source, dune, "date(\"2026-01-10\") - date(\"2026-01-01\") > 5")));
        check("this.file.name", "Dune".equals(eval(source, dune, "this.file.name")), "");
        check("sum over list", eval(source, dune, "sum([1,2,3])").equals(6.0), "");
        check("nested field access", "Isaac Asimov".equals(
                DqlValue.toDisplayString(eval(source, dune, "link(\"Foundation\").author"))),
                String.valueOf(eval(source, dune, "link(\"Foundation\").author")));
        check("short-circuit guard on missing field",
                Boolean.FALSE.equals(eval(source, dune, "missing and length(missing) > 0")), "");

        System.out.println("\n-- rendering safety --");
        FakeSource evil = new FakeSource();
        evil.add("x.md", "Evil", "", "---\nnote: <img src=x onerror=alert(1)>\n---\nbody\n");
        String escaped = run(evil, "TABLE note", null);
        check("field values are HTML-escaped", !escaped.contains("<img") && escaped.contains("&lt;img"),
                escaped);

        System.out.println("\n-- enhancer end-to-end --");
        DataviewRunner runner = new DataviewRunner(source);
        DataviewEnhancer enhancer = new DataviewEnhancer(source, runner);
        Note current = new Note("books/dune.md", "Dune", "");
        PreviewContext context = new PreviewContext(current, false);

        String html = "<p>Before</p><pre><code class=\"language-dataview\">TABLE rating\nFROM #book\n"
                + "WHERE rating &gt;= 4</code></pre><p>After</p>";
        String out = enhancer.transformHtml(context, html);
        check("block replaced by table", out.contains("<table") && !out.contains("language-dataview"), out);
        check("escaped operator survives", out.contains("Dune") && !out.contains("Old Note"), out);
        check("surrounding content kept", out.contains("Before") && out.contains("After"), out);
        check("styles injected once", out.indexOf("dataview-group-header") >= 0
                || out.contains("<style>"), out);

        String inline = enhancer.transformHtml(context, "<p>Note <code>= this.file.name</code></p>");
        check("inline query evaluated", inline.contains("Dune"), inline);
        String untouched = enhancer.transformHtml(context, "<p>code <code>x = 1</code></p>");
        check("normal code span untouched", untouched.contains("<code>x = 1</code>"), untouched);

        String bad = enhancer.transformHtml(context,
                "<pre><code class=\"language-dataview\">TABEL nope</code></pre>");
        check("bad query shows error box", bad.contains("dataview-error"), bad);
        String js = enhancer.transformHtml(context,
                "<pre><code class=\"language-dataviewjs\">dv.pages()</code></pre>");
        check("dataviewjs reports unsupported", js.contains("not supported"), js);

        String themed = enhancer.transformHtml(context,
                "<pre><code class=\"language-dataview\">TABLE rating\nFROM #book</code></pre>");
        check("reading view styles take the theme's colours (CSS vars, guide values as fallback)",
                themed.contains("var(--jylos-border") && themed.contains("var(--jylos-panel")
                        && !themed.contains("#3a3a3a") && !themed.contains("#252525"), themed);

        String noQuery = "<p>plain</p>";
        check("note without queries unchanged",
                noQuery.equals(enhancer.transformHtml(context, noQuery)), "");

        System.out.println("\n-- editor block renderer (Live Preview) --");
        DataviewBlockRenderer blockRenderer = new DataviewBlockRenderer(runner);
        // The editor hands over the raw block body: nothing has HTML-escaped it here.
        String editorHtml = blockRenderer.render(current, "TABLE rating\nFROM #book\nWHERE rating >= 4");
        check("renders a table for the editor", editorHtml.contains("<table") && editorHtml.contains("Dune"),
                editorHtml);
        check("editor styles are theme-agnostic (CSS vars, no baked colours)",
                editorHtml.contains("var(--jylos-") && !editorHtml.contains("#f5f6f8"), editorHtml);
        check("raw operators need no unescaping in the editor",
                !stripStyles(editorHtml).contains("dataview-error"), editorHtml);
        check("both surfaces agree on the same query",
                stripStyles(editorHtml).equals(stripStyles(
                        enhancer.transformHtml(context,
                                "<pre><code class=\"language-dataview\">TABLE rating\nFROM #book\n"
                                        + "WHERE rating &gt;= 4</code></pre>"))),
                "preview and editor output diverged");
        check("this resolves to the edited note",
                blockRenderer.render(current, "LIST WHERE file.name = this.file.name").contains("Dune"), "");
        String editorError = blockRenderer.render(current, "TABEL nope");
        check("bad query renders an error box, not an exception",
                stripStyles(editorError).contains("dataview-error"), editorError);

        System.out.println("\n-- typographic (smart) quotes --");
        // macOS "Smart Quotes" substitutes straight quotes broadly in text input,
        // including a query typed straight into the editor — a curly-quote string is a
        // routine input, not a crafted edge case.
        check("curly double quotes work as string literals",
                eval(source, dune, "upper(“hello”)").equals("HELLO"), "");
        check("curly single quotes work as string literals",
                eval(source, dune, "upper(‘hello’)").equals("HELLO"), "");
        String curlyQuery = run(source, "TABLE rating AS “Score” FROM #book WHERE rating >= 4", dune);
        check("a full query with curly quotes renders normally, not an error",
                !stripStyles(curlyQuery).contains("dataview-error") && curlyQuery.contains("Score"), curlyQuery);

        System.out.println("\n-- insert-template menu item --");
        // Mirrors MermaidPlugin's "Insert Mermaid Template": the menu shows this string
        // verbatim in an info dialog for the user to copy. It must actually be a valid,
        // runnable query, not just plausible-looking text.
        String template = "TABLE rating AS \"Score\", file.mtime AS \"Updated\"\n"
                + "FROM #tag\n"
                + "WHERE rating >= 4\n"
                + "SORT rating DESC\n"
                + "LIMIT 10";
        String templateResult = run(source, template, dune);
        check("the insert-template query is valid and runs without an error box",
                !stripStyles(templateResult).contains("dataview-error"), templateResult);

        System.out.println("\n-- DataviewIndex resilience to unparseable notes --");
        checkIndexSkipsUnparseableNotesWithoutFailingTheWholeVault();
        checkTagsFollowTheVaultsRule();
        checkASummaryParsesLikeTheText();
        checkTheIndexOfAnUnchangedVaultReadsNoNote();
        checkAPageFromTheCacheIsThePageOfTheWholeNote();

        System.out.println("\n-- expression syntax (lambdas, operators, dates) --");
        checkExpressionSyntax(source, dune);

        System.out.println("\n-- file.* and more functions --");
        checkFileFieldsAndFunctions();

        System.out.println("\n-- lists and tasks with their nesting --");
        checkListsAndTasks();

        System.out.println("\n-- ticking a task from a query --");
        checkTaskToggle();

        System.out.println("\n-- CALENDAR --");
        checkCalendar();

        System.out.println("\n-- FROM csv(…) --");
        checkCsvSource();

        System.out.println("\n-- Markdown in results, through the host --");
        checkMarkdownCells();

        System.out.println("\n========================================");
        System.out.println("passed: " + passed + "   failed: " + failed);
        System.out.println("========================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /** Drops style blocks so the two surfaces can be compared on their markup alone. */
    private static String stripStyles(String html) {
        return html.replaceAll("(?s)<style>.*?</style>", "").trim();
    }

    /**
     * Regression check for a real crash: {@code DataviewIndex.build()} used to let one
     * note's unparseable content (bad frontmatter YAML) throw out of the whole indexing
     * loop, blanking every query in the vault instead of excluding just that note. Uses
     * the real filesystem DAO — not {@link FakeSource} — because the bug lived in the
     * {@code getNoteById} call {@link DataviewIndex} makes, which {@code FakeSource}
     * bypasses entirely.
     */
    private static void checkIndexSkipsUnparseableNotesWithoutFailingTheWholeVault() {
        try {
            Path vault = Files.createTempDirectory("dataview-index-resilience-");
            Files.writeString(vault.resolve("Good.md"), """
                    ---
                    rating: 5
                    ---
                    A perfectly normal note.
                    """, StandardCharsets.UTF_8);
            // Mirrors the real failure: a YAML folded scalar ('>') followed by a line that
            // is not valid folded-scalar continuation syntax. Written directly to disk,
            // bypassing the app's own writer, exactly like a hand-edited or externally
            // synced vault file would arrive.
            Files.writeString(vault.resolve("Broken.md"), """
                    ---
                    Body: > this
                      is not: valid, folded > scalar syntax
                    ---
                    Content that Jylos itself would never have written this way.
                    """, StandardCharsets.UTF_8);

            NoteDAOFileSystem noteDAO = new NoteDAOFileSystem(vault.toString());
            FolderDAOFileSystem folderDAO = new FolderDAOFileSystem(vault.toString());
            NoteService noteService = new NoteService(noteDAO, folderDAO);
            FolderService folderService = new FolderService(folderDAO, noteDAO);

            DataviewIndex index = new DataviewIndex(noteService, folderService);
            List<Page> pages = index.pages();

            check("build() does not throw when a note has unparseable frontmatter", true, "");
            check("the well-formed note is still indexed",
                    pages.stream().anyMatch(page -> "Good".equals(page.title())),
                    pages.stream().map(Page::title).toList().toString());
            check("the unparseable note is excluded, not silently given empty metadata",
                    pages.stream().noneMatch(page -> "Broken".equals(page.title())),
                    pages.stream().map(Page::title).toList().toString());
        } catch (IOException e) {
            check("DataviewIndex resilience test setup", false, e.toString());
        } catch (RuntimeException e) {
            check("build() does not throw when a note has unparseable frontmatter", false, e.toString());
        }
    }

    /** Everything a query can see of a page, inlinks aside (they come from the other pages). */
    private static String describe(Page page) {
        StringBuilder out = new StringBuilder(page.id()).append(" | ");
        page.fileObject().forEach((key, value) -> {
            if (!key.equals("tasks") && !key.equals("inlinks")) {
                out.append(key).append('=').append(value).append("; ");
            }
        });
        out.append("fields=").append(page.userFields()).append("; tasks=");
        for (Task task : page.tasks()) {
            out.append('[').append(task.text()).append(',').append(task.completed()).append(',')
                    .append(task.status()).append(',').append(task.line()).append(',').append(task.indent())
                    .append(',').append(task.pageTitle()).append(',').append(task.fields()).append(']');
        }
        return out.toString();
    }

    /**
     * A page's tags are the vault's (and Obsidian's): not in code, links or URLs, not only
     * digits, and any letter counts.
     */
    private static void checkTagsFollowTheVaultsRule() {
        System.out.println("\n-- tags --");
        Note note = new Note("t.md", "T", "Con #canción y #y1984 y #área/sub\n"
                + "No: #1984, `#codigo`, [x](#ancla), https://x.org/#frag, [[Nota#Sección]]\n"
                + "- [ ] tarea #entarea\nclave:: valor #encampo\n");
        Page page = PageParser.parse(note, "", "t.md");
        check("tags as the vault finds them",
                page.tags().equals(List.of("#canción", "#y1984", "#área/sub", "#entarea", "#encampo")),
                String.valueOf(page.tags()));
    }

    /** The summary kept in the vault's cache gives the page the whole text gives. */
    private static void checkASummaryParsesLikeTheText() {
        System.out.println("\n-- page summaries --");
        List<String> texts = List.of(
                "Texto sin nada.\nOtra línea.\n",
                "status:: leído\nTexto #tema y [[Destino|alias]]\n\n- [ ] Tarea [due:: 2026-03-01] #urgente\n"
                        + "    - [x] Hecha\n  - [/] A medias\n(campo:: valor) en línea\nFin\n",
                "```dataview\nTABLE x FROM #nada\nclave:: no cuenta\n- [ ] no es tarea\n```\n"
                        + "~~~\n#nada\n~~~\ndespués:: sí\n",
                "Solo [[Uno]] y [[Dos#Sección]] enlaces\n\n\nY una línea más\r\nCon CRLF:: valor\r\n",
                "---\nraro: sí\n---\nUn bloque de propiedades dentro del texto\n",
                "",
                "Línea 1\nLínea 2\n- [ ] Tarea en la línea 3\nLínea 4 #fin");
        int n = 0;
        for (String text : texts) {
            n++;
            Note full = new Note("n" + n + ".md", "Nota " + n, text, "2026-01-05T10:00:00Z", "2026-02-10T12:30:00Z");
            full.setStructuredFrontmatterProperties(java.util.Map.of("rating", 4));
            String expected = describe(PageParser.parse(full, "carpeta", "ruta/n" + n + ".md"));
            String summary = PageSummary.of(text);
            String actual = describe(PageParser.parse(PageSummary.note(full, summary), "carpeta",
                    "ruta/n" + n + ".md", PageSummary.textLength(summary)));
            check("summary " + n + " parses like the text", expected.equals(actual),
                    "\n    text:    " + expected + "\n    summary: " + actual);
        }
    }

    /**
     * Once the vault has loaded, a query builds its pages from the cache: a note whose file did
     * not change is not read. Its bytes are replaced by others of the same size and the file
     * keeps its modified time; a read would find the tag {@code #z} in them.
     */
    private static void checkTheIndexOfAnUnchangedVaultReadsNoNote() {
        try {
            Path root = Files.createTempDirectory("dataview-cache-");
            Path vault = Files.createDirectories(root.resolve("vault"));
            Path cache = root.resolve("cache/vault.json");
            Files.writeString(vault.resolve("Dune.md"), "---\nauthor: Frank Herbert\ntags:\n  - libro\n---\n"
                    + "estado:: leyendo\n- [ ] Releer [due:: 2026-03-01]\nVer [[Fundación]]\n", StandardCharsets.UTF_8);
            Files.writeString(vault.resolve("Fundación.md"), "Sin campos.\n" + "relleno ".repeat(3000)
                    + "\nfinal:: lejos\n", StandardCharsets.UTF_8);

            String first = describeAll(vault, cache);
            Thread.sleep(3000); // the summaries are written a moment later
            for (String name : List.of("Dune.md", "Fundación.md")) {
                Path file = vault.resolve(name);
                java.nio.file.attribute.FileTime modified = Files.getLastModifiedTime(file);
                byte[] bytes = new byte[(int) Files.size(file)];
                byte[] pattern = "#z ".getBytes(StandardCharsets.US_ASCII);
                for (int i = 0; i < bytes.length; i++) {
                    bytes[i] = pattern[i % pattern.length];
                }
                Files.write(file, bytes);
                Files.setLastModifiedTime(file, modified);
            }
            String second = describeAll(vault, cache);

            check("the first index sees fields and tasks far into a note",
                    first.contains("estado=leyendo") && first.contains("final=lejos") && first.contains("Releer"), first);
            check("an unchanged vault is indexed from the cache, reading no note", first.equals(second),
                    "\n    first:  " + first + "\n    second: " + second);
        } catch (IOException | InterruptedException e) {
            check("Dataview cache test setup", false, e.toString());
        }
    }

    /**
     * With the real vault, a page built from the cached summary is the page the whole note
     * gives (what the index built before the cache): dates, marks, size, fields, tasks, tags.
     */
    private static void checkAPageFromTheCacheIsThePageOfTheWholeNote() {
        try {
            Path root = Files.createTempDirectory("dataview-equal-");
            Path vault = Files.createDirectories(root.resolve("vault"));
            Files.createDirectories(vault.resolve("Libros"));
            Files.writeString(vault.resolve("Libros/Dune.md"), "---\nauthor: Frank Herbert\nrating: 5\n"
                    + "created: 2020-01-02T03:04:05Z\ntags:\n  - libro\n---\n\n# Dune\n\nestado:: leyendo\n"
                    + "Texto [[Fundación]] #scifi y (nota:: buena)\n\n- [ ] Releer [due:: 2026-03-01]\n"
                    + "    - [x] Hecho #hecho\n```\nno:: cuenta\n```\n" + "relleno ".repeat(2000) + "\nfinal:: lejos\n",
                    StandardCharsets.UTF_8);
            Files.writeString(vault.resolve("Fundación.md"), "# Fundación\r\nSin propiedades, con CRLF\r\n"
                    + "- [/] A medias\r\nclave:: valor\r\n", StandardCharsets.UTF_8);
            Files.writeString(vault.resolve("Vacía.md"), "", StandardCharsets.UTF_8);

            com.example.jylos.event.EventBus.getInstance().clear();
            NoteDAOFileSystem noteDAO = new NoteDAOFileSystem(vault.toString(), true, root.resolve("cache.json"));
            noteDAO.awaitContentLoaded(20_000);
            FolderDAOFileSystem folderDAO = new FolderDAOFileSystem(vault.toString());
            NoteService notes = new NoteService(noteDAO, folderDAO);
            List<Page> pages = new DataviewIndex(notes, new FolderService(folderDAO, noteDAO)).pages();

            check("the index has every note", pages.size() == 3, String.valueOf(pages));
            for (Page page : pages) {
                Note whole = notes.getNoteById(page.id()).orElseThrow();
                // As in Obsidian, file.ctime and file.mtime are the file's dates when the note's
                // properties do not give them (a note read whole carries none of its own).
                java.nio.file.attribute.BasicFileAttributes attrs = Files.readAttributes(
                        vault.resolve(page.id()), java.nio.file.attribute.BasicFileAttributes.class);
                if (whole.getCreatedDate() == null) {
                    whole.setCreatedDate(attrs.creationTime().toInstant().toString());
                }
                if (whole.getModifiedDate() == null) {
                    whole.setModifiedDate(attrs.lastModifiedTime().toInstant().toString());
                }
                String expected = describe(PageParser.parse(whole, page.folder(),
                        String.valueOf(page.fileObject().get("path"))));
                check("the cached page of " + page.id() + " is the whole note's", expected.equals(describe(page)),
                        "\n    whole:  " + expected + "\n    cached: " + describe(page));
            }
        } catch (IOException | InterruptedException | RuntimeException e) {
            check("Dataview equality test setup", false, e.toString());
        }
    }

    private static String describeAll(Path vault, Path cache) throws InterruptedException {
        com.example.jylos.event.EventBus.getInstance().clear();
        NoteDAOFileSystem noteDAO = new NoteDAOFileSystem(vault.toString(), true, cache);
        if (!noteDAO.awaitContentLoaded(20_000)) {
            return "not loaded";
        }
        FolderDAOFileSystem folderDAO = new FolderDAOFileSystem(vault.toString());
        DataviewIndex index = new DataviewIndex(new NoteService(noteDAO, folderDAO), new FolderService(folderDAO, noteDAO));
        return index.pages().stream().map(DataviewPluginTest::describe).sorted().toList().toString();
    }

    private static Object eval(FakeSource source, Page page, String expression) {
        return new DqlEvaluator(source, page)
                .evaluate(DqlParser.parseExpression(expression), DqlEvaluator.Row.of(page));
    }
}
