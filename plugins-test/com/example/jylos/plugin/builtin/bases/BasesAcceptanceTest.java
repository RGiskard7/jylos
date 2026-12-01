package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Acceptance bench for Bases formulas: the examples of Obsidian's published Bases help
 * (https://github.com/obsidianmd/obsidian-help, en/Bases/Functions.md and Bases syntax.md),
 * each expression with the result the help gives for it, run against this plugin's evaluator.
 * Only the inputs and results are taken; no code.
 */
public final class BasesAcceptanceTest {

    /** Every case of the bench: a case dropped by mistake shows as a different count. */
    private static final int CASES = 76;

    private static final List<String> failures = new ArrayList<>();
    private static int passed;

    private static List<Object> L(Object... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static void ev(String expression, Object expected) {
        try {
            Object actual = BasesEvaluator.standalone().evaluate(BasesExpr.parse(expression));
            if (same(expected, actual)) {
                passed++;
            } else {
                failures.add(expression + "  -> got " + actual + ", expected " + expected);
            }
        } catch (RuntimeException e) {
            failures.add(expression + "  -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static boolean same(Object expected, Object actual) {
        if (expected == null) {
            return actual == null;
        }
        if (expected instanceof Number n) {
            return actual instanceof Number a && Math.abs(n.doubleValue() - a.doubleValue()) < 1e-9;
        }
        if (expected instanceof List<?> list) {
            if (!(actual instanceof List<?> a) || a.size() != list.size()) {
                return false;
            }
            for (int i = 0; i < list.size(); i++) {
                if (!same(list.get(i), a.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (expected instanceof LocalDate d) {
            return d.equals(actual) || d.atStartOfDay().equals(actual);
        }
        return expected.equals(actual);
    }

    public static void main(String[] args) {
        // Global functions.
        ev("if(true, \"Modified\", \"Unmodified\")", "Modified");
        ev("if(false, \"Modified\", \"Unmodified\")", "Unmodified");
        ev("if(false, \"Modified\")", null);
        ev("list(\"value\")", L("value"));
        ev("list([1, 2])", L(1, 2));
        ev("max(1, 5, 3)", 5);
        ev("min(1, 5, 3)", 1);
        ev("number(\"3.4\")", 3.4);
        ev("number(true)", 1);
        ev("date(\"2025-01-01 12:00:00\")", LocalDateTime.of(2025, 1, 1, 12, 0, 0));
        ev("date(\"2024-12-01\") + \"1M\" + \"4h\" + \"3m\"", LocalDateTime.of(2025, 1, 1, 4, 3, 0));
        ev("date(\"2025-05-27\").format(\"YYYY-MM-DD\")", "2025-05-27");
        ev("date(\"2025-05-27 08:30:00\").date().format(\"YYYY-MM-DD HH:mm:ss\")", "2025-05-27 00:00:00");
        ev("date(\"2025-05-27 23:59:59\").time()", "23:59:59");
        ev("date(\"2025-05-27\").year", 2025);
        ev("date(\"2025-05-27\").month", 5);
        ev("date(\"2025-05-27\").day", 27);
        ev("date(\"2025-05-27\").isEmpty()", false);
        ev("(date(\"2025-03-10\") - date(\"2025-03-01\")) > duration(\"8d\")", true);
        ev("today() + \"7d\" > today()", true);
        // Any type.
        ev("(1).isTruthy()", true);
        ev("\"example\".isType(\"string\")", true);
        ev("true.isType(\"boolean\")", true);
        ev("(123).toString()", "123");
        // String type.
        ev("\"hello\".length", 5);
        ev("\"hello\".contains(\"ell\")", true);
        ev("\"hello\".containsAll(\"h\", \"e\")", true);
        ev("\"hello\".containsAny(\"x\", \"y\", \"e\")", true);
        ev("\"hello\".endsWith(\"lo\")", true);
        ev("\"Hello world\".isEmpty()", false);
        ev("\"\".isEmpty()", true);
        ev("\"Hello\".lower()", "hello");
        ev("\"a:b:c:d\".replace(\":\", \"-\")", "a-b-c-d");
        ev("\"a:b:c:d\".replace(/:/, \"-\")", "a-b:c:d");
        ev("\"a:b:c:d\".replace(/:/g, \"-\")", "a-b-c-d");
        ev("\"John Smith\".replace(/(\\w+) (\\w+)/, \"$2, $1\")", "Smith, John");
        ev("\"123\".repeat(2)", "123123");
        ev("\"hello\".reverse()", "olleh");
        ev("\"hello\".slice(1, 4)", "ell");
        ev("\"a,b,c,d\".split(\",\", 3)", L("a", "b", "c"));
        ev("\"a,b,c,d\".split(/,/, 3)", L("a", "b", "c"));
        ev("\"hello\".startsWith(\"he\")", true);
        ev("\"hello world\".title()", "Hello World");
        ev("\"  hi  \".trim()", "hi");
        // Number type.
        ev("(-5).abs()", 5);
        ev("(2.1).ceil()", 3);
        ev("(2.9).floor()", 2);
        ev("(5).isEmpty()", false);
        ev("(2.5).round()", 3);
        ev("(2.3333).round(2)", 2.33);
        ev("(3.14159).toFixed(2)", "3.14");
        // List type.
        ev("[1,2,3].length", 3);
        ev("[1,2,3].contains(2)", true);
        ev("[1,2,3].containsAll(2,3)", true);
        ev("[1,2,3].containsAny(3,4)", true);
        ev("[1,2,3,4].filter(value > 2)", L(3, 4));
        ev("[1,[2,3]].flat()", L(1, 2, 3));
        ev("[1,2,3].isEmpty()", false);
        ev("[1,2,3].join(\",\")", "1,2,3");
        ev("[1,2,3,4].map(value + 1)", L(2, 3, 4, 5));
        ev("[1,2,3].reduce(acc + value, 0)", 6);
        ev("[5,9,2].filter(value.isType(\"number\")).reduce(if(acc == null || value > acc, value, acc), null)", 9);
        ev("[1,2,3].reverse()", L(3, 2, 1));
        ev("[1,2,3,4].slice(1,3)", L(2, 3));
        ev("[3, 1, 2].sort()", L(1, 2, 3));
        ev("[\"c\", \"a\", \"b\"].sort()", L("a", "b", "c"));
        ev("[1,2,2,3].unique()", L(1, 2, 3));
        ev("[10, 20].map(index)", L(0, 1));
        // Regular expressions.
        ev("/abc/.matches(\"abcde\")", true);
        // Operators.
        ev("12 + 8 - 4 / 2", 18);
        ev("2 * (3 + 1)", 8);
        ev("7 % 3", 1);
        ev("\"a\" == \"a\" && !(1 > 2)", true);
        ev("1 == 2 || 3 >= 3", true);
        ev("1 != 1", false);
        ev("\"done\" != \"todo\"", true);

        System.out.println("\n-- Bases acceptance bench --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        if (passed + failures.size() != CASES) {
            failures.add("the bench has " + (passed + failures.size()) + " cases, not " + CASES);
        }
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
