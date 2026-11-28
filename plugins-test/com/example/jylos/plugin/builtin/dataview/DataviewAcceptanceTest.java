package com.example.jylos.plugin.builtin.dataview;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

import com.example.jylos.data.models.Note;

/**
 * Acceptance bench: the checks of the official Dataview test suite, run against this plugin.
 *
 * <p>The cases are taken from the test suite of Dataview (MIT, Copyright (c) 2021 Michael
 * Brenan, https://github.com/blacksmithgu/obsidian-dataview, commit 5ad0994,
 * {@code src/test/}); see THIRD-PARTY-NOTICES.md. Only the inputs and expected results are
 * taken, rewritten as data; no code. Each case names the file it comes from. A check of the
 * parser's internal tree is ported as the observable result of that tree (the value it
 * evaluates to, or the query it reads as), because that is what a note sees.</p>
 *
 * <p>Not ported: the JavaScript API ({@code api/data-array}), internal data structures
 * ({@code data/index-map}, {@code data/transferable}), path helpers with no query surface
 * ({@code util/paths}), comment parsing tested on its own sub-parser, and the time zone
 * name of a date, which a query cannot read.</p>
 *
 * <h2>Known failures</h2>
 * <p>{@link #KNOWN_FAILING} lists the cases this plugin does not pass yet, each with the
 * phase of the plan that fixes it. The bench fails when a case outside that list fails, and
 * also when a listed case starts passing, so the list can only shrink, and only on purpose.</p>
 */
public final class DataviewAcceptanceTest {

    // ── Expected values ──────────────────────────────────────────────────────

    private record Lnk(String path, String display, String subpath, boolean embed) {
    }

    /** A Dataview duration by its parts; weeks are kept apart, as Luxon keeps them. */
    private record Dur(Map<String, Double> parts) {
    }

    private static List<Object> L(Object... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static Map<String, Object> O(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private static LocalDate D(int year, int month, int day) {
        return LocalDate.of(year, month, day);
    }

    private static LocalDateTime DT(int year, int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(year, month, day, hour, minute, second);
    }

    private static LocalDateTime millis(long epochMillis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }

    private static Lnk link(String path) {
        return new Lnk(path, null, null, false);
    }

    private static Lnk link(String path, String display) {
        return new Lnk(path, display, null, false);
    }

    private static Dur dur(Object... unitsAndAmounts) {
        Map<String, Double> parts = new TreeMap<>();
        for (int i = 0; i + 1 < unitsAndAmounts.length; i += 2) {
            parts.put((String) unitsAndAmounts[i], ((Number) unitsAndAmounts[i + 1]).doubleValue());
        }
        return new Dur(parts);
    }

    /**
     * The parts of a duration value, or {@code null} when the value is not one. The plugin has
     * no duration type yet (a duration is a number of days), so every duration case fails
     * until phase 3 gives it one and teaches this method to read it.
     */
    private static Map<String, Double> durationParts(Object value) {
        return null;
    }

    // ── The bench ────────────────────────────────────────────────────────────

    private static final int CASES = 463;

    private static final Map<String, String> KNOWN_FAILING = new LinkedHashMap<>();

    private static final List<String> passing = new ArrayList<>();
    private static final Map<String, String> failing = new LinkedHashMap<>();
    private static final Set<String> seen = new LinkedHashSet<>();

    private static void record(String id, boolean ok, String detail) {
        if (!seen.add(id)) {
            throw new IllegalStateException("Duplicate case id: " + id);
        }
        if (ok) {
            passing.add(id);
        } else {
            failing.put(id, detail);
        }
    }

    private static Page emptyPage() {
        return page("Test", "");
    }

    private static Page page(String title, String content) {
        Note note = new Note(title + ".md", title, content);
        note.setCreatedDate("2026-01-05T10:00:00Z");
        note.setModifiedDate("2026-02-10T12:30:00Z");
        return PageParser.parse(note, "", title + ".md");
    }

    private static Object evaluate(String expression, Page page) {
        PageSource source = new PageSource() {
            @Override
            public List<Page> pages() {
                return List.of(page);
            }

            @Override
            public Page pageByTitle(String title) {
                return page.title().equalsIgnoreCase(title) ? page : null;
            }
        };
        Ast.Expr parsed = DqlParser.parseExpression(expression);
        return new DqlEvaluator(source, page).evaluate(parsed, DqlEvaluator.Row.of(page));
    }

    /** {@code expression} evaluates to {@code expected}. */
    private static void ev(String origin, String expression, Object expected) {
        evIn(origin, expression, emptyPage(), expected);
    }

    private static void evIn(String origin, String expression, Page page, Object expected) {
        String id = origin + " :: " + expression;
        try {
            Object actual = evaluate(expression, page);
            record(id, matches(expected, actual), "got " + describe(actual) + ", expected " + describe(expected));
        } catch (RuntimeException e) {
            record(id, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /** {@code expression} evaluates to the same value as {@code other}. */
    private static void same(String origin, String expression, String other) {
        String id = origin + " :: " + expression + " == " + other;
        try {
            Object expected = evaluate(other, emptyPage());
            Object actual = evaluate(expression, emptyPage());
            record(id, sameValue(expected, actual), "got " + describe(actual) + ", expected " + describe(expected));
        } catch (RuntimeException e) {
            record(id, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /** {@code expression} is not a valid expression. */
    private static void rejects(String origin, String expression) {
        String id = origin + " :: rejects " + expression;
        try {
            Ast.Expr parsed = DqlParser.parseExpression(expression);
            record(id, false, "parsed as " + parsed);
        } catch (RuntimeException e) {
            record(id, true, "");
        }
    }

    /** A note with {@code content} reads {@code expression} as {@code expected}. */
    private static void inNote(String origin, String content, String expression, Object expected) {
        String id = origin + " :: note " + oneLine(content) + " :: " + expression;
        try {
            Object actual = evaluate(expression, page("Test", content));
            record(id, matches(expected, actual), "got " + describe(actual) + ", expected " + describe(expected));
        } catch (RuntimeException e) {
            record(id, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /** {@code query} parses, and the parsed query satisfies {@code check}. */
    private static void query(String origin, String label, String query, Predicate<Ast.Query> check) {
        String id = origin + " :: query " + label;
        try {
            Ast.Query parsed = DqlParser.parse(query);
            record(id, check.test(parsed), "parsed as " + parsed);
        } catch (RuntimeException e) {
            record(id, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /** {@code text} is not a valid query. */
    private static void rejectsQuery(String origin, String text) {
        String id = origin + " :: rejects query " + text;
        try {
            Ast.Query parsed = DqlParser.parse(text);
            record(id, false, "parsed as " + parsed);
        } catch (RuntimeException e) {
            record(id, true, "");
        }
    }

    /** The {@code FROM} clause {@code source} reads as {@code expected}. */
    private static void source(String origin, String source, Ast.Source expected) {
        query(origin, "FROM " + source, "LIST FROM " + source, q -> expected.equals(q.source()));
    }

    private static String oneLine(String text) {
        return text.replace("\n", "\\n");
    }

    // ── Comparison ───────────────────────────────────────────────────────────

    private static boolean matches(Object expected, Object actual) {
        if (expected == null) {
            return actual == null;
        }
        if (expected instanceof Dur dur) {
            Map<String, Double> parts = durationParts(actual);
            return parts != null && parts.equals(dur.parts());
        }
        if (actual == null) {
            return false;
        }
        if (expected instanceof Number n) {
            return actual instanceof Number a && Math.abs(n.doubleValue() - a.doubleValue()) < 1e-9;
        }
        if (expected instanceof Lnk l) {
            if (!(actual instanceof Link a)) {
                return false;
            }
            return a.target().equals(l.path()) && (l.display() == null || l.display().equals(a.display()));
        }
        if (expected instanceof LocalDate d) {
            return actual.equals(d) || actual.equals(d.atStartOfDay());
        }
        if (expected instanceof List<?> list) {
            if (!(actual instanceof List<?> a) || a.size() != list.size()) {
                return false;
            }
            for (int i = 0; i < list.size(); i++) {
                if (!matches(list.get(i), a.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (expected instanceof Map<?, ?> map) {
            if (!(actual instanceof Map<?, ?> a) || !a.keySet().equals(map.keySet())) {
                return false;
            }
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!matches(e.getValue(), a.get(e.getKey()))) {
                    return false;
                }
            }
            return true;
        }
        return expected.equals(actual);
    }

    /** Two evaluated values are the same: as {@link #matches}, with the expected side evaluated too. */
    private static boolean sameValue(Object expected, Object actual) {
        if (expected instanceof Link link) {
            return actual instanceof Link a && a.target().equals(link.target()) && a.display().equals(link.display());
        }
        if (expected instanceof List<?> list && actual instanceof List<?> a) {
            if (a.size() != list.size()) {
                return false;
            }
            for (int i = 0; i < list.size(); i++) {
                if (!sameValue(list.get(i), a.get(i))) {
                    return false;
                }
            }
            return true;
        }
        return matches(expected, actual);
    }

    private static String describe(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String s) {
            return "\"" + s + "\"";
        }
        if (value instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object element : list) {
                parts.add(describe(element));
            }
            return parts.toString();
        }
        return value + " (" + value.getClass().getSimpleName() + ")";
    }

    // ── Cases ────────────────────────────────────────────────────────────────

    private static void evalTests() {
        String f = "function/eval.test.ts";
        ev(f, "2 + 4", 6);
        ev(f, "2 - 4", -2);
        ev(f, "2 * 4", 8);
        ev(f, "8 / 4", 2);
        ev(f, "8 < 4", false);
        ev(f, "-2 = -2", true);
        ev(f, "-2 >= -8", true);
        ev(f, "12 + 8 - 4 / 2", 18);
        ev(f, "16 / 8 / 2", 1);
        ev(f, "39 / 3 <= 14", true);
        ev(f, "\"a\" + \"b\"", "ab");
        ev(f, "\"a\" + 12", "a12");
        ev(f, "\"a\" * 6", "aaaaaa");
        ev(f, "\"abc\" < \"abd\"", true);
        ev(f, "\"xyz\" = \"xyz\"", true);
        ev(f, "date(2021-01-14) = date(2021-01-14)", true);
        ev(f, "contains(list(date(2020-01-01)), date(2020-01-01))", true);
        ev(f, "(date(2021-05-04) - date(1997-05-17)).years", 23);
        ev(f, "{ inner: { final: 6 } }.inner.final", 6);
        ev(f, "{ inner: { final: 6 } }.inner", O("final", 6));
        ev(f, "((a, b) => a + b)(1, 2)", 3);
        ev(f, "((v) => 0-v)(6)", -6);
        ev(f, "((a) => (b) => a + b)(1)(2)", 3);
        ev(f, "((a) => 1 + a)(((a) => 2)(3))", 3);
        ev(f, "{ a: 1, b: 2 }[\"c\"]", null);
        ev(f, "{ a: 1, b: 2 }[\"a\"]", 1);
        ev(f, "{ a: 1, b: { c: 4 } }[\"b\"][\"c\"]", 4);
    }

    private static void functionsTests() {
        String f = "function/functions.test.ts";
        ev(f, "lower(list(\"A\", \"B\"))", L("a", "b"));
        ev(f, "length(list(1, 2))", 2);
        ev(f, "length(list())", 0);
        ev(f, "length(\"hello\")", 5);
        ev(f, "length(\"no\")", 2);
        ev(f, "length(\"\")", 0);
        ev(f, "contains(object(\"hello\", 1), \"hello\")", true);
        ev(f, "contains(object(\"hello\", 1), \"no\")", false);
        ev(f, "contains(list(\"hello\", 1), \"hello\")", true);
        ev(f, "contains(list(\"hello\", 1), 6)", false);
        ev(f, "contains(list(\"hello\"), \"he\")", true);
        ev(f, "contains(list(\"hello\"), \"no\")", false);
        ev(f, "contains(\"hello\", \"hello\")", true);
        ev(f, "contains(\"meep\", \"me\")", true);
        ev(f, "contains(\"hello\", \"xd\")", false);
        ev(f, "econtains(list(\"hello\"), \"he\")", false);
        ev(f, "econtains(list(\"hello\"), \"hello\")", true);
        ev(f, "econtains(list(\"hello\", 19), 1)", false);
        ev(f, "econtains(list(\"hello\", 19), 19)", true);
        same(f, "reverse(list(1, 2, 3))", "list(3, 2, 1)");
        same(f, "reverse(list(\"a\", \"b\", \"c\"))", "list(\"c\", \"b\", \"a\")");
        same(f, "flat(list(1, 2, 3, list(11, 12)))", "list(1,2,3,11,12)");
        same(f, "flat(list(1, list(21, list(221, 222)), 3, list(11, 12)))", "list(1,21,list(221,222),3,11,12)");
        same(f, "flat(list(1, list(2, list(3, list(4, list(5))))), 3)", "list(1,2,3,4,list(5))");
        same(f, "flat(list(1, list(2, list(3, list(4, list(5))))), 10)", "list(1,2,3,4,5)");
        same(f, "slice(list(1, 2, 3, 4, 5), 3)", "list(4, 5)");
        same(f, "slice(list(1, 2, 3, 4, 5), 0, 2)", "list(1, 2)");
        same(f, "slice(list(1, 2, 3, 4, 5), -2)", "list(4, 5)");
        same(f, "slice(list(1, 2, 3, 4, 5), -1, 1)", "list()");
        same(f, "slice(list(1, 2, 3, 4, 5))", "list(1, 2, 3, 4, 5)");
        ev(f, "slice(list(date(\"2021-01-01\"), date(\"2022-02-02\"), date(\"2023-03-03\")), -2)",
                L(D(2022, 2, 2), D(2023, 3, 3)));
        ev(f, "slice([\"ant\", \"bison\", \"camel\", \"duck\", \"elephant\"], -3)", L("camel", "duck", "elephant"));
        same(f, "sort(list(2, 3, 1))", "list(1, 2, 3)");
        same(f, "sort(list(\"a\", \"c\", \"b\"))", "list(\"a\", \"b\", \"c\")");
        same(f, "sort(list(2, 3, 1), (k) => 0-k)", "list(3, 2, 1)");
        ev(f, "display(\"test\")", "test");
        ev(f, "display(\"[displayname](http://example.com)\")", "displayname");
        ev(f, "display(\"[[test]]\")", "test");
        ev(f, "display(\"[[test|displayname]]\")", "displayname");
        ev(f, "display(\"long [[test]] **with** [[test2|multiple]] [links](http://example.com)\")",
                "long test with multiple links");
        ev(f, "display(1)", "1");
        ev(f, "display(true)", "true");
        ev(f, "display(null)", "");
        ev(f, "display(date(\"2024-11-18\"))", "November 18, 2024");
        ev(f, "display(dur(\"7 hours\"))", "7 hours");
        ev(f, "display(link(\"path/to/file.md\"))", "file");
        ev(f, "display(link(\"path/to/file.md\", \"displayname\"))", "displayname");
        ev(f, "display(list(\"test\", 2, link(\"file.md\")))", "test, 2, file");
        ev(f, "default(null, 1)", 1);
        ev(f, "default(2, 1)", 2);
        ev(f, "default(list(1, null, null), 2)", L(1, 2, 2));
        ev(f, "ldefault(null, 1)", 1);
        ev(f, "ldefault(2, 1)", 2);
        ev(f, "choice(true, 1, 2)", 1);
        ev(f, "choice(false, 1, 2)", 2);
        ev(f, "hash(\"2024-03-17\", \"\")", 3259376374957153.0);
        ev(f, "hash(\"2024-03-17\", 2)", 271608741894590.0);
        ev(f, "hash(\"2024-03-17\", \"Home\")", 3041844187830523.0);
        ev(f, "hash(\"2024-03-17\", \"note a1\", 21)", 1143088188331616.0);
        ev(f, "extract(object(\"mtime\", 1), \"mtime\")", O("mtime", 1));
        ev(f, "extract(object(\"mtime\", 1, \"yes\", \"hello\"), \"yes\", \"mtime\")", O("yes", "hello", "mtime", 1));
        ev(f, "nonnull(null, null, 1)", L(1));
        ev(f, "nonnull(\"yes\")", L("yes"));
        ev(f, "date([[2020-04-18]])", D(2020, 4, 18));
        ev(f, "date([[Place|2021-04]])", D(2021, 4, 1));
        ev(f, "date(\"12/31/2022\", \"MM/dd/yyyy\")", D(2022, 12, 31));
        ev(f, "date(\"210313\", \"yyMMdd\")", D(2021, 3, 13));
        ev(f, "date(\"946778645012\",\"x\")", millis(946778645012L));
        ev(f, "date(\"946778645\",\"X\")", millis(946778645000L));
        ev(f, "date(null, \"MM/dd/yyyy\")", null);
    }

    private static void stringTests() {
        String f = "function/string.test.ts";
        ev(f, "regexreplace(\"yes\", \"y\", \"no\")", "noes");
        ev(f, "regexreplace(\"yes\", \"yes\", \"no\")", "no");
        ev(f, "regexreplace(\"yes\", \".+\", \"no\")", "no");
        ev(f, "containsword(\"yes\", \"yes\")", true);
        ev(f, "containsword(\"yes no\", \"no\")", true);
        ev(f, "containsword(\"yes no\", \"maybe\")", false);
        ev(f, "containsword(\"Hello there, chap!\", \"the\")", false);
        ev(f, "containsword(\"Hello there, chap!\", \"there\")", true);
        ev(f, "containsword(\"Hello there, chap!\", \"hello\")", true);
        ev(f, "containsword(\"Hello there, chap!\", \"HELLO\")", true);
        ev(f, "regextest(\".+\", \"stuff\")", true);
        ev(f, "regextest(\".+\", \"\")", false);
        ev(f, "regextest(\".*\", \"\")", true);
        ev(f, "regextest(\"\\w+\", \"m3me\")", true);
        ev(f, "regextest(\"\\s+\", \"  \")", true);
        ev(f, "regextest(\"what\", \"what\")", true);
        ev(f, "regextest(\"what\", \"what are you doing?\")", true);
        ev(f, "regextest(\"^what$\", \"what\")", true);
        ev(f, "regexmatch(\".+\", \"stuff\")", true);
        ev(f, "regexmatch(\".+\", \"\")", false);
        ev(f, "regexmatch(\".*\", \"\")", true);
        ev(f, "regexmatch(\"\\w+\", \"m3me\")", true);
        ev(f, "regexmatch(\"\\s+\", \"  \")", true);
        ev(f, "regexmatch(\"what\", \"what\")", true);
        ev(f, "replace(\"hello\", \"h\", \"me\")", "meello");
        ev(f, "replace(\"meep\", \"meep\", \"pleh\")", "pleh");
        ev(f, "replace(\"x.z\", \"x.\", \"z$\")", "z$z");
        ev(f, "replace(\"x.z\", \".\", \"z\")", "xzz");
        ev(f, "lower(\"hello\")", "hello");
        ev(f, "lower(\"Hello\")", "hello");
        ev(f, "upper(\"Hello\")", "HELLO");
        ev(f, "upper(\"hello\")", "HELLO");
        ev(f, "upper(\"HELLO\")", "HELLO");
        same(f, "split(\"hello world\", \" \")", "list(\"hello\", \"world\")");
        same(f, "split(\"hello world\", \"( )\")", "list(\"hello\", \" \", \"world\")");
        same(f, "split(\"hello  world\", \"\\s+\")", "list(\"hello\", \"world\")");
        same(f, "split(\"hello world\", \"x\")", "list(\"hello world\")");
        same(f, "split(\"hello world\", \"( )(x)?\")", "list(\"hello\", \" \", \"\", \"world\")");
        same(f, "split(\"hello there world\", \"(t?here)\")", "list(\"hello \", \"there\", \" world\")");
        same(f, "split(\"hello there world\", \"( )(x)?\")",
                "list(\"hello\", \" \", \"\", \"there\", \" \", \"\", \"world\")");
        same(f, "split(\"hello world\", \" \", 0)", "list()");
        same(f, "split(\"hello world\", \" \", 1)", "list(\"hello\")");
        same(f, "split(\"hello world\", \" \", 3)", "list(\"hello\", \"world\")");
        same(f, "split(\"hello world\", \"( )\", 2)", "list(\"hello\", \" \")");
        ev(f, "startswith(\"yes\", \"ye\")", true);
        ev(f, "startswith(\"Yes\", \"ye\")", false);
        ev(f, "startswith(\"yes\", \"no\")", false);
        ev(f, "endswith(\"yes\", \"ye\")", false);
        ev(f, "endswith(\"yes\", \"es\")", true);
        ev(f, "endswith(\"yes\", \"no\")", false);
        ev(f, "padleft(\"hello\", 10)", "     hello");
        ev(f, "padleft(\"hello\", 7)", "  hello");
        ev(f, "padleft(\"hello\", 7, \"x\")", "xxhello");
        ev(f, "padright(\"hello\", 10)", "hello     ");
        ev(f, "padright(\"hello\", 7)", "hello  ");
        ev(f, "padright(\"hello\", 7, \"x\")", "helloxx");
        ev(f, "padright(\"\", 1)", " ");
        ev(f, "substring(\"yes\", 1)", "es");
        ev(f, "substring(\"hello\", 3)", "lo");
        ev(f, "substring(\"hello\", 3, 20)", "lo");
        ev(f, "substring(\"hello\", 2, 4)", "ll");
        ev(f, "substring(\"\", 0)", "");
        ev(f, "truncate(\"Hello There!\", 8)", "Hello...");
        ev(f, "truncate(\"Hello There!\", 10)", "Hello T...");
        ev(f, "truncate(\"Hello There!\", 10, \"!\")", "Hello The!");
    }

    private static void aggregationTests() {
        String f = "function/aggregation.test.ts";
        ev(f, "map([], (k) => 6)", L());
        ev(f, "map([1, 2, 3], (k) => k + 4)", L(5, 6, 7));
        ev(f, "map([\"a\", \"be\", \"ced\"], (k) => length(k))", L(1, 2, 3));
        ev(f, "filter(list(), (k) => true)", L());
        ev(f, "filter(list(1, 2, 3), (k) => k >= 2)", L(2, 3));
        ev(f, "unique([])", L());
        ev(f, "unique([1])", L(1));
        ev(f, "unique([1, 1, 1])", L(1));
        ev(f, "unique([1, 3, 7, 3, 1])", L(1, 3, 7));
        ev(f, "min()", null);
        ev(f, "min(6)", 6);
        ev(f, "min(6, 9, 12)", 6);
        ev(f, "min([])", null);
        ev(f, "min([1, 2, 3])", 1);
        ev(f, "minby([], (k) => k)", null);
        ev(f, "minby([1], (k) => k)", 1);
        ev(f, "minby([1, 2, 3], (k) => 0 - k)", 3);
        ev(f, "max()", null);
        ev(f, "max(6)", 6);
        ev(f, "max(6, 9, 12)", 12);
        ev(f, "max([])", null);
        ev(f, "max([1, 2, 3])", 3);
        ev(f, "maxby([], (k) => k)", null);
        ev(f, "maxby([1], (k) => k)", 1);
        ev(f, "maxby([1, 2, 3], (k) => 0 - k)", 1);
        ev(f, "sum([2, 3, 1])", 6);
        ev(f, "sum([\"a\", \"b\", \"c\"])", "abc");
        ev(f, "sum([])", null);
        ev(f, "average([2, 3, 1])", 2);
        ev(f, "average(nonnull([2, 3, null, 1]))", 2);
        ev(f, "average([])", null);
        ev(f, "any(true, false)", true);
        ev(f, "any(list(true, false))", true);
        ev(f, "all(true, false)", false);
        ev(f, "all(true, list(false))", true);
        ev(f, "all(list(true, false))", false);
        ev(f, "all(regexmatch(\"a+\", list(\"a\", \"aaaa\")))", true);
        ev(f, "all(regexmatch(\"a+\", list(\"a\", \"aaab\")))", false);
        ev(f, "any(regexmatch(\"a+\", list(\"a\", \"aaab\")))", true);
        ev(f, "all(regextest(\"a+\", list(\"a\", \"aaaa\")))", true);
        ev(f, "all(regextest(\"a+\", list(\"a\", \"aaab\")))", true);
        ev(f, "any(regextest(\"a+\", list(\"a\", \"aaab\")))", true);
        ev(f, "nonnull([])", L());
        ev(f, "nonnull([null, false])", L(false));
        ev(f, "firstvalue([])", null);
        ev(f, "firstvalue(null)", null);
        ev(f, "firstvalue([1, 2, 3])", 1);
        ev(f, "firstvalue([null, 1, 2])", 1);
    }

    private static void vectorizationTests() {
        String f = "function/vectorization.test.ts";
        ev(f, "replace(list(\"yes\", \"re\"), \"e\", \"a\")", L("yas", "ra"));
        ev(f, "lower([\"YES\", \"nO\"])", L("yes", "no"));
        ev(f, "upper([\"okay\", \"yep\", \"1\"])", L("OKAY", "YEP", "1"));
        ev(f, "replace([\"a\", \"b\", \"c\"], [\"a\", \"b\", \"c\"], \"d\")", L("d", "d", "d"));
        ev(f, "replace([\"a\", \"b\", \"c\"], \"a\", [\"d\", \"e\", \"f\"])", L("d", "b", "c"));
        ev(f, "replace([\"a\", \"b\", \"c\"], [\"a\", \"b\", \"c\"], [\"x\", \"y\", \"z\"])", L("x", "y", "z"));
    }

    private static void coerceAndConstructorTests() {
        String f = "function/coerce.test.ts";
        ev(f, "number(\"hmm\")", null);
        ev(f, "number(34)", 34);
        ev(f, "number(\"34\")", 34);
        ev(f, "number(\"17 years\")", 17);
        ev(f, "number(\"-19\")", -19);
        ev(f, "string(18)", "18");
        f = "function/constructors.test.ts";
        ev(f, "list(1, 2, 3)", L(1, 2, 3));
        ev(f, "list()", L());
        ev(f, "object()", O());
        ev(f, "object(\"hello\", 1)", O("hello", 1));
    }

    private static void metaTests() {
        String f = "function/meta.test.ts";
        ev(f, "dur(\"8 minutes\")", dur("minutes", 8));
        ev(f, "dur(\"3 hrs\")", dur("hours", 3));
        ev(f, "dur(\"2 days, 6 minutes\")", dur("days", 2, "minutes", 6));
        ev(f, "typeof(\"nice\")", "string");
        ev(f, "typeof({a: 1, b: 2})", "object");
        ev(f, "typeof([\"nice\"])", "array");
        ev(f, "typeof(18.4)", "number");
        ev(f, "meta([[2021-11-01|Displayed link text]]).display", "Displayed link text");
        ev(f, "meta([[2021-11-01]]).display", null);
        ev(f, "meta([[My Project#Next Actions]]).path", "My Project");
        ev(f, "meta([[My Project#^9bcbe8]]).path", "My Project");
        ev(f, "meta([[My Project]]).path", "My Project");
        ev(f, "meta([[My Project#Next Actions]]).subpath", "Next Actions");
        ev(f, "meta([[My Project#^9bcbe8]]).subpath", "9bcbe8");
        ev(f, "meta([[My Project]]).subpath", null);
        ev(f, "meta([[My Project]]).type", "file");
        ev(f, "meta([[My Project#Next Actions]]).type", "header");
        ev(f, "meta([[My Project#^9bcbe8]]).type", "block");
    }

    private static void expressionParseTests() {
        String f = "parse/parse.expression.test.ts";
        ev(f, "123", 123);
        ev(f, "-123", -123);
        ev(f, "123.45", 123.45);
        ev(f, "1000.0", 1000);
        ev(f, "-123.18", -123.18);
        rejects(f, "123.0.0");
        ev(f, "\"hello\"", "hello");
        ev(f, "\"\\\"\"", "\"");
        ev(f, "\"\\\\\\\"\"", "\\\"");
        ev(f, "\"\\w+\"", "\\w+");
        ev(f, "\"\"", "");
        ev(f, "\"\\\\\"", "\\");
        ev(f, "\"\" or \"yes\"", true);
        ev(f, "\"📷\"", "📷");
        ev(f, "\"⚙️\"", "⚙️");
        ev(f, "\"⚗️ KNOWLEDGE\"", "⚗️ KNOWLEDGE");
        ev(f, "true", true);
        ev(f, "false", false);
        ev(f, "date(2020-04).year", 2020);
        ev(f, "date(2020-04).month", 4);
        ev(f, "date(1984-08-15)", D(1984, 8, 15));
        ev(f, "date(1984-08-15T12:42:59)", DT(1984, 8, 15, 12, 42, 59));
        ev(f, "date(1984-08-15T12:42:59.123).millisecond", 123);
        ev(f, "date(1984-08-15T12:40:50-07:00).hour", 12);
        ev(f, "date(1984-08-15T12:40:50-07:00).second", 50);
        ev(f, "date(2021-08-15T12:40:50[Europe/Paris]).hour", 12);
        ev(f, "date(1985-12-06T19:40:10Z).hour", 19);
        ev(f, "date(1985-12-06T19:40:10.123Z).millisecond", 123);
        ev(f, "date(4237-14-73)", null);
        ev(f, "date(today)", LocalDate.now());
        ev(f, "dur(6 days)", dur("days", 6));
        same(f, "dur(6 days)", "dur(6day)");
        ev(f, "dur(4min)", dur("minutes", 4));
        same(f, "dur(4min)", "dur(4 minutes)");
        same(f, "dur(4min)", "dur(4 minute)");
        ev(f, "dur(4 hr 15 min)", dur("hours", 4, "minutes", 15));
        same(f, "dur(4 hr 15 min)", "dur(4h15m)");
        same(f, "dur(4 hr 15 min)", "dur(4 hours, 15 minutes)");
        ev(f, "dur(4 years 6 weeks 9 minutes 3 seconds)", dur("years", 4, "weeks", 6, "minutes", 9, "seconds", 3));
        same(f, "dur(4 years 6 weeks 9 minutes 3 seconds)", "dur(4yr6w9m3s)");
        same(f, "dur(4 years 6 weeks 9 minutes 3 seconds)", "dur(4 yrs, 6 wks, 9 mins, 3 s)");
        ev(f, "[[test/Main]]", link("test/Main"));
        ev(f, "[[test/Main.md]]", link("test/Main.md"));
        ev(f, "[[simple0]]", link("simple0"));
        ev(f, "[[2020-08-15]]", link("2020-08-15"));
        ev(f, "[[%Man & Machine + Mind%]]", link("%Man & Machine + Mind%"));
        ev(f, "[[Hello \\| There]]", link("Hello | There"));
        ev(f, "[[\\||Yes]]", link("|", "Yes"));
        ev(f, "[[test/Main|Yes]]", link("test/Main", "Yes"));
        ev(f, "[[%Man + Machine%|0h no]]", link("%Man + Machine%", "0h no"));
        ev(f, "meta([[test/Main#Yes]]).subpath", "Yes");
        ev(f, "meta([[2020#^14df]]).type", "block");
        ev(f, "meta([[test/Main#what|Yes]]).display", "Yes");
        ev(f, "meta([[%Man + Machine%#^no|0h no]]).subpath", "no");
        ev(f, "meta(![[hello]]).embed", true);
        ev(f, "null", null);
        ev(f, "\"null\"", "null");
        ev(f, "{ Birthday: 3 }.Birthday", 3);
        ev(f, "{ b: { c3: 5 } }.b.c3", 5);
        ev(f, "[7, 8][0]", 7);
        ev(f, "\"hello\"[0]", "h");
        ev(f, "{ b: [9] }.b[0]", 9);
        ev(f, "!{ b: false }.b", true);
        ev(f, "!{ b: [true] }[\"b\"][0]", false);
        ev(f, "list().parts[0]", null);
        ev(f, "(() => 16)()", 16);
        ev(f, "((v) => v)(3)", 3);
        ev(f, "((yes, no) => yes - no)(5, 2)", 3);
        ev(f, "[]", L());
        ev(f, "[1]", L(1));
        ev(f, "[1,2]", L(1, 2));
        ev(f, "[ 1,  2, 3   ]", L(1, 2, 3));
        ev(f, "[\"a\" ]", L("a"));
        ev(f, "[ [] ]", L(L()));
        ev(f, "{}", O());
        ev(f, "{ a: 1 }", O("a", 1));
        ev(f, "{ \"a\": 1 }", O("a", 1));
        ev(f, "{ \"yes no\": 1 }", O("yes no", 1));
        ev(f, "{ a: 1, b: [2] }", O("a", 1, "b", L(2)));
        ev(f, "16 + \"what\"", "16what");
        ev(f, "14 / 2", 7);
        ev(f, "31 / 9.0", 31 / 9.0);
        ev(f, "14 % 2", 0);
        ev(f, "31 % 9.0", 4);
        ev(f, "3*2", 6);
        ev(f, "(16 - 4) - 8", 4);
        ev(f, "14 + 6 >= 19 - 2", true);
        ev(f, "!true", false);
        ev(f, "!14", false);
        ev(f, "!!true", true);
        ev(f, "!(true & false)", true);
        ev(f, "true & !false", true);
        ev(f, "list(1, \"b\", 3, [[4]])", L(1, "b", 3, link("4")));
        source(f, "\"hello\"", new Ast.FolderSource("hello"));
        source(f, "#neat", new Ast.TagSource("#neat"));
        query(f, "FROM csv(\"data/a.csv\")", "LIST FROM csv(\"data/a.csv\")", q -> true);
        source(f, "-\"hello\"", new Ast.NotSource(new Ast.FolderSource("hello")));
        source(f, "!\"hello\"", new Ast.NotSource(new Ast.FolderSource("hello")));
        source(f, "-#neat", new Ast.NotSource(new Ast.TagSource("#neat")));
        source(f, "!#neat", new Ast.NotSource(new Ast.TagSource("#neat")));
        source(f, "(\"lma0\")", new Ast.FolderSource("lma0"));
        source(f, "(#neat0)", new Ast.TagSource("#neat0"));
        source(f, "\"lma0\" or #neat",
                new Ast.BinarySource("or", new Ast.FolderSource("lma0"), new Ast.TagSource("#neat")));
        source(f, "\"meme\" & #dirty",
                new Ast.BinarySource("and", new Ast.FolderSource("meme"), new Ast.TagSource("#dirty")));
        source(f, "-(#neat)", new Ast.NotSource(new Ast.TagSource("#neat")));
        source(f, "!(#neat)", new Ast.NotSource(new Ast.TagSource("#neat")));
        source(f, "-(\"meme\" & #dirty)", new Ast.NotSource(
                new Ast.BinarySource("and", new Ast.FolderSource("meme"), new Ast.TagSource("#dirty"))));
        source(f, "-\"meme\" & #dirty", new Ast.BinarySource("and",
                new Ast.NotSource(new Ast.FolderSource("meme")), new Ast.TagSource("#dirty")));
        source(f, "#daily/2021/20/08", new Ast.TagSource("#daily/2021/20/08"));
        source(f, "#hello-from-marketing/yes", new Ast.TagSource("#hello-from-marketing/yes"));
        source(f, "#📷", new Ast.TagSource("#📷"));
        source(f, "#🌱/🌿", new Ast.TagSource("#🌱/🌿"));
        source(f, "#⚙️", new Ast.TagSource("#⚙️"));
        source(f, "#début", new Ast.TagSource("#début"));
        inNote(f, "---\nlma0: 1\n---\n", "lma0", 1);
        inNote(f, "😊:: 2", "😊", 2);
        inNote(f, "📷:: 3", "📷", 3);
        rejects(f, "a*b*");
    }

    private static void queryParseTests() {
        String f = "parse/parse.query.test.ts";
        for (String type : List.of("TASK", "task", "LIST", "list", "TABLE", "table")) {
            for (String suffix : List.of("", " ", "\n", " \n", "\n ")) {
                String text = type + suffix;
                query(f, "just " + oneLine(text), text, q -> q.kind().name().equalsIgnoreCase(type));
            }
        }
        query(f, "lIsT", "lIsT", q -> q.kind() == Ast.Kind.LIST);
        rejectsQuery(f, "vehicle");
        query(f, "list from [[Stuff]]", "list from [[Stuff]]",
                q -> q.kind() == Ast.Kind.LIST && !q.withoutId() && new Ast.IncomingLinks("Stuff").equals(q.source()));
        query(f, "TABLE time-played", "TABLE time-played",
                q -> q.columns().size() == 1 && "time-played".equals(q.columns().get(0).header()));
        query(f, "TABLE (time-played + 4) as something", "TABLE (time-played + 4) as something",
                q -> q.columns().size() == 1 && "something".equals(q.columns().get(0).header()));
        query(f, "TABLE 8 + 4", "TABLE 8 + 4",
                q -> q.columns().size() == 1 && "8 + 4".equals(q.columns().get(0).header()));
        query(f, "SORT time-played DESC", "LIST SORT time-played DESC",
                q -> q.sorts().size() == 1 && !q.sorts().get(0).ascending());
        query(f, "SORT (time-played - \"where\")", "LIST SORT (time-played - \"where\")",
                q -> q.sorts().size() == 1 && q.sorts().get(0).ascending());
        query(f, "task from #games", "task from #games",
                q -> q.kind() == Ast.Kind.TASK && new Ast.TagSource("#games").equals(q.source()));
        query(f, "LIST file.name FROM #games", "LIST file.name FROM #games",
                q -> q.kind() == Ast.Kind.LIST && q.columns().size() == 1 && !q.withoutId());
        query(f, "LIST WITHOUT ID file.name FROM #games", "LIST WITHOUT ID file.name FROM #games",
                q -> q.kind() == Ast.Kind.LIST && q.columns().size() == 1 && q.withoutId());
        query(f, "TABLE time-played, rating, length FROM #games", "TABLE time-played, rating, length FROM #games",
                q -> q.columns().size() == 3 && "rating".equals(q.columns().get(1).header()) && !q.withoutId()
                        && new Ast.TagSource("#games").equals(q.source()));
        Ast.Source gamesOrGaming = new Ast.BinarySource("or", new Ast.TagSource("#games"), new Ast.TagSource("#gaming"));
        query(f, "fat query",
                "TABLE (time-played + 100) as long, rating as rate, length\n"
                        + "FROM #games or #gaming\n"
                        + "WHERE long > 150 and rate - 10 < 40\n"
                        + "SORT length + 8 + 4 DESCENDING, long ASC",
                q -> q.columns().size() == 3 && gamesOrGaming.equals(q.source()) && q.sorts().size() == 2);
        query(f, "commented query",
                "// This is a comment at the beginning\n"
                        + "TABLE (time-played + 100) as long, rating as rate, length\n"
                        + "// This is a comment\n"
                        + "// This is a second comment\n"
                        + "FROM #games or #gaming  // This is an inline comment\n"
                        + "// This is a third comment\n"
                        + "WHERE long > 150 and rate - 10 < 40\n"
                        + "// This is a fourth comment\n"
                        + "\n"
                        + "   // This is a comment with whitespace prior\n"
                        + "SORT length + 8 + 4 DESCENDING, long ASC\n"
                        + "// This is a comment at the end",
                q -> q.columns().size() == 3 && gamesOrGaming.equals(q.source()) && q.sorts().size() == 2);
        query(f, "comment inside a string is text", "TABLE \"// not a comment\" AS label",
                q -> q.columns().size() == 1 && "label".equals(q.columns().get(0).header()));
        query(f, "TABLE WITHOUT ID name, value", "TABLE WITHOUT ID name, value",
                q -> q.kind() == Ast.Kind.TABLE && q.withoutId());
        query(f, "TABLE    WITHOUT     ID   name, value", "TABLE    WITHOUT     ID   name, value",
                q -> q.kind() == Ast.Kind.TABLE && q.withoutId());
        query(f, "CALENDAR my-date FROM #games WHERE foo > 100", "CALENDAR my-date FROM #games\nWHERE foo > 100",
                q -> "CALENDAR".equals(q.kind().name()) && new Ast.TagSource("#games").equals(q.source()));
    }

    private static void inlineFieldTests() {
        String f = "parse/parse.inline.test.ts";
        inNote(f, "a:: [[yes, no, and maybe]]", "a", link("yes, no, and maybe"));
        inNote(f, "a:: 14", "a", 14);
        inNote(f, "a:: \"yes,\"", "a", "yes,");
        inNote(f, "a:: [[test]]", "a", link("test"));
        inNote(f, "a:: [[test]],", "a", L(link("test")));
        inNote(f, "a:: [[test]], [[test2]]", "a", L(link("test"), link("test2")));
        inNote(f, "a:: 1, 2, 3, \"hello\"", "a", L(1, 2, 3, "hello"));
        inNote(f, "a:: true", "a", true);
        inNote(f, "a:: False", "a", false);
        inNote(f, "Text [key:value] here", "key", null);
        inNote(f, "Text (key:value) here", "key", null);
        inNote(f, "Text [key::value] here", "key", "value");
        inNote(f, "Text (key::value) here", "key", "value");
        inNote(f, "[key:: value] and so thus, [key2:: value2]", "key", "value");
        inNote(f, "[key:: value] and so thus, [key2:: value2]", "key2", "value2");
        inNote(f, "[[[[hello:: 16]]", "hello", 16);
        inNote(f, "This is some text. [key:: [value]]", "key", "[value]");
        inNote(f, "Hello? [key! :: \\[value]", "key!", "\\[value");
        inNote(f, "      - [ ] Huh! [p:: 1]", "file.tasks[0].p", 1);
        inNote(f, "Text [link:: <a href=\"Page\">Value</a>]", "link", "<a href=\"Page\">Value</a>");
        inNote(f, "- [ ] testTask 🗓️2022-07-14", "file.tasks[0].due", D(2022, 7, 14));
        inNote(f, "- [ ] testTask 🗓2022-07-14", "file.tasks[0].due", D(2022, 7, 14));
        inNote(f, " - [ ] testTask \u2795" + "2022-07-25", "file.tasks[0].created", D(2022, 7, 25));
        inNote(f, " - [ ] testTask 🛫2022-07-21", "file.tasks[0].start", D(2022, 7, 21));
        inNote(f, " - [ ] testTask ⏳2022-07-24", "file.tasks[0].scheduled", D(2022, 7, 24));
        inNote(f, "- [x] a completed task ✅ 2022-07-26", "file.tasks[0].completion", D(2022, 7, 26));
    }

    private static void fileTests() {
        String f = "markdown/parse.file.test.ts";
        inNote(f, "---\na: 1\nb: 2\n---\n", "file.tags", L());
        inNote(f, "---\ntag: hello\n---\n", "file.tags", L("#hello"));
        inNote(f, "---\ntag: [hello, goodbye]\n---\n", "file.tags", L("#hello", "#goodbye"));
        inNote(f, "---\ntag: hello goodbye\n---\n", "file.tags", L("#hello", "#goodbye"));
        inNote(f, "---\ntag: hello, goodbye\n---\n", "file.tags", L("#hello", "#goodbye"));
        inNote(f, "- [ ] hello", "file.tasks[0].tags", L());
        inNote(f, "- [ ] and text #hello", "file.tasks[0].tags", L("#hello"));
        inNote(f, "- [ ] #and/thing text #hello", "file.tasks[0].tags", L("#and/thing", "#hello"));
        inNote(f, "- [ ] #one,#two, #three", "file.tasks[0].tags", L("#one", "#two", "#three"));
        inNote(f, "- [ ] #one;;;#two; #three", "file.tasks[0].tags", L("#one", "#two", "#three"));
        inNote(f, "- [ ] [#one]]#two;;#four()() #three", "file.tasks[0].tags", L("#one", "#two", "#four", "#three"));
        f = "util/normalize.test.ts";
        inNote(f, "test:: 1", "test", 1);
        inNote(f, "property:: 1", "property", 1);
        inNote(f, "test thing:: 1", "test-thing", 1);
        inNote(f, "This     is test:: 1", "this-is-test", 1);
        inNote(f, "test thing 3:: 1", "test-thing-3", 1);
        inNote(f, "This is a Test.:: 1", "this-is-a-test", 1);
        inNote(f, "Yes-sir:: 1", "yes-sir", 1);
        inNote(f, "Статус:: 1", "статус", 1);
        inNote(f, "## Header  [[Outer Wilds]]  \n- [ ] t", "meta(file.tasks[0].section).subpath",
                "Header Outer Wilds");
        inNote(f, "## **Header** *Value\n- [ ] t", "meta(file.tasks[0].section).subpath", "Header Value");
        f = "data/values.test.ts";
        ev(f, "[[test]] = [[test]]", true);
        ev(f, "[[test]] = [[test2]]", false);
        ev(f, "[[test]] = [[test#Hello]]", false);
        ev(f, "[[test#abc]] = [[test#^abc]]", false);
        ev(f, "[[test]] < [[test2]]", true);
        ev(f, "[[test]] < [[test#Hello]]", true);
    }

    public static void main(String[] args) {
        // Failures known when the bench was written, by the phase of the plan that fixes them.
        knownFailures();

        evalTests();
        functionsTests();
        stringTests();
        aggregationTests();
        vectorizationTests();
        coerceAndConstructorTests();
        metaTests();
        expressionParseTests();
        queryParseTests();
        inlineFieldTests();
        fileTests();

        List<String> unexpected = new ArrayList<>();
        for (Map.Entry<String, String> e : failing.entrySet()) {
            if (!KNOWN_FAILING.containsKey(e.getKey())) {
                unexpected.add(e.getKey() + "  -> " + e.getValue());
            }
        }
        List<String> fixed = new ArrayList<>();
        for (String id : KNOWN_FAILING.keySet()) {
            if (passing.contains(id)) {
                fixed.add(id + "  (" + KNOWN_FAILING.get(id) + ")");
            } else if (!seen.contains(id)) {
                fixed.add(id + "  (no such case)");
            }
        }

        Map<String, Integer> byPhase = new TreeMap<>();
        for (String id : failing.keySet()) {
            byPhase.merge(KNOWN_FAILING.getOrDefault(id, "unexpected"), 1, Integer::sum);
        }
        System.out.println("\n-- Dataview acceptance bench --");
        System.out.println("  cases: " + seen.size() + ", passing: " + passing.size() + ", failing: " + failing.size());
        byPhase.forEach((phase, count) -> System.out.println("  failing, " + phase + ": " + count));
        if (args.length > 0 && "--list".equals(args[0])) {
            failing.forEach((id, detail) -> System.out.println("  FAIL  " + id + "  -> " + detail));
        }
        for (String line : unexpected) {
            System.out.println("  UNEXPECTED FAIL  " + line);
        }
        for (String line : fixed) {
            System.out.println("  NOW PASSES (remove from KNOWN_FAILING)  " + line);
        }
        // Exactly this many: a case dropped by mistake (or added without updating this) shows.
        if (seen.size() != CASES) {
            System.out.println("  WRONG NUMBER OF CASES: " + seen.size() + ", expected " + CASES);
            System.exit(1);
        }
        if (!unexpected.isEmpty() || !fixed.isEmpty()) {
            System.exit(1);
        }
    }

    private static void known(String phase, String... ids) {
        for (String id : ids) {
            KNOWN_FAILING.put(id, phase);
        }
    }

    private static void knownFailures() {
        known("phase 3: functions, durations and links",
                "function/eval.test.ts :: (date(2021-05-04) - date(1997-05-17)).years",
                "function/functions.test.ts :: lower(list(\"A\", \"B\"))",
                "function/functions.test.ts :: contains(list(\"hello\"), \"he\")",
                "function/functions.test.ts :: flat(list(1, list(2, list(3, list(4, list(5))))), 3) == list(1,2,3,4,list(5))",
                "function/functions.test.ts :: flat(list(1, list(2, list(3, list(4, list(5))))), 10) == list(1,2,3,4,5)",
                "function/functions.test.ts :: slice(list(1, 2, 3, 4, 5), 3) == list(4, 5)",
                "function/functions.test.ts :: slice(list(1, 2, 3, 4, 5), 0, 2) == list(1, 2)",
                "function/functions.test.ts :: slice(list(1, 2, 3, 4, 5), -2) == list(4, 5)",
                "function/functions.test.ts :: slice(list(1, 2, 3, 4, 5), -1, 1) == list()",
                "function/functions.test.ts :: slice(list(1, 2, 3, 4, 5)) == list(1, 2, 3, 4, 5)",
                "function/functions.test.ts :: slice(list(date(\"2021-01-01\"), date(\"2022-02-02\"), date(\"2023-03-03\")), -2)",
                "function/functions.test.ts :: slice([\"ant\", \"bison\", \"camel\", \"duck\", \"elephant\"], -3)",
                "function/functions.test.ts :: display(\"test\")",
                "function/functions.test.ts :: display(\"[displayname](http://example.com)\")",
                "function/functions.test.ts :: display(\"[[test]]\")",
                "function/functions.test.ts :: display(\"[[test|displayname]]\")",
                "function/functions.test.ts :: display(\"long [[test]] **with** [[test2|multiple]] [links](http://example.com)\")",
                "function/functions.test.ts :: display(1)",
                "function/functions.test.ts :: display(true)",
                "function/functions.test.ts :: display(null)",
                "function/functions.test.ts :: display(date(\"2024-11-18\"))",
                "function/functions.test.ts :: display(dur(\"7 hours\"))",
                "function/functions.test.ts :: display(link(\"path/to/file.md\"))",
                "function/functions.test.ts :: display(link(\"path/to/file.md\", \"displayname\"))",
                "function/functions.test.ts :: display(list(\"test\", 2, link(\"file.md\")))",
                "function/functions.test.ts :: default(list(1, null, null), 2)",
                "function/functions.test.ts :: ldefault(null, 1)",
                "function/functions.test.ts :: ldefault(2, 1)",
                "function/functions.test.ts :: hash(\"2024-03-17\", \"\")",
                "function/functions.test.ts :: hash(\"2024-03-17\", 2)",
                "function/functions.test.ts :: hash(\"2024-03-17\", \"Home\")",
                "function/functions.test.ts :: hash(\"2024-03-17\", \"note a1\", 21)",
                "function/functions.test.ts :: extract(object(\"mtime\", 1), \"mtime\")",
                "function/functions.test.ts :: extract(object(\"mtime\", 1, \"yes\", \"hello\"), \"yes\", \"mtime\")",
                "function/functions.test.ts :: nonnull(null, null, 1)",
                "function/functions.test.ts :: date(\"12/31/2022\", \"MM/dd/yyyy\")",
                "function/functions.test.ts :: date(\"210313\", \"yyMMdd\")",
                "function/functions.test.ts :: date(\"946778645012\",\"x\")",
                "function/functions.test.ts :: date(\"946778645\",\"X\")",
                "function/string.test.ts :: containsword(\"yes\", \"yes\")",
                "function/string.test.ts :: containsword(\"yes no\", \"no\")",
                "function/string.test.ts :: containsword(\"yes no\", \"maybe\")",
                "function/string.test.ts :: containsword(\"Hello there, chap!\", \"the\")",
                "function/string.test.ts :: containsword(\"Hello there, chap!\", \"there\")",
                "function/string.test.ts :: containsword(\"Hello there, chap!\", \"hello\")",
                "function/string.test.ts :: containsword(\"Hello there, chap!\", \"HELLO\")",
                "function/string.test.ts :: regextest(\".+\", \"stuff\")",
                "function/string.test.ts :: regextest(\".+\", \"\")",
                "function/string.test.ts :: regextest(\"\\w+\", \"m3me\")",
                "function/string.test.ts :: regextest(\"\\s+\", \"  \")",
                "function/string.test.ts :: regextest(\"what\", \"what are you doing?\")",
                "function/string.test.ts :: regexmatch(\".+\", \"stuff\")",
                "function/string.test.ts :: regexmatch(\".*\", \"\")",
                "function/string.test.ts :: regexmatch(\"\\w+\", \"m3me\")",
                "function/string.test.ts :: regexmatch(\"\\s+\", \"  \")",
                "function/string.test.ts :: split(\"hello world\", \"( )\") == list(\"hello\", \" \", \"world\")",
                "function/string.test.ts :: split(\"hello  world\", \"\\s+\") == list(\"hello\", \"world\")",
                "function/string.test.ts :: split(\"hello world\", \"( )(x)?\") == list(\"hello\", \" \", \"\", \"world\")",
                "function/string.test.ts :: split(\"hello there world\", \"(t?here)\") == list(\"hello \", \"there\", \" world\")",
                "function/string.test.ts :: split(\"hello there world\", \"( )(x)?\") == list(\"hello\", \" \", \"\", \"there\", \" \", \"\", \"world\")",
                "function/string.test.ts :: split(\"hello world\", \" \", 0) == list()",
                "function/string.test.ts :: split(\"hello world\", \" \", 1) == list(\"hello\")",
                "function/string.test.ts :: split(\"hello world\", \"( )\", 2) == list(\"hello\", \" \")",
                "function/string.test.ts :: startswith(\"Yes\", \"ye\")",
                "function/string.test.ts :: padleft(\"hello\", 10)",
                "function/string.test.ts :: padleft(\"hello\", 7)",
                "function/string.test.ts :: padleft(\"hello\", 7, \"x\")",
                "function/string.test.ts :: padright(\"hello\", 10)",
                "function/string.test.ts :: padright(\"hello\", 7)",
                "function/string.test.ts :: padright(\"hello\", 7, \"x\")",
                "function/string.test.ts :: padright(\"\", 1)",
                "function/string.test.ts :: substring(\"yes\", 1)",
                "function/string.test.ts :: substring(\"hello\", 3)",
                "function/string.test.ts :: substring(\"hello\", 3, 20)",
                "function/string.test.ts :: substring(\"hello\", 2, 4)",
                "function/string.test.ts :: substring(\"\", 0)",
                "function/string.test.ts :: truncate(\"Hello There!\", 8)",
                "function/string.test.ts :: truncate(\"Hello There!\", 10)",
                "function/aggregation.test.ts :: sum([\"a\", \"b\", \"c\"])",
                "function/aggregation.test.ts :: sum([])",
                "function/aggregation.test.ts :: all(regexmatch(\"a+\", list(\"a\", \"aaaa\")))",
                "function/aggregation.test.ts :: any(regexmatch(\"a+\", list(\"a\", \"aaab\")))",
                "function/aggregation.test.ts :: all(regextest(\"a+\", list(\"a\", \"aaaa\")))",
                "function/aggregation.test.ts :: all(regextest(\"a+\", list(\"a\", \"aaab\")))",
                "function/aggregation.test.ts :: any(regextest(\"a+\", list(\"a\", \"aaab\")))",
                "function/aggregation.test.ts :: firstvalue([])",
                "function/aggregation.test.ts :: firstvalue(null)",
                "function/aggregation.test.ts :: firstvalue([1, 2, 3])",
                "function/aggregation.test.ts :: firstvalue([null, 1, 2])",
                "function/vectorization.test.ts :: replace(list(\"yes\", \"re\"), \"e\", \"a\")",
                "function/vectorization.test.ts :: lower([\"YES\", \"nO\"])",
                "function/vectorization.test.ts :: upper([\"okay\", \"yep\", \"1\"])",
                "function/vectorization.test.ts :: replace([\"a\", \"b\", \"c\"], [\"a\", \"b\", \"c\"], \"d\")",
                "function/vectorization.test.ts :: replace([\"a\", \"b\", \"c\"], \"a\", [\"d\", \"e\", \"f\"])",
                "function/vectorization.test.ts :: replace([\"a\", \"b\", \"c\"], [\"a\", \"b\", \"c\"], [\"x\", \"y\", \"z\"])",
                "function/coerce.test.ts :: number(\"17 years\")",
                "function/meta.test.ts :: dur(\"8 minutes\")",
                "function/meta.test.ts :: dur(\"3 hrs\")",
                "function/meta.test.ts :: dur(\"2 days, 6 minutes\")",
                "function/meta.test.ts :: meta([[2021-11-01|Displayed link text]]).display",
                "function/meta.test.ts :: meta([[2021-11-01]]).display",
                "function/meta.test.ts :: meta([[My Project#Next Actions]]).path",
                "function/meta.test.ts :: meta([[My Project#^9bcbe8]]).path",
                "function/meta.test.ts :: meta([[My Project]]).path",
                "function/meta.test.ts :: meta([[My Project#Next Actions]]).subpath",
                "function/meta.test.ts :: meta([[My Project#^9bcbe8]]).subpath",
                "function/meta.test.ts :: meta([[My Project]]).subpath",
                "function/meta.test.ts :: meta([[My Project]]).type",
                "function/meta.test.ts :: meta([[My Project#Next Actions]]).type",
                "function/meta.test.ts :: meta([[My Project#^9bcbe8]]).type",
                "parse/parse.expression.test.ts :: dur(6 days)",
                "parse/parse.expression.test.ts :: dur(4min)",
                "parse/parse.expression.test.ts :: dur(4min) == dur(4 minutes)",
                "parse/parse.expression.test.ts :: dur(4min) == dur(4 minute)",
                "parse/parse.expression.test.ts :: dur(4 hr 15 min)",
                "parse/parse.expression.test.ts :: dur(4 hr 15 min) == dur(4h15m)",
                "parse/parse.expression.test.ts :: dur(4 hr 15 min) == dur(4 hours, 15 minutes)",
                "parse/parse.expression.test.ts :: dur(4 years 6 weeks 9 minutes 3 seconds)",
                "parse/parse.expression.test.ts :: dur(4 years 6 weeks 9 minutes 3 seconds) == dur(4yr6w9m3s)",
                "parse/parse.expression.test.ts :: dur(4 years 6 weeks 9 minutes 3 seconds) == dur(4 yrs, 6 wks, 9 mins, 3 s)",
                "parse/parse.expression.test.ts :: [[Hello \\| There]]",
                "parse/parse.expression.test.ts :: [[\\||Yes]]",
                "parse/parse.expression.test.ts :: meta([[test/Main#Yes]]).subpath",
                "parse/parse.expression.test.ts :: meta([[2020#^14df]]).type",
                "parse/parse.expression.test.ts :: meta([[test/Main#what|Yes]]).display",
                "parse/parse.expression.test.ts :: meta([[%Man + Machine%#^no|0h no]]).subpath",
                "parse/parse.expression.test.ts :: meta(![[hello]]).embed",
                "parse/parse.expression.test.ts :: query FROM csv(\"data/a.csv\")",
                "data/values.test.ts :: [[test]] = [[test#Hello]]",
                "data/values.test.ts :: [[test#abc]] = [[test#^abc]]",
                "data/values.test.ts :: [[test]] < [[test#Hello]]");
        known("phase 4: lists, tasks and inline fields",
                "parse/parse.expression.test.ts :: note 😊:: 2 :: 😊",
                "parse/parse.expression.test.ts :: note 📷:: 3 :: 📷",
                "parse/parse.inline.test.ts :: note a:: \"yes,\" :: a",
                "parse/parse.inline.test.ts :: note a:: [[test]], :: a",
                "parse/parse.inline.test.ts :: note a:: 1, 2, 3, \"hello\" :: a",
                "parse/parse.inline.test.ts :: note This is some text. [key:: [value]] :: key",
                "parse/parse.inline.test.ts :: note Hello? [key! :: \\[value] :: key!",
                "parse/parse.inline.test.ts :: note - [ ] testTask 🗓️2022-07-14 :: file.tasks[0].due",
                "parse/parse.inline.test.ts :: note - [ ] testTask 🗓2022-07-14 :: file.tasks[0].due",
                "parse/parse.inline.test.ts :: note  - [ ] testTask ➕2022-07-25 :: file.tasks[0].created",
                "parse/parse.inline.test.ts :: note  - [ ] testTask 🛫2022-07-21 :: file.tasks[0].start",
                "parse/parse.inline.test.ts :: note  - [ ] testTask ⏳2022-07-24 :: file.tasks[0].scheduled",
                "parse/parse.inline.test.ts :: note - [x] a completed task ✅ 2022-07-26 :: file.tasks[0].completion",
                "markdown/parse.file.test.ts :: note ---\\ntag: hello goodbye\\n---\\n :: file.tags",
                "markdown/parse.file.test.ts :: note - [ ] hello :: file.tasks[0].tags",
                "markdown/parse.file.test.ts :: note - [ ] and text #hello :: file.tasks[0].tags",
                "markdown/parse.file.test.ts :: note - [ ] #and/thing text #hello :: file.tasks[0].tags",
                "markdown/parse.file.test.ts :: note - [ ] #one,#two, #three :: file.tasks[0].tags",
                "markdown/parse.file.test.ts :: note - [ ] #one;;;#two; #three :: file.tasks[0].tags",
                "markdown/parse.file.test.ts :: note - [ ] [#one]]#two;;#four()() #three :: file.tasks[0].tags",
                "util/normalize.test.ts :: note This     is test:: 1 :: this-is-test",
                "util/normalize.test.ts :: note This is a Test.:: 1 :: this-is-a-test",
                "util/normalize.test.ts :: note Статус:: 1 :: статус",
                "util/normalize.test.ts :: note ## Header  [[Outer Wilds]]  \\n- [ ] t :: meta(file.tasks[0].section).subpath",
                "util/normalize.test.ts :: note ## **Header** *Value\\n- [ ] t :: meta(file.tasks[0].section).subpath");
        known("phase 6: CALENDAR",
                "parse/parse.query.test.ts :: query CALENDAR my-date FROM #games WHERE foo > 100");
    }
}
