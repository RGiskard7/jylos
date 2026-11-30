package com.example.jylos.plugin.builtin.dataview;

import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Evaluates parsed expressions against a result row.
 *
 * <h2>Dates and durations</h2>
 * <p>Durations are plain day counts rather than a dedicated type: {@code date(today) - 7}
 * and {@code date(today) - dur("1 week")} both mean "seven days ago", and subtracting two
 * dates yields the number of days between them. A full duration type would buy little
 * here — every practical vault query works in days — while adding a second numeric
 * hierarchy to every arithmetic and comparison path.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DqlEvaluator {

    /** A page under evaluation, plus any names bound by FLATTEN or GROUP BY. */
    record Row(Page page, Map<String, Object> bindings) {

        static Row of(Page page) {
            return new Row(page, Map.of());
        }

        Row bind(String name, Object value) {
            Map<String, Object> merged = new LinkedHashMap<>(bindings);
            merged.put(Page.normalizeKey(name), value);
            return new Row(page, merged);
        }
    }

    /**
     * A {@code (a, b) => body} value: its parameters, its body, and the row it was written
     * in, whose names the body still sees when the function runs elsewhere.
     */
    record Closure(List<String> parameters, Ast.Expr body, Row row) {
    }

    private final PageSource index;
    private final Page currentPage;

    DqlEvaluator(PageSource index, Page currentPage) {
        this.index = index;
        this.currentPage = currentPage;
    }

    Object evaluate(Ast.Expr expression, Row row) {
        if (expression instanceof Ast.Literal literal) {
            return literal.value();
        }
        if (expression instanceof Ast.Variable variable) {
            return resolveVariable(variable.name(), row);
        }
        if (expression instanceof Ast.FieldAccess field) {
            return accessField(evaluate(field.target(), row), field.name());
        }
        if (expression instanceof Ast.IndexAccess indexAccess) {
            return accessIndex(evaluate(indexAccess.target(), row), evaluate(indexAccess.index(), row));
        }
        if (expression instanceof Ast.ListLiteral list) {
            List<Object> values = new ArrayList<>(list.elements().size());
            for (Ast.Expr element : list.elements()) {
                values.add(evaluate(element, row));
            }
            return values;
        }
        if (expression instanceof Ast.ObjectLiteral object) {
            Map<String, Object> values = new LinkedHashMap<>();
            for (Map.Entry<String, Ast.Expr> entry : object.entries().entrySet()) {
                values.put(entry.getKey(), evaluate(entry.getValue(), row));
            }
            return values;
        }
        if (expression instanceof Ast.Unary unary) {
            return applyUnary(unary.operator(), evaluate(unary.operand(), row));
        }
        if (expression instanceof Ast.Binary binary) {
            return applyBinary(binary, row);
        }
        if (expression instanceof Ast.Lambda lambda) {
            return new Closure(lambda.parameters(), lambda.body(), row);
        }
        if (expression instanceof Ast.Invoke invoke) {
            Object target = evaluate(invoke.target(), row);
            if (!(target instanceof Closure closure)) {
                throw new DqlException("Cannot call a " + DqlValue.typeName(target) + " — only a function, "
                        + "such as (x) => x + 1, can be called");
            }
            return apply(closure, evaluateAll(invoke.arguments(), row));
        }
        if (expression instanceof Ast.Call call) {
            List<Object> arguments = evaluateAll(call.arguments(), row);
            // A name bound to a function (by FLATTEN, GROUP BY or a lambda parameter) calls it.
            if (row.bindings().get(Page.normalizeKey(call.name())) instanceof Closure closure) {
                return apply(closure, arguments);
            }
            return callFunction(call.name(), arguments);
        }
        throw new DqlException("Cannot evaluate expression");
    }

    private List<Object> evaluateAll(List<Ast.Expr> expressions, Row row) {
        List<Object> values = new ArrayList<>(expressions.size());
        for (Ast.Expr expression : expressions) {
            values.add(evaluate(expression, row));
        }
        return values;
    }

    /** Runs a function value: its parameters bound to the arguments, missing ones to null. */
    Object apply(Closure closure, List<Object> arguments) {
        Row row = closure.row();
        for (int i = 0; i < closure.parameters().size(); i++) {
            row = row.bind(closure.parameters().get(i), i < arguments.size() ? arguments.get(i) : null);
        }
        return evaluate(closure.body(), row);
    }

    private Object apply(Object function, Object... arguments) {
        if (!(function instanceof Closure closure)) {
            throw new DqlException("Expected a function, such as (x) => x + 1, but got a "
                    + DqlValue.typeName(function));
        }
        return apply(closure, Arrays.asList(arguments));
    }

    // ── Names ────────────────────────────────────────────────────────────────

    private Object resolveVariable(String name, Row row) {
        String key = Page.normalizeKey(name);
        if (row.bindings().containsKey(key)) {
            return row.bindings().get(key);
        }
        if ("this".equals(key)) {
            return currentPage == null ? null : pageObject(currentPage);
        }
        switch (key) {
            case "today" -> {
                return LocalDate.now();
            }
            case "now" -> {
                return LocalDateTime.now();
            }
            case "tomorrow" -> {
                return LocalDate.now().plusDays(1);
            }
            case "yesterday" -> {
                return LocalDate.now().minusDays(1);
            }
            default -> {
                // fall through to page lookup
            }
        }
        if (row.page() != null) {
            return row.page().resolve(name);
        }
        return null;
    }

    /** Exposes a page as a plain map so {@code this.file.name} and {@code rows.x} work. */
    static Map<String, Object> pageObject(Page page) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("file", page.fileObject());
        object.putAll(page.userFields());
        return object;
    }

    private Object accessField(Object target, String name) {
        if (target == null) {
            return null;
        }
        if (target instanceof Map<?, ?> map) {
            String key = Page.normalizeKey(name);
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (Page.normalizeKey(String.valueOf(entry.getKey())).equals(key)) {
                    return entry.getValue();
                }
            }
            return null;
        }
        // Field access distributes over lists, which is what makes GROUP BY usable:
        // `rows.file.link` must yield one link per grouped page, not null.
        if (target instanceof List<?> list) {
            List<Object> mapped = new ArrayList<>(list.size());
            for (Object element : list) {
                mapped.add(accessField(element, name));
            }
            return mapped;
        }
        if (target instanceof Page page) {
            return accessField(pageObject(page), name);
        }
        if (target instanceof Task task) {
            return accessTaskField(task, Page.normalizeKey(name));
        }
        if (target instanceof Link link) {
            Page linked = index == null ? null : index.pageByTitle(link.target());
            return linked == null ? null : accessField(pageObject(linked), name);
        }
        if (target instanceof Dur dur) {
            return dur.field(name);
        }
        if (target instanceof LocalDate || target instanceof LocalDateTime) {
            return dateField(target instanceof LocalDate date ? date.atStartOfDay() : (LocalDateTime) target,
                    name.toLowerCase(Locale.ROOT));
        }
        return null;
    }

    /** The parts of a date a query can read, as {@code file.mday.year}. */
    private static Object dateField(LocalDateTime date, String name) {
        return switch (name) {
            case "year" -> (double) date.getYear();
            case "month" -> (double) date.getMonthValue();
            case "day" -> (double) date.getDayOfMonth();
            case "hour" -> (double) date.getHour();
            case "minute" -> (double) date.getMinute();
            case "second" -> (double) date.getSecond();
            case "millisecond" -> (double) (date.getNano() / 1_000_000);
            case "weekday" -> (double) date.getDayOfWeek().getValue();
            case "week" -> (double) date.get(WeekFields.ISO.weekOfWeekBasedYear());
            case "weekyear" -> (double) date.get(WeekFields.ISO.weekBasedYear());
            default -> null;
        };
    }

    /** A list item's own attributes, then its inline fields. */
    static Object accessTaskField(Task task, String key) {
        return switch (key) {
            case "text" -> task.text();
            case "completed" -> task.completed();
            case "checked" -> task.checked();
            case "fullycompleted" -> task.fullyCompleted();
            case "status" -> task.status();
            case "task" -> task.isTask();
            case "line" -> (double) task.line();
            case "linecount" -> 1.0;
            case "page", "path" -> task.pageTitle();
            case "link" -> task.itemLink();
            case "section" -> task.sectionLink();
            case "tags" -> new ArrayList<Object>(task.tags());
            case "outlinks" -> task.outlinks();
            case "children" -> new ArrayList<Object>(task.children());
            case "parent" -> task.parentLine() < 0 ? null : (double) task.parentLine();
            case "blockid" -> task.blockId();
            case "annotated" -> !task.fields().isEmpty();
            default -> task.fields().get(key);
        };
    }

    private Object accessIndex(Object target, Object index) {
        if (target == null) {
            return null;
        }
        if (target instanceof CharSequence text) {
            Double position = DqlValue.asNumber(index);
            if (position == null) {
                return accessField(target, DqlValue.toDisplayString(index));
            }
            int at = position.intValue();
            return at >= 0 && at < text.length() ? String.valueOf(text.charAt(at)) : null;
        }
        if (target instanceof LocalDate || target instanceof LocalDateTime) {
            return accessField(target, DqlValue.toDisplayString(index));
        }
        if (target instanceof List<?> list) {
            Double position = DqlValue.asNumber(index);
            if (position == null) {
                return null;
            }
            int at = position.intValue();
            if (at < 0) {
                at += list.size();
            }
            return at >= 0 && at < list.size() ? list.get(at) : null;
        }
        if (target instanceof Map<?, ?> map) {
            String key = Page.normalizeKey(DqlValue.toDisplayString(index));
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (Page.normalizeKey(String.valueOf(entry.getKey())).equals(key)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    // ── Operators ────────────────────────────────────────────────────────────

    private Object applyUnary(String operator, Object value) {
        if ("!".equals(operator)) {
            return !DqlValue.truthy(value);
        }
        Double number = DqlValue.asNumber(value);
        return number == null ? null : -number;
    }

    private Object applyBinary(Ast.Binary binary, Row row) {
        String operator = binary.operator();

        // Short-circuit: `x and y` must not evaluate y when x is already false, so a
        // guard like `field and field.length > 0` stays safe on pages without the field.
        if ("and".equals(operator)) {
            Object left = evaluate(binary.left(), row);
            return DqlValue.truthy(left) && DqlValue.truthy(evaluate(binary.right(), row));
        }
        if ("or".equals(operator)) {
            Object left = evaluate(binary.left(), row);
            return DqlValue.truthy(left) || DqlValue.truthy(evaluate(binary.right(), row));
        }

        Object left = evaluate(binary.left(), row);
        Object right = evaluate(binary.right(), row);

        return switch (operator) {
            case "=" -> DqlValue.equal(left, right);
            case "!=" -> !DqlValue.equal(left, right);
            case ">" -> DqlValue.compare(left, right) > 0;
            case ">=" -> DqlValue.compare(left, right) >= 0;
            case "<" -> DqlValue.compare(left, right) < 0;
            case "<=" -> DqlValue.compare(left, right) <= 0;
            case "+" -> add(left, right);
            case "-" -> subtract(left, right);
            case "*" -> left instanceof Dur dur && right instanceof Number n ? dur.times(n.doubleValue())
                    : right instanceof Dur dur && left instanceof Number n ? dur.times(n.doubleValue())
                    : multiply(left, right);
            case "/" -> left instanceof Dur dur && right instanceof Number n && n.doubleValue() != 0
                    ? dur.times(1 / n.doubleValue()) : divide(left, right);
            case "%" -> arithmetic(left, right, (a, b) -> b == 0 ? Double.NaN : a % b);
            default -> throw new DqlException("Unknown operator '" + operator + "'");
        };
    }

    private interface Arithmetic {
        double apply(double left, double right);
    }

    private static Object arithmetic(Object left, Object right, Arithmetic operation) {
        Double a = DqlValue.asNumber(left);
        Double b = DqlValue.asNumber(right);
        if (a == null || b == null) {
            return null;
        }
        return operation.apply(a, b);
    }

    /** Numbers multiply; a text times a number repeats it, as {@code "a" * 3} is {@code "aaa"}. */
    private static Object multiply(Object left, Object right) {
        if (left instanceof CharSequence text && right instanceof Number times) {
            return String.valueOf(text).repeat(Math.max(0, times.intValue()));
        }
        if (left instanceof Number times && right instanceof CharSequence text) {
            return String.valueOf(text).repeat(Math.max(0, times.intValue()));
        }
        return arithmetic(left, right, (a, b) -> a * b);
    }

    private static Object divide(Object left, Object right) {
        Double b = DqlValue.asNumber(right);
        if (b != null && b == 0) {
            return null;
        }
        return arithmetic(left, right, (x, y) -> x / y);
    }

    private static Object add(Object left, Object right) {
        Object timed = durationArithmetic(left, right, 1);
        if (timed != null) {
            return timed;
        }
        if (left instanceof List<?> || right instanceof List<?>) {
            List<Object> combined = new ArrayList<>(DqlValue.asList(left));
            combined.addAll(DqlValue.asList(right));
            return combined;
        }
        Object shifted = shiftDate(left, right, 1);
        if (shifted != null) {
            return shifted;
        }
        Double a = DqlValue.asNumber(left);
        Double b = DqlValue.asNumber(right);
        if (a != null && b != null && !(left instanceof CharSequence) && !(right instanceof CharSequence)) {
            return a + b;
        }
        return DqlValue.toDisplayString(left) + DqlValue.toDisplayString(right);
    }

    private static Object subtract(Object left, Object right) {
        // Two dates yield the duration between them: (date(2021-05-04) - date(1997-05-17)).years is 23.
        if (isDate(left) && isDate(right)) {
            return Dur.between(toDateTime(left), toDateTime(right));
        }
        Object timed = durationArithmetic(left, right, -1);
        if (timed != null) {
            return timed;
        }
        Object shifted = shiftDate(left, right, -1);
        if (shifted != null) {
            return shifted;
        }
        return arithmetic(left, right, (a, b) -> a - b);
    }

    /**
     * A date plus or minus a duration (by calendar), two durations added or subtracted, or a
     * duration and a number of days; {@code null} when neither side is a duration.
     */
    private static Object durationArithmetic(Object left, Object right, int sign) {
        if (right instanceof Dur dur && isDate(left)) {
            return dur.shift(left, sign);
        }
        if (left instanceof Dur dur && isDate(right) && sign > 0) {
            return dur.shift(right, 1);
        }
        if (left instanceof Dur a && right instanceof Dur b) {
            return a.plus(b, sign);
        }
        if (left instanceof Dur a && right instanceof Number days) {
            return a.plus(new Dur(0, 0, 0, days.doubleValue(), 0, 0, 0, 0), sign);
        }
        return null;
    }

    /** {@code dur(…)}: a duration from text ({@code "1 week"}), a number of days, or itself. */
    private static Object durOf(Object value) {
        if (value instanceof Dur dur) {
            return dur;
        }
        if (value instanceof Number days) {
            return new Dur(0, 0, 0, days.doubleValue(), 0, 0, 0, 0);
        }
        return value == null ? null : Dur.parse(DqlValue.toDisplayString(value));
    }

    /** Adds or subtracts a day count from a date, preserving date vs date-time type. */
    private static Object shiftDate(Object left, Object right, int sign) {
        if (!isDate(left) || isDate(right)) {
            return null;
        }
        Double days = DqlValue.asNumber(right);
        if (days == null) {
            return null;
        }
        long amount = sign * days.longValue();
        if (left instanceof LocalDate date) {
            return date.plusDays(amount);
        }
        return ((LocalDateTime) left).plusDays(amount);
    }

    private static boolean isDate(Object value) {
        return value instanceof LocalDate || value instanceof LocalDateTime;
    }

    private static LocalDateTime toDateTime(Object value) {
        return value instanceof LocalDate date ? date.atStartOfDay() : (LocalDateTime) value;
    }

    // ── Functions ────────────────────────────────────────────────────────────

    private Object callFunction(String name, List<Object> arguments) {
        Object first = arguments.isEmpty() ? null : arguments.get(0);
        Object second = arguments.size() > 1 ? arguments.get(1) : null;
        Object third = arguments.size() > 2 ? arguments.get(2) : null;

        return switch (name) {
            case "length" -> lengthOf(first);
            case "contains" -> DqlValue.contains(first, second);
            case "icontains" -> DqlValue.toDisplayString(first).toLowerCase(Locale.ROOT)
                    .contains(DqlValue.toDisplayString(second).toLowerCase(Locale.ROOT));
            case "econtains" -> exactContains(first, second);
            case "typeof" -> DqlValue.typeName(first);

            case "lower" -> vectorize(first, null, (text, unused) -> text == null ? null
                    : DqlValue.toDisplayString(text).toLowerCase(Locale.ROOT));
            case "upper" -> vectorize(first, null, (text, unused) -> text == null ? null
                    : DqlValue.toDisplayString(text).toUpperCase(Locale.ROOT));
            case "replace" -> vectorize3(first, second, third, (text, from, to) -> text == null ? null
                    : DqlValue.toDisplayString(text).replace(DqlValue.toDisplayString(from),
                            DqlValue.toDisplayString(to)));
            case "split" -> splitText(first, second, third);
            case "containsword" -> vectorize(first, second, (text, word) -> text == null || word == null ? null
                    : Pattern.compile(".*\\b" + Pattern.quote(DqlValue.toDisplayString(word)) + "\\b.*",
                            Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(DqlValue.toDisplayString(text)).matches());
            case "substring" -> vectorize3(first, second, third, DqlEvaluator::substring);
            case "padleft" -> vectorize3(first, second, third, (text, length, pad) -> pad(text, length, pad, true));
            case "padright" -> vectorize3(first, second, third, (text, length, pad) -> pad(text, length, pad, false));
            case "slice" -> first instanceof List<?> list ? slice(list, second, third) : null;
            case "firstvalue" -> firstValue(first);
            case "extract" -> extract(arguments);
            case "display" -> display(first);
            case "hash" -> hash(first, second, third);
            case "join" -> joinList(first, second);
            case "truncate" -> truncate(first, second, third);
            case "startswith" -> vectorize(first, second, (text, start) -> text == null || start == null ? null
                    : DqlValue.toDisplayString(text).startsWith(DqlValue.toDisplayString(start)));
            case "endswith" -> vectorize(first, second, (text, end) -> text == null || end == null ? null
                    : DqlValue.toDisplayString(text).endsWith(DqlValue.toDisplayString(end)));
            case "regextest" -> vectorize(first, second, (pattern, text) -> regexTest(pattern, text, false));
            case "regexmatch" -> vectorize(first, second, (pattern, text) -> regexTest(pattern, text, true));
            case "regexreplace" -> regexReplace(first, second, third);

            case "number" -> vectorize(first, null, (value, unused) -> numberIn(value));
            case "string" -> DqlValue.toDisplayString(first);
            case "round" -> round(first, second);
            case "floor" -> applyMath(first, Math::floor);
            case "ceil" -> applyMath(first, Math::ceil);
            case "abs" -> applyMath(first, Math::abs);
            case "min" -> extremum(arguments, true);
            case "max" -> extremum(arguments, false);
            case "sum" -> first instanceof List<?> list ? reduceList(list, "+") : first;
            case "product" -> first instanceof List<?> list ? reduceList(list, "*") : first;
            case "currencyformat" -> currency(first, second);
            case "localtime" -> first;
            case "average" -> average(arguments);

            case "date" -> second == null ? dateOf(first) : dateIn(first, second);
            case "dateformat" -> formatDate(first, second);
            case "striptime" -> stripTime(first);
            case "dur" -> durOf(first);
            case "durationformat" -> first instanceof Dur dur && second != null
                    ? dur.format(DqlValue.toDisplayString(second)) : null;

            case "default" -> vectorize(first, second, (value, fallback) -> value == null ? fallback : value);
            case "ldefault", "ifnull" -> first == null ? second : first;
            case "nonnull" -> arguments.size() == 1 && first instanceof List<?> ? nonNull(first) : nonNull(arguments);
            case "choice" -> DqlValue.truthy(first) ? second : third;

            case "link" -> new Link(DqlValue.toDisplayString(first),
                    second == null ? null : DqlValue.toDisplayString(second));
            case "elink" -> externalLink(first, second);
            case "embed" -> first instanceof Link link ? link.withEmbed(second == null || DqlValue.truthy(second)) : null;
            case "meta" -> first instanceof Link link ? link.meta() : null;

            case "sort" -> second == null ? sortList(first) : sortBy(first, second);
            case "list", "array" -> new ArrayList<>(arguments);
            case "object" -> objectOf(arguments);
            case "map" -> first == null ? null : mapList(first, second);
            case "filter" -> first == null ? null : filterList(first, second);
            case "reduce" -> first == null || second == null ? null : reduceList(first, second);
            case "minby" -> first == null ? null : extremumBy(first, second, true);
            case "maxby" -> first == null ? null : extremumBy(first, second, false);
            case "reverse" -> reverseList(first);
            case "unique" -> uniqueList(first);
            case "flat" -> first == null ? null : flatten(first, second == null ? 1 : DqlValue.asNumber(second));
            case "first" -> firstOf(first);
            case "last" -> lastOf(first);
            case "any" -> anyOf(arguments);
            case "all" -> allOf(arguments);
            case "none" -> !anyOf(arguments);

            default -> throw new DqlException("Unknown function '" + name + "()'");
        };
    }

    private static Object lengthOf(Object value) {
        if (value == null) {
            return 0.0;
        }
        if (value instanceof List<?> list) {
            return (double) list.size();
        }
        if (value instanceof Map<?, ?> map) {
            return (double) map.size();
        }
        return (double) DqlValue.toDisplayString(value).length();
    }

    private static boolean exactContains(Object haystack, Object needle) {
        for (Object element : DqlValue.asList(haystack)) {
            if (DqlValue.toDisplayString(element).equals(DqlValue.toDisplayString(needle))) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code split(text, pattern[, limit])}: the pattern is a regular expression, and what its
     * groups capture is kept between the parts, as in {@code split("a b", "( )")} giving
     * {@code ["a", " ", "b"]}; with a limit, only that many parts.
     */
    private static Object splitText(Object value, Object separator, Object limit) {
        if (value == null || separator == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(value);
        Matcher matcher;
        try {
            matcher = Pattern.compile(DqlValue.toDisplayString(separator)).matcher(text);
        } catch (PatternSyntaxException e) {
            throw new DqlException("Invalid regular expression: " + e.getDescription());
        }
        List<Object> parts = new ArrayList<>();
        int last = 0;
        while (matcher.find()) {
            if (matcher.end() == matcher.start()) {
                continue;
            }
            parts.add(text.substring(last, matcher.start()));
            for (int group = 1; group <= matcher.groupCount(); group++) {
                parts.add(matcher.group(group) == null ? "" : matcher.group(group));
            }
            last = matcher.end();
        }
        parts.add(text.substring(last));
        Double cap = DqlValue.asNumber(limit);
        if (cap != null && cap >= 0 && cap < parts.size()) {
            return new ArrayList<>(parts.subList(0, cap.intValue()));
        }
        return parts;
    }

    private interface Triple {
        Object apply(Object first, Object second, Object third);
    }

    /** As {@link #vectorize}, for three arguments. */
    private static Object vectorize3(Object first, Object second, Object third, Triple function) {
        List<?> a = first instanceof List<?> l ? l : null;
        List<?> b = second instanceof List<?> l ? l : null;
        List<?> c = third instanceof List<?> l ? l : null;
        if (a == null && b == null && c == null) {
            return function.apply(first, second, third);
        }
        int size = Math.max(a != null ? a.size() : 0, Math.max(b != null ? b.size() : 0, c != null ? c.size() : 0));
        List<Object> results = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            results.add(function.apply(a == null ? first : i < a.size() ? a.get(i) : null,
                    b == null ? second : i < b.size() ? b.get(i) : null,
                    c == null ? third : i < c.size() ? c.get(i) : null));
        }
        return results;
    }

    private static Object substring(Object value, Object start, Object end) {
        Double from = DqlValue.asNumber(start);
        if (value == null || from == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(value);
        int begin = Math.max(0, Math.min(text.length(), from.intValue()));
        Double to = DqlValue.asNumber(end);
        int finish = to == null ? text.length() : Math.max(0, Math.min(text.length(), to.intValue()));
        return begin <= finish ? text.substring(begin, finish) : text.substring(finish, begin);
    }

    private static Object pad(Object value, Object length, Object padding, boolean left) {
        Double width = DqlValue.asNumber(length);
        if (value == null || width == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(value);
        String fill = padding == null ? " " : DqlValue.toDisplayString(padding);
        int missing = width.intValue() - text.length();
        if (missing <= 0 || fill.isEmpty()) {
            return text;
        }
        String extra = fill.repeat(missing / fill.length() + 1).substring(0, missing);
        return left ? extra + text : text + extra;
    }

    /** {@code slice(list, start[, end])}, with negative positions counted from the end. */
    private static Object slice(List<?> list, Object start, Object end) {
        int size = list.size();
        Double from = DqlValue.asNumber(start);
        Double to = DqlValue.asNumber(end);
        int begin = from == null ? 0 : from.intValue() < 0 ? Math.max(0, size + from.intValue()) : Math.min(size, from.intValue());
        int finish = to == null ? size : to.intValue() < 0 ? Math.max(0, size + to.intValue()) : Math.min(size, to.intValue());
        return begin >= finish ? new ArrayList<>() : new ArrayList<>(list.subList(begin, finish));
    }

    private static Object firstValue(Object value) {
        if (value instanceof List<?> list) {
            for (Object element : list) {
                if (element != null) {
                    return element;
                }
            }
        }
        return null;
    }

    /** {@code extract(object, key, …)}: an object with just those keys; over a list, one per element. */
    private Object extract(List<Object> arguments) {
        if (arguments.isEmpty()) {
            return null;
        }
        Object source = arguments.get(0);
        if (source instanceof List<?> list) {
            List<Object> results = new ArrayList<>();
            for (Object element : list) {
                List<Object> each = new ArrayList<>(arguments);
                each.set(0, element);
                results.add(extract(each));
            }
            return results;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Object key : arguments.subList(1, arguments.size())) {
            result.put(DqlValue.toDisplayString(key), accessIndex(source, key));
        }
        return result;
    }

    /** {@code currencyformat(1234.5, "EUR")}: the amount in that currency, in the app's language. */
    private static Object currency(Object amount, Object code) {
        Double number = DqlValue.asNumber(amount);
        if (number == null || code == null) {
            return null;
        }
        try {
            NumberFormat format = NumberFormat.getCurrencyInstance(Locale.getDefault());
            format.setCurrency(Currency.getInstance(DqlValue.toDisplayString(code).trim().toUpperCase(Locale.ROOT)));
            return format.format(number);
        } catch (IllegalArgumentException e) {
            throw new DqlException("Unknown currency '" + DqlValue.toDisplayString(code) + "'");
        }
    }

    private static final Pattern NUMBER_IN_TEXT = Pattern.compile("-?[0-9]+(\\.[0-9]+)?");

    /** {@code number(x)}: a number, or the first number written in a text ({@code "17 years"} is 17). */
    private static Object numberIn(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof CharSequence text) {
            Matcher matcher = NUMBER_IN_TEXT.matcher(text);
            return matcher.find() ? Double.parseDouble(matcher.group()) : null;
        }
        return null;
    }

    /** {@code date(text, format)}: the text read with a date format, or as milliseconds ({@code x}) or seconds ({@code X}). */
    private static Object dateIn(Object value, Object format) {
        if (value == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(value);
        String pattern = DqlValue.toDisplayString(format);
        if ("x".equals(pattern) || "X".equals(pattern)) {
            Matcher matcher = NUMBER_IN_TEXT.matcher(text);
            if (!matcher.find()) {
                return null;
            }
            long millis = (long) (Double.parseDouble(matcher.group()) * ("X".equals(pattern) ? 1000 : 1));
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        }
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
            TemporalAccessor parsed = formatter.parse(text);
            LocalDate date = LocalDate.from(parsed);
            return parsed.isSupported(ChronoField.HOUR_OF_DAY)
                    ? date.atTime(LocalTime.from(parsed)) : date;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final Pattern WIKI_DISPLAY = Pattern.compile("\\[\\[([^\\]|]*?)(?:\\|([^\\]]*?))?\\]\\]");
    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^\\]]*)\\]\\([^)]*\\)");

    /**
     * {@code display(x)}: the text a reader sees. Links show their name (or what follows
     * {@code |}), Markdown marks are dropped, a list is joined with commas and null is empty.
     */
    private static Object display(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object element : list) {
                parts.add(String.valueOf(display(element)));
            }
            return String.join(", ", parts);
        }
        if (value instanceof Link link) {
            if (link.alias() != null) {
                return display(link.alias());
            }
            String name = link.target().substring(link.target().lastIndexOf('/') + 1);
            return name.toLowerCase(Locale.ROOT).endsWith(".md") ? name.substring(0, name.length() - 3) : name;
        }
        if (value instanceof CharSequence text) {
            Matcher wiki = WIKI_DISPLAY.matcher(text);
            StringBuilder out = new StringBuilder();
            while (wiki.find()) {
                wiki.appendReplacement(out, Matcher.quoteReplacement(wiki.group(2) != null ? wiki.group(2) : wiki.group(1)));
            }
            wiki.appendTail(out);
            String plain = MARKDOWN_LINK.matcher(out).replaceAll("$1");
            return plain.replaceAll("(\\*\\*|__|\\*|_|~~|==|`)", "");
        }
        return DqlValue.toDisplayString(value);
    }

    /**
     * {@code hash(seed[, text][, variant])}: the 53-bit cyrb53 hash Dataview gives, so the
     * same seed picks the same note or colour in both apps.
     */
    private static Object hash(Object seed, Object second, Object third) {
        if (seed == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(seed);
        int variant = 0;
        if (second instanceof Number number) {
            variant = number.intValue();
        } else if (second != null) {
            text += DqlValue.toDisplayString(second);
            Double v = DqlValue.asNumber(third);
            variant = v == null ? 0 : v.intValue();
        }
        int h1 = 0xdeadbeef ^ variant;
        int h2 = 0x41c6ce57 ^ variant;
        for (int i = 0; i < text.length(); i++) {
            int ch = text.charAt(i);
            h1 = (h1 ^ ch) * (int) 2654435761L;
            h2 = (h2 ^ ch) * 1597334677;
        }
        h1 = (h1 ^ (h1 >>> 16)) * (int) 2246822507L;
        h1 ^= (h2 ^ (h2 >>> 13)) * (int) 3266489909L;
        h2 = (h2 ^ (h2 >>> 16)) * (int) 2246822507L;
        h2 ^= (h1 ^ (h1 >>> 13)) * (int) 3266489909L;
        return (double) (4294967296L * (2097151L & h2) + (h1 & 0xFFFFFFFFL));
    }

    private static Object joinList(Object value, Object separator) {
        String delimiter = separator == null ? ", " : DqlValue.toDisplayString(separator);
        StringBuilder out = new StringBuilder();
        for (Object element : DqlValue.asList(value)) {
            if (out.length() > 0) {
                out.append(delimiter);
            }
            out.append(DqlValue.toDisplayString(element));
        }
        return out.toString();
    }

    /** Cuts a text longer than {@code length} so that, with {@code suffix} ({@code "..."}), it fits. */
    private static Object truncate(Object value, Object length, Object suffix) {
        if (value == null || length == null) {
            return null;
        }
        String text = DqlValue.toDisplayString(value);
        Double limit = DqlValue.asNumber(length);
        String ellipsis = suffix == null ? "..." : DqlValue.toDisplayString(suffix);
        if (limit == null || text.length() <= limit - ellipsis.length()) {
            return text;
        }
        int cut = (int) Math.max(0, limit - ellipsis.length());
        return text.substring(0, Math.min(cut, text.length())) + ellipsis;
    }

    private interface Pairwise {
        Object apply(Object first, Object second);
    }

    /**
     * Applies a two-argument function to each element when either argument is a list (to
     * pairs of elements when both are), as {@code regexmatch("a+", list("a", "b"))}.
     */
    private static Object vectorize(Object first, Object second, Pairwise function) {
        if (!(first instanceof List<?>) && !(second instanceof List<?>)) {
            return function.apply(first, second);
        }
        List<?> left = first instanceof List<?> l ? l : null;
        List<?> right = second instanceof List<?> r ? r : null;
        int size = Math.max(left != null ? left.size() : 0, right != null ? right.size() : 0);
        List<Object> results = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Object a = left == null ? first : i < left.size() ? left.get(i) : null;
            Object b = right == null ? second : i < right.size() ? right.get(i) : null;
            results.add(function.apply(a, b));
        }
        return results;
    }

    /**
     * {@code regextest(pattern, text)}: whether the pattern occurs in the text.
     * {@code regexmatch(pattern, text)}: whether it matches the whole text, unless the
     * pattern itself says where with {@code ^} or {@code $}. Null on either side is false.
     */
    private static Object regexTest(Object pattern, Object value, boolean fullMatch) {
        if (pattern == null || value == null) {
            return false;
        }
        try {
            String source = DqlValue.toDisplayString(pattern);
            Pattern compiled = Pattern.compile(source);
            String text = DqlValue.toDisplayString(value);
            boolean anchored = source.startsWith("^") || source.endsWith("$");
            return fullMatch && !anchored ? compiled.matcher(text).matches() : compiled.matcher(text).find();
        } catch (PatternSyntaxException e) {
            throw new DqlException("Invalid regular expression: " + e.getDescription());
        }
    }

    private static Object regexReplace(Object value, Object pattern, Object replacement) {
        try {
            return Pattern.compile(DqlValue.toDisplayString(pattern))
                    .matcher(DqlValue.toDisplayString(value))
                    .replaceAll(DqlValue.toDisplayString(replacement));
        } catch (PatternSyntaxException e) {
            throw new DqlException("Invalid regular expression: " + e.getDescription());
        }
    }

    private interface MathOperation {
        double apply(double value);
    }

    private static Object applyMath(Object value, MathOperation operation) {
        Double number = DqlValue.asNumber(value);
        return number == null ? null : operation.apply(number);
    }

    private static Object round(Object value, Object digits) {
        Double number = DqlValue.asNumber(value);
        if (number == null) {
            return null;
        }
        int places = digits == null ? 0 : (int) Math.max(0, DqlValue.asNumber(digits) == null
                ? 0 : DqlValue.asNumber(digits));
        double factor = Math.pow(10, places);
        return Math.round(number * factor) / factor;
    }

    /** Accepts either a single list argument or several scalar arguments. */
    private static List<Object> spread(List<Object> arguments) {
        if (arguments.size() == 1) {
            return DqlValue.asList(arguments.get(0));
        }
        return arguments;
    }

    private static Object extremum(List<Object> arguments, boolean smallest) {
        Object best = null;
        for (Object candidate : spread(arguments)) {
            if (candidate == null) {
                continue;
            }
            if (best == null || (smallest
                    ? DqlValue.compare(candidate, best) < 0
                    : DqlValue.compare(candidate, best) > 0)) {
                best = candidate;
            }
        }
        return best;
    }

    private static Object average(List<Object> arguments) {
        double total = 0;
        int count = 0;
        for (Object element : spread(arguments)) {
            Double number = DqlValue.asNumber(element);
            if (number != null) {
                total += number;
                count++;
            }
        }
        return count == 0 ? null : total / count;
    }

    private static Object formatDate(Object value, Object pattern) {
        Object date = DqlValue.asDate(value);
        if (date == null) {
            return "";
        }
        String format = pattern == null ? "yyyy-MM-dd" : DqlValue.toDisplayString(pattern);
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format);
            return date instanceof LocalDate localDate
                    ? localDate.format(formatter)
                    : ((LocalDateTime) date).format(formatter);
        } catch (RuntimeException e) {
            throw new DqlException("Invalid date format '" + format + "'");
        }
    }

    private static Object stripTime(Object value) {
        Object date = DqlValue.asDate(value);
        if (date instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        return date;
    }

    /** Parses "3 days", "2 weeks", "1 month" and bare numbers into a day count. */
    private static Object nonNull(Object value) {
        List<Object> result = new ArrayList<>();
        for (Object element : DqlValue.asList(value)) {
            if (element != null) {
                result.add(element);
            }
        }
        return result;
    }

    private static Object externalLink(Object url, Object display) {
        String href = DqlValue.toDisplayString(url);
        String label = display == null ? href : DqlValue.toDisplayString(display);
        return new RawHtml("<a href=\"" + Html.escape(href) + "\">" + Html.escape(label) + "</a>");
    }

    private static Object sortList(Object value) {
        List<Object> sorted = new ArrayList<>(DqlValue.asList(value));
        sorted.sort(DqlValue::compare);
        return sorted;
    }

    private static Object reverseList(Object value) {
        List<Object> reversed = new ArrayList<>(DqlValue.asList(value));
        Collections.reverse(reversed);
        return reversed;
    }

    private static Object uniqueList(Object value) {
        return new ArrayList<Object>(new LinkedHashSet<>(DqlValue.asList(value)));
    }

    /** {@code flat(list[, depth])}: nested lists opened {@code depth} levels (one by default). */
    private static Object flatten(Object value, Double depth) {
        List<Object> flat = new ArrayList<>();
        int levels = depth == null ? 1 : depth.intValue();
        for (Object element : DqlValue.asList(value)) {
            if (element instanceof List<?> && levels > 0) {
                flat.addAll(DqlValue.asList(flatten(element, (double) levels - 1)));
            } else {
                flat.add(element);
            }
        }
        return flat;
    }

    private static Object firstOf(Object value) {
        List<Object> list = DqlValue.asList(value);
        return list.isEmpty() ? null : list.get(0);
    }

    private static Object lastOf(Object value) {
        List<Object> list = DqlValue.asList(value);
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    /**
     * {@code any(list)}, {@code any(list, (x) => test)} or {@code any(a, b, …)}: whether one
     * of them is true. {@code all} and {@code none} read their arguments the same way.
     */
    private boolean anyOf(List<Object> arguments) {
        for (Object value : truthTargets(arguments)) {
            if (DqlValue.truthy(value)) {
                return true;
            }
        }
        return false;
    }

    private boolean allOf(List<Object> arguments) {
        for (Object value : truthTargets(arguments)) {
            if (!DqlValue.truthy(value)) {
                return false;
            }
        }
        return true;
    }

    private List<Object> truthTargets(List<Object> arguments) {
        if (arguments.size() == 1) {
            return DqlValue.asList(arguments.get(0));
        }
        if (arguments.size() == 2 && arguments.get(0) instanceof List<?> list
                && arguments.get(1) instanceof Closure test) {
            List<Object> results = new ArrayList<>(list.size());
            for (Object element : list) {
                results.add(apply(test, element));
            }
            return results;
        }
        return arguments;
    }

    private Object sortBy(Object value, Object key) {
        List<Object> sorted = new ArrayList<>(DqlValue.asList(value));
        sorted.sort((a, b) -> DqlValue.compare(apply(key, a), apply(key, b)));
        return sorted;
    }

    private List<Object> mapList(Object value, Object function) {
        List<Object> mapped = new ArrayList<>();
        for (Object element : DqlValue.asList(value)) {
            mapped.add(apply(function, element));
        }
        return mapped;
    }

    private List<Object> filterList(Object value, Object test) {
        List<Object> kept = new ArrayList<>();
        for (Object element : DqlValue.asList(value)) {
            if (DqlValue.truthy(apply(test, element))) {
                kept.add(element);
            }
        }
        return kept;
    }

    /**
     * {@code reduce(list, (acc, x) => …)} folds from the first element, skipping null
     * elements; {@code reduce(list, "+")} folds with that operator ({@code + - * / & |}).
     */
    private Object reduceList(Object value, Object operation) {
        List<Object> list = DqlValue.asList(value);
        if (list.isEmpty()) {
            return null;
        }
        Object result = list.get(0);
        for (int i = 1; i < list.size(); i++) {
            Object element = list.get(i);
            if (operation instanceof Closure closure) {
                if (element != null) {
                    result = apply(closure, Arrays.asList(result, element));
                }
                continue;
            }
            String operator = DqlValue.toDisplayString(operation);
            result = switch (operator) {
                case "+" -> add(result, element);
                case "-" -> subtract(result, element);
                case "*" -> multiply(result, element);
                case "/" -> divide(result, element);
                case "&" -> DqlValue.truthy(result) && DqlValue.truthy(element);
                case "|" -> DqlValue.truthy(result) || DqlValue.truthy(element);
                default -> throw new DqlException("reduce(list, operator) supports '+', '-', '*', '/', '&' and '|'");
            };
        }
        return result;
    }

    /**
     * The element whose key is smallest (or largest); elements whose key is null are
     * skipped, and when every key is null the first element is the answer.
     */
    private Object extremumBy(Object value, Object key, boolean smallest) {
        List<Object> list = DqlValue.asList(value);
        if (list.isEmpty()) {
            return null;
        }
        Object best = null;
        Object bestKey = null;
        for (Object element : list) {
            Object elementKey = apply(key, element);
            if (elementKey == null) {
                continue;
            }
            int order = bestKey == null ? 0 : DqlValue.compare(elementKey, bestKey);
            if (best == null || (smallest ? order < 0 : order > 0)) {
                best = element;
                bestKey = elementKey;
            }
        }
        return best != null ? best : list.get(0);
    }

    /** {@code object("a", 1, "b", 2)}: keys and values in turn. */
    private static Object objectOf(List<Object> arguments) {
        if (arguments.size() % 2 != 0) {
            throw new DqlException("object() needs an even number of arguments: a key, then its value");
        }
        Map<String, Object> object = new LinkedHashMap<>();
        for (int i = 0; i < arguments.size(); i += 2) {
            if (!(arguments.get(i) instanceof CharSequence key)) {
                throw new DqlException("object() keys must be text, as in object(\"a\", 1)");
            }
            object.put(key.toString(), arguments.get(i + 1));
        }
        return object;
    }

    /** {@code date(…)}: a date, a text holding one, or a shorthand such as {@code today} or {@code eom}. */
    private static Object dateOf(Object value) {
        if (value instanceof CharSequence text) {
            LocalDate today = LocalDate.now();
            switch (text.toString().trim().toLowerCase(Locale.ROOT)) {
                case "now" -> {
                    return LocalDateTime.now();
                }
                case "today" -> {
                    return today;
                }
                case "yesterday" -> {
                    return today.minusDays(1);
                }
                case "tomorrow" -> {
                    return today.plusDays(1);
                }
                case "sow", "start-of-week" -> {
                    return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                }
                case "eow", "end-of-week" -> {
                    return today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(LocalTime.MAX);
                }
                case "som", "start-of-month" -> {
                    return today.withDayOfMonth(1);
                }
                case "eom", "end-of-month" -> {
                    return today.with(TemporalAdjusters.lastDayOfMonth()).atTime(LocalTime.MAX);
                }
                case "soy", "start-of-year" -> {
                    return today.withDayOfYear(1);
                }
                case "eoy", "end-of-year" -> {
                    return today.with(TemporalAdjusters.lastDayOfYear()).atTime(LocalTime.MAX);
                }
                default -> {
                    // an ordinary date, below
                }
            }
        }
        return DqlValue.asDate(value);
    }
}
