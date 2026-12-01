package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.plugin.builtin.bases.BasesValues.Duration;
import com.example.jylos.plugin.builtin.bases.BasesValues.Html;
import com.example.jylos.plugin.builtin.bases.BasesValues.Icon;
import com.example.jylos.plugin.builtin.bases.BasesValues.Image;

/**
 * Works out the value of a {@link BasesExpr} for one file of a base (the row), with the
 * base's formulas and the note the base is shown in ({@code this}).
 *
 * <p>Names: {@code file} is the row's file, {@code note} its properties, {@code formula} the
 * base's formulas, {@code this} the note showing the base; any other name is a property of the
 * row ({@code price} is {@code note.price}). Inside {@code filter}, {@code map} and
 * {@code reduce} the names {@code value}, {@code index} and {@code acc} are the element, its
 * position and what has been accumulated; in a summary, {@code values} is every value of the
 * column.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesEvaluator {

    /** What the evaluator needs from the vault: finding files, and the time. */
    interface Vault {

        /** The file a link points at, written in {@code from}; null when there is none. */
        BasesFile resolve(BasesLink link, BasesFile from);

        /** The files with a link to {@code file}. */
        List<BasesFile> backlinks(BasesFile file);

        LocalDateTime now();

        /** Whether dates are written in Spanish ({@code relative()}). */
        boolean spanish();
    }

    private static final Vault NO_VAULT = new Vault() {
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
            return LocalDateTime.now();
        }

        @Override
        public boolean spanish() {
            return false;
        }
    };

    /** {@code formula}: reading a member of it evaluates that formula for the row. */
    private record Formulas() {
    }

    /** {@code this}: the note showing the base. */
    private record This(BasesFile file) {
    }

    private static final Formulas FORMULAS = new Formulas();

    private final Vault vault;
    private final BasesFile row;
    private final BasesFile thisFile;
    private final Map<String, String> formulaSources;
    private final Map<String, BasesExpr> parsedFormulas;
    private final Map<String, Object> formulaValues;
    private final Set<String> computing;
    private final Map<String, Object> locals;

    private BasesEvaluator(Vault vault, BasesFile row, BasesFile thisFile, Map<String, String> formulaSources,
            Map<String, BasesExpr> parsedFormulas, Map<String, Object> formulaValues, Set<String> computing,
            Map<String, Object> locals) {
        this.vault = vault;
        this.row = row;
        this.thisFile = thisFile;
        this.formulaSources = formulaSources;
        this.parsedFormulas = parsedFormulas;
        this.formulaValues = formulaValues;
        this.computing = computing;
        this.locals = locals;
    }

    /** An evaluator with no vault, no row and no formulas: for expressions on their own. */
    static BasesEvaluator standalone() {
        return new BasesEvaluator(NO_VAULT, null, null, Map.of(), new HashMap<>(), new HashMap<>(),
                new HashSet<>(), Map.of());
    }

    /** An evaluator for a base: its formulas (name to source) and the note showing it. */
    static BasesEvaluator forBase(Vault vault, Map<String, String> formulas, BasesFile thisFile) {
        return new BasesEvaluator(vault == null ? NO_VAULT : vault, null, thisFile,
                formulas == null ? Map.of() : formulas, new HashMap<>(), new HashMap<>(), new HashSet<>(),
                Map.of());
    }

    /** The same base, for {@code file} as the row; formulas are worked out afresh for it. */
    BasesEvaluator forRow(BasesFile file) {
        return new BasesEvaluator(vault, file, thisFile, formulaSources, parsedFormulas, new HashMap<>(),
                new HashSet<>(), Map.of());
    }

    /** The same row, with {@code values} (summaries) or other names bound. */
    BasesEvaluator with(Map<String, Object> names) {
        Map<String, Object> bound = new HashMap<>(locals);
        bound.putAll(names);
        return new BasesEvaluator(vault, row, thisFile, formulaSources, parsedFormulas, formulaValues, computing,
                bound);
    }

    BasesFile row() {
        return row;
    }

    /** The value of the formula {@code name} for the row. */
    Object formula(String name) {
        if (formulaValues.containsKey(name)) {
            return formulaValues.get(name);
        }
        String source = formulaSources.get(name);
        if (source == null) {
            return null;
        }
        if (!computing.add(name)) {
            throw new BasesException("formula." + name + " refers to itself");
        }
        try {
            BasesExpr expression = parsedFormulas.computeIfAbsent(name, key -> BasesExpr.parse(source));
            Object value = evaluate(expression);
            formulaValues.put(name, value);
            return value;
        } finally {
            computing.remove(name);
        }
    }

    /**
     * The value of a property as a view names it: {@code file.name}, {@code note.price},
     * {@code formula.ppu}, or a bare property name.
     */
    Object property(String id) {
        if (id == null) {
            return null;
        }
        if (id.startsWith("formula.")) {
            return formula(id.substring("formula.".length()));
        }
        if (id.startsWith("note.")) {
            return row == null ? null : row.property(id.substring("note.".length()));
        }
        if (id.startsWith("file.")) {
            return member(row, id.substring("file.".length()));
        }
        return row == null ? null : row.property(id);
    }

    Object evaluate(BasesExpr expression) {
        return switch (expression) {
            case BasesExpr.Literal literal -> literal.value();
            case BasesExpr.Name name -> name(name.name());
            case BasesExpr.Member member -> member(evaluate(member.target()), member.name());
            case BasesExpr.Index index -> index(evaluate(index.target()), evaluate(index.index()));
            case BasesExpr.Call call -> call(call.name(), call.arguments());
            case BasesExpr.MethodCall call -> method(call);
            case BasesExpr.Unary unary -> unary(unary);
            case BasesExpr.Binary binary -> binary(binary);
            case BasesExpr.ListOf list -> {
                List<Object> values = new ArrayList<>();
                for (BasesExpr element : list.elements()) {
                    values.add(evaluate(element));
                }
                yield values;
            }
            case BasesExpr.Regex regex -> regex;
        };
    }

    boolean test(BasesExpr expression) {
        return BasesValues.truthy(evaluate(expression));
    }

    // ── Names and members ───────────────────────────────────────────────────

    private Object name(String name) {
        if (locals.containsKey(name)) {
            return locals.get(name);
        }
        return switch (name) {
            case "file" -> row;
            case "note" -> row == null ? Map.of() : row.properties();
            case "formula" -> FORMULAS;
            case "this" -> thisFile == null ? null : new This(thisFile);
            default -> row == null ? null : row.property(name);
        };
    }

    private Object member(Object target, String name) {
        if (target == null) {
            return null;
        }
        if (target instanceof Formulas) {
            return formula(name);
        }
        if (target instanceof This self) {
            return switch (name) {
                case "file" -> self.file();
                case "note" -> self.file().properties();
                default -> self.file().property(name);
            };
        }
        if (target instanceof BasesFile file) {
            return fileField(file, name);
        }
        if (target instanceof Map<?, ?> map) {
            if (map.containsKey(name)) {
                return map.get(name);
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (String.valueOf(entry.getKey()).equalsIgnoreCase(name)) {
                    return entry.getValue();
                }
            }
            return null;
        }
        if (target instanceof List<?> list) {
            return name.equals("length") ? (Object) (double) list.size() : null;
        }
        if (target instanceof String text) {
            if (name.equals("length")) {
                return (double) text.codePointCount(0, text.length());
            }
            LocalDateTime date = BasesValues.parseDate(text);
            return date == null ? null : dateField(date, name);
        }
        if (target instanceof LocalDateTime date) {
            return dateField(date, name);
        }
        return null;
    }

    private Object fileField(BasesFile file, String name) {
        return switch (name) {
            case "name" -> file.name();
            case "basename" -> file.basename();
            case "path" -> file.path();
            case "folder" -> file.folder();
            case "ext" -> file.ext();
            case "size" -> file.size() < 0 ? null : (Object) (double) file.size();
            case "properties" -> file.properties();
            case "tags" -> {
                List<Object> tags = new ArrayList<>();
                for (String tag : file.tags()) {
                    tags.add("#" + tag);
                }
                yield tags;
            }
            case "links" -> new ArrayList<Object>(file.links());
            case "embeds" -> new ArrayList<>();
            case "backlinks" -> {
                List<Object> links = new ArrayList<>();
                for (BasesFile source : vault.backlinks(file)) {
                    links.add(new BasesLink(source.path(), source.basename(), false));
                }
                yield links;
            }
            case "ctime" -> file.ctime();
            case "mtime" -> file.mtime();
            case "file" -> file;
            default -> null;
        };
    }

    private static Object dateField(LocalDateTime date, String name) {
        return switch (name) {
            case "year" -> (double) date.getYear();
            case "month" -> (double) date.getMonthValue();
            case "day" -> (double) date.getDayOfMonth();
            case "hour" -> (double) date.getHour();
            case "minute" -> (double) date.getMinute();
            case "second" -> (double) date.getSecond();
            case "millisecond" -> (double) (date.getNano() / 1_000_000);
            default -> null;
        };
    }

    private static Object index(Object target, Object index) {
        if (target instanceof List<?> list && index instanceof Double number) {
            int i = number.intValue();
            if (i < 0) {
                i += list.size();
            }
            return i >= 0 && i < list.size() ? list.get(i) : null;
        }
        if (target instanceof Map<?, ?> map && index != null) {
            return map.get(BasesValues.text(index));
        }
        if (target instanceof String text && index instanceof Double number) {
            int i = number.intValue();
            return i >= 0 && i < text.length() ? String.valueOf(text.charAt(i)) : null;
        }
        return null;
    }

    // ── Operators ───────────────────────────────────────────────────────────

    private Object unary(BasesExpr.Unary unary) {
        Object value = evaluate(unary.operand());
        if (unary.operator().equals("!")) {
            return !BasesValues.truthy(value);
        }
        if (value instanceof Duration duration) {
            return duration.times(-1);
        }
        Double number = BasesValues.asNumber(value);
        return number == null ? null : -number;
    }

    private Object binary(BasesExpr.Binary binary) {
        String operator = binary.operator();
        if (operator.equals("&&")) {
            return test(binary.left()) && test(binary.right());
        }
        if (operator.equals("||")) {
            return test(binary.left()) || test(binary.right());
        }
        Object left = evaluate(binary.left());
        Object right = evaluate(binary.right());
        return switch (operator) {
            case "==" -> BasesValues.equal(left, right);
            case "!=" -> !BasesValues.equal(left, right);
            case "<" -> ordered(left, right, order -> order < 0);
            case ">" -> ordered(left, right, order -> order > 0);
            case "<=" -> ordered(left, right, order -> order <= 0);
            case ">=" -> ordered(left, right, order -> order >= 0);
            case "+" -> plus(left, right);
            case "-" -> minus(left, right);
            default -> arithmetic(operator, left, right);
        };
    }

    private static boolean ordered(Object left, Object right, IntPredicate holds) {
        Integer order = BasesValues.compare(left, right);
        return order != null && holds.test(order);
    }

    private static Object plus(Object left, Object right) {
        if (left instanceof LocalDateTime date) {
            Duration duration = durationOf(right);
            if (duration != null) {
                return duration.addTo(date, 1);
            }
        }
        if (left instanceof Duration duration) {
            if (right instanceof LocalDateTime date) {
                return duration.addTo(date, 1);
            }
            Duration other = durationOf(right);
            if (other != null) {
                return duration.plus(other, 1);
            }
        }
        if (left instanceof String || right instanceof String) {
            return BasesValues.text(left) + BasesValues.text(right);
        }
        if (left instanceof List<?> a && right instanceof List<?> b) {
            List<Object> joined = new ArrayList<>(a);
            joined.addAll(b);
            return joined;
        }
        Double a = BasesValues.asNumber(left);
        Double b = BasesValues.asNumber(right);
        if (a != null && b != null) {
            return a + b;
        }
        if (left == null && right == null) {
            return null;
        }
        return BasesValues.text(left) + BasesValues.text(right);
    }

    private static Object minus(Object left, Object right) {
        if (left instanceof LocalDateTime date) {
            LocalDateTime other = BasesValues.asDate(right);
            if (other != null && !(right instanceof String && durationOf(right) != null)) {
                return Duration.between(other, date);
            }
            Duration duration = durationOf(right);
            if (duration != null) {
                return duration.addTo(date, -1);
            }
            return null;
        }
        if (left instanceof Duration duration) {
            Duration other = durationOf(right);
            return other == null ? null : duration.plus(other, -1);
        }
        Double a = BasesValues.asNumber(left);
        Double b = BasesValues.asNumber(right);
        return a != null && b != null ? a - b : null;
    }

    private static Object arithmetic(String operator, Object left, Object right) {
        if (left instanceof Duration duration) {
            Double factor = BasesValues.asNumber(right);
            if (factor == null) {
                return null;
            }
            return switch (operator) {
                case "*" -> duration.times(factor);
                case "/" -> duration.times(1 / factor);
                default -> null;
            };
        }
        Double a = BasesValues.asNumber(left);
        Double b = BasesValues.asNumber(right);
        if (a == null || b == null) {
            return null;
        }
        return switch (operator) {
            case "*" -> a * b;
            case "/" -> a / b;
            case "%" -> a % b;
            default -> throw new BasesException("unknown operator " + operator);
        };
    }

    private static Duration durationOf(Object value) {
        if (value instanceof Duration duration) {
            return duration;
        }
        if (value instanceof String text) {
            return Duration.parse(text);
        }
        return null;
    }

    // ── Global functions ────────────────────────────────────────────────────

    private Object call(String name, List<BasesExpr> arguments) {
        if (name.equals("if")) {
            arity(name, arguments, 2, 3);
            if (test(arguments.get(0))) {
                return evaluate(arguments.get(1));
            }
            return arguments.size() > 2 ? evaluate(arguments.get(2)) : null;
        }
        List<Object> values = new ArrayList<>();
        for (BasesExpr argument : arguments) {
            values.add(evaluate(argument));
        }
        Object first = values.isEmpty() ? null : values.get(0);
        switch (name) {
            case "escapeHTML" -> {
                return escapeHtml(BasesValues.text(first));
            }
            case "date" -> {
                arity(name, arguments, 1, 1);
                if (first instanceof LocalDateTime) {
                    return first;
                }
                return BasesValues.parseDate(BasesValues.text(first));
            }
            case "duration" -> {
                arity(name, arguments, 1, 1);
                return first instanceof Duration ? first : Duration.parse(BasesValues.text(first));
            }
            case "file" -> {
                arity(name, arguments, 1, 1);
                if (first instanceof BasesFile) {
                    return first;
                }
                BasesLink link = first instanceof BasesLink l ? l : BasesLink.of(BasesValues.text(first), null);
                return vault.resolve(link, row);
            }
            case "html" -> {
                return new Html(BasesValues.text(first));
            }
            case "image" -> {
                if (first instanceof BasesFile file) {
                    return new Image(file.path());
                }
                if (first instanceof BasesLink link) {
                    return new Image(link.target());
                }
                return first == null ? null : new Image(BasesValues.text(first));
            }
            case "icon" -> {
                return first == null ? null : new Icon(BasesValues.text(first));
            }
            case "link" -> {
                arity(name, arguments, 1, 2);
                String display = values.size() > 1 && values.get(1) != null ? BasesValues.text(values.get(1)) : null;
                if (first instanceof BasesFile file) {
                    return new BasesLink(file.path(), display != null ? display : file.basename(), false);
                }
                if (first instanceof BasesLink link) {
                    return new BasesLink(link.target(), display != null ? display : link.display(), link.url());
                }
                return first == null ? null : BasesLink.of(BasesValues.text(first), display);
            }
            case "list" -> {
                arity(name, arguments, 1, 1);
                if (first instanceof List<?>) {
                    return first;
                }
                List<Object> list = new ArrayList<>();
                list.add(first);
                return list;
            }
            case "max", "min" -> {
                Object best = null;
                for (Object value : values) {
                    Object candidate = value instanceof List<?> ? null : value;
                    if (candidate == null) {
                        continue;
                    }
                    Integer order = best == null ? null : BasesValues.compare(candidate, best);
                    if (best == null || (order != null && (name.equals("max") ? order > 0 : order < 0))) {
                        best = candidate;
                    }
                }
                return best;
            }
            case "now" -> {
                return vault.now();
            }
            case "today" -> {
                return vault.now().toLocalDate().atStartOfDay();
            }
            case "number" -> {
                arity(name, arguments, 1, 1);
                if (first instanceof LocalDateTime date) {
                    return (double) date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                }
                if (first instanceof Duration duration) {
                    return duration.approximateMillis();
                }
                Double number = BasesValues.asNumber(first);
                if (number == null && first != null) {
                    throw new BasesException("'" + BasesValues.text(first) + "' is not a number");
                }
                return number;
            }
            case "random" -> {
                return ThreadLocalRandom.current().nextDouble();
            }
            default -> throw new BasesException("unknown function " + name + "()");
        }
    }

    private static void arity(String name, List<?> arguments, int min, int max) {
        if (arguments.size() < min || arguments.size() > max) {
            throw new BasesException(name + "() takes " + (min == max ? min : min + "–" + max)
                    + " arguments, not " + arguments.size());
        }
    }

    static String escapeHtml(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    // ── Methods ─────────────────────────────────────────────────────────────

    private Object method(BasesExpr.MethodCall call) {
        Object target = evaluate(call.target());
        String name = call.name();
        List<BasesExpr> arguments = call.arguments();

        if (target instanceof List<?> list) {
            switch (name) {
                case "filter" -> {
                    arity(name, arguments, 1, 1);
                    List<Object> kept = new ArrayList<>();
                    for (int i = 0; i < list.size(); i++) {
                        if (element(list.get(i), i, null).test(arguments.get(0))) {
                            kept.add(list.get(i));
                        }
                    }
                    return kept;
                }
                case "map" -> {
                    arity(name, arguments, 1, 1);
                    List<Object> mapped = new ArrayList<>();
                    for (int i = 0; i < list.size(); i++) {
                        mapped.add(element(list.get(i), i, null).evaluate(arguments.get(0)));
                    }
                    return mapped;
                }
                case "reduce" -> {
                    arity(name, arguments, 2, 2);
                    Object acc = evaluate(arguments.get(1));
                    for (int i = 0; i < list.size(); i++) {
                        acc = element(list.get(i), i, acc).evaluate(arguments.get(0));
                    }
                    return acc;
                }
                default -> {
                    // Evaluated arguments below.
                }
            }
        }

        List<Object> values = new ArrayList<>();
        for (BasesExpr argument : arguments) {
            values.add(evaluate(argument));
        }
        Object first = values.isEmpty() ? null : values.get(0);

        switch (name) {
            case "isTruthy" -> {
                return BasesValues.truthy(target);
            }
            case "isType" -> {
                String type = BasesValues.text(first);
                String own = BasesValues.typeOf(target);
                return own.equalsIgnoreCase(type) || (own.equals("url") && type.equalsIgnoreCase("string"));
            }
            case "toString" -> {
                return BasesValues.text(target);
            }
            case "isEmpty" -> {
                return BasesValues.isEmpty(target);
            }
            default -> {
                // Per type below.
            }
        }

        if (target == null) {
            return null;
        }
        if (target instanceof BasesLink link && link.url()) {
            target = link.target();
        }
        if (target instanceof String text) {
            LocalDateTime date = BasesValues.parseDate(text);
            if (date != null && isDateMethod(name)) {
                return dateMethod(date, name, values);
            }
            return stringMethod(text, name, values);
        }
        if (target instanceof Double number) {
            return numberMethod(number, name, values);
        }
        if (target instanceof LocalDateTime date) {
            return dateMethod(date, name, values);
        }
        if (target instanceof List<?> list) {
            return listMethod(list, name, values);
        }
        if (target instanceof BasesFile file) {
            return fileMethod(file, name, values);
        }
        if (target instanceof BasesLink link) {
            switch (name) {
                case "asFile" -> {
                    return vault.resolve(link, row);
                }
                case "linksTo" -> {
                    BasesFile from = vault.resolve(link, row);
                    return from != null && first != null && fileMethod(from, "hasLink", values) instanceof Boolean b && b;
                }
                default -> throw unknown(name, target);
            }
        }
        if (target instanceof Map<?, ?> map) {
            switch (name) {
                case "keys" -> {
                    List<Object> keys = new ArrayList<>();
                    for (Object key : map.keySet()) {
                        keys.add(String.valueOf(key));
                    }
                    return keys;
                }
                case "values" -> {
                    return new ArrayList<Object>(map.values());
                }
                default -> throw unknown(name, target);
            }
        }
        if (target instanceof BasesExpr.Regex regex) {
            if (name.equals("matches")) {
                return regex.pattern().matcher(BasesValues.text(first)).find();
            }
            throw unknown(name, target);
        }
        throw unknown(name, target);
    }

    /** An evaluator for one element of a list: {@code value}, {@code index}, {@code acc}. */
    private BasesEvaluator element(Object value, int index, Object acc) {
        Map<String, Object> names = new HashMap<>();
        names.put("value", value);
        names.put("index", (double) index);
        names.put("acc", acc);
        return with(names);
    }

    private static BasesException unknown(String name, Object target) {
        return new BasesException("unknown function " + name + "() for a " + BasesValues.typeOf(target));
    }

    private static boolean isDateMethod(String name) {
        return name.equals("format") || name.equals("date") || name.equals("time") || name.equals("relative");
    }

    private Object stringMethod(String text, String name, List<Object> args) {
        Object first = args.isEmpty() ? null : args.get(0);
        switch (name) {
            case "contains" -> {
                return text.contains(BasesValues.text(first));
            }
            case "containsAll" -> {
                for (Object arg : args) {
                    if (!text.contains(BasesValues.text(arg))) {
                        return false;
                    }
                }
                return true;
            }
            case "containsAny" -> {
                for (Object arg : args) {
                    if (text.contains(BasesValues.text(arg))) {
                        return true;
                    }
                }
                return false;
            }
            case "startsWith" -> {
                return text.startsWith(BasesValues.text(first));
            }
            case "endsWith" -> {
                return text.endsWith(BasesValues.text(first));
            }
            case "lower" -> {
                return text.toLowerCase(Locale.ROOT);
            }
            case "upper" -> {
                return text.toUpperCase(Locale.ROOT);
            }
            case "title" -> {
                return title(text);
            }
            case "trim" -> {
                return text.strip();
            }
            case "reverse" -> {
                return new StringBuilder(text).reverse().toString();
            }
            case "repeat" -> {
                Double count = BasesValues.asNumber(first);
                return text.repeat(count == null ? 0 : Math.max(0, count.intValue()));
            }
            case "slice" -> {
                int[] range = slice(text.length(), args);
                return text.substring(range[0], range[1]);
            }
            case "replace" -> {
                String replacement = args.size() > 1 ? BasesValues.text(args.get(1)) : "";
                if (first instanceof BasesExpr.Regex regex) {
                    Matcher matcher = regex.pattern().matcher(text);
                    String javaReplacement = jsReplacement(replacement);
                    return regex.global() ? matcher.replaceAll(javaReplacement) : matcher.replaceFirst(javaReplacement);
                }
                String pattern = BasesValues.text(first);
                return pattern.isEmpty() ? text : text.replace(pattern, replacement);
            }
            case "split" -> {
                List<Object> parts = new ArrayList<>();
                if (first instanceof BasesExpr.Regex regex) {
                    for (String part : regex.pattern().split(text, -1)) {
                        parts.add(part);
                    }
                } else {
                    String separator = BasesValues.text(first);
                    if (separator.isEmpty()) {
                        text.codePoints().forEach(c -> parts.add(new String(Character.toChars(c))));
                    } else {
                        for (String part : text.split(Pattern.quote(separator), -1)) {
                            parts.add(part);
                        }
                    }
                }
                Double limit = args.size() > 1 ? BasesValues.asNumber(args.get(1)) : null;
                if (limit != null && limit >= 0 && limit < parts.size()) {
                    return new ArrayList<>(parts.subList(0, limit.intValue()));
                }
                return parts;
            }
            default -> throw unknown(name, text);
        }
    }

    /** JavaScript's {@code $1} and {@code $&} in a replacement, as Java writes them. */
    private static String jsReplacement(String replacement) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < replacement.length(); i++) {
            char c = replacement.charAt(i);
            if (c == '$' && i + 1 < replacement.length()) {
                char next = replacement.charAt(i + 1);
                if (Character.isDigit(next)) {
                    out.append('$').append(next);
                    i++;
                    continue;
                }
                if (next == '&') {
                    out.append("$0");
                    i++;
                    continue;
                }
                if (next == '$') {
                    out.append("\\$");
                    i++;
                    continue;
                }
            }
            if (c == '\\' || c == '$') {
                out.append('\\');
            }
            out.append(c);
        }
        return out.toString();
    }

    private static String title(String text) {
        StringBuilder out = new StringBuilder(text.length());
        boolean start = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out.append(start ? Character.toUpperCase(c) : c);
            start = Character.isWhitespace(c);
        }
        return out.toString();
    }

    /** JavaScript's {@code slice(start, end)} bounds for a sequence of {@code length}. */
    private static int[] slice(int length, List<Object> args) {
        Double start = args.isEmpty() ? null : BasesValues.asNumber(args.get(0));
        Double end = args.size() > 1 ? BasesValues.asNumber(args.get(1)) : null;
        int from = start == null ? 0 : start.intValue();
        int to = end == null ? length : end.intValue();
        from = from < 0 ? Math.max(0, length + from) : Math.min(from, length);
        to = to < 0 ? Math.max(0, length + to) : Math.min(to, length);
        return new int[] {from, Math.max(from, to)};
    }

    private static Object numberMethod(double number, String name, List<Object> args) {
        Double first = args.isEmpty() ? null : BasesValues.asNumber(args.get(0));
        return switch (name) {
            case "abs" -> Math.abs(number);
            case "ceil" -> Math.ceil(number);
            case "floor" -> Math.floor(number);
            case "round" -> BasesValues.round(number, first == null ? 0 : first.intValue());
            case "toFixed" -> BasesValues.toFixed(number, first == null ? 0 : first.intValue());
            default -> throw unknown(name, number);
        };
    }

    private Object dateMethod(LocalDateTime date, String name, List<Object> args) {
        switch (name) {
            case "date" -> {
                return date.toLocalDate().atStartOfDay();
            }
            case "format" -> {
                return BasesValues.formatDate(date, args.isEmpty() ? "YYYY-MM-DD" : BasesValues.text(args.get(0)));
            }
            case "time" -> {
                return date.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            }
            case "relative" -> {
                return BasesValues.relative(date, vault.now(), vault.spanish());
            }
            default -> throw unknown(name, date);
        }
    }

    private static Object listMethod(List<?> list, String name, List<Object> args) {
        Object first = args.isEmpty() ? null : args.get(0);
        switch (name) {
            case "contains" -> {
                return containsValue(list, first);
            }
            case "containsAll" -> {
                for (Object arg : args) {
                    if (!containsValue(list, arg)) {
                        return false;
                    }
                }
                return true;
            }
            case "containsAny" -> {
                for (Object arg : args) {
                    if (containsValue(list, arg)) {
                        return true;
                    }
                }
                return false;
            }
            case "flat" -> {
                List<Object> flat = new ArrayList<>();
                for (Object element : list) {
                    if (element instanceof List<?> inner) {
                        flat.addAll(inner);
                    } else {
                        flat.add(element);
                    }
                }
                return flat;
            }
            case "join" -> {
                List<String> parts = new ArrayList<>();
                for (Object element : list) {
                    parts.add(BasesValues.text(element));
                }
                return String.join(first == null ? "," : BasesValues.text(first), parts);
            }
            case "reverse" -> {
                List<Object> reversed = new ArrayList<>(list);
                Collections.reverse(reversed);
                return reversed;
            }
            case "slice" -> {
                int[] range = slice(list.size(), args);
                return new ArrayList<Object>(list.subList(range[0], range[1]));
            }
            case "sort" -> {
                List<Object> sorted = new ArrayList<>(list);
                sorted.sort(BasesValues::sortOrder);
                return sorted;
            }
            case "unique" -> {
                List<Object> unique = new ArrayList<>();
                for (Object element : list) {
                    if (!containsValue(unique, element)) {
                        unique.add(element);
                    }
                }
                return unique;
            }
            case "sum", "mean", "average", "median" -> {
                List<Double> numbers = numbers(list);
                return switch (name) {
                    case "sum" -> numbers.stream().mapToDouble(Double::doubleValue).sum();
                    case "median" -> BasesSummaries.median(numbers);
                    default -> numbers.isEmpty() ? null
                            : numbers.stream().mapToDouble(Double::doubleValue).average().orElse(0);
                };
            }
            case "min", "max" -> {
                Object best = null;
                for (Object element : list) {
                    if (element == null) {
                        continue;
                    }
                    Integer order = best == null ? null : BasesValues.compare(element, best);
                    if (best == null || (order != null && (name.equals("max") ? order > 0 : order < 0))) {
                        best = element;
                    }
                }
                return best;
            }
            default -> throw unknown(name, list);
        }
    }

    private static List<Double> numbers(List<?> list) {
        List<Double> numbers = new ArrayList<>();
        for (Object element : list) {
            if (element instanceof Double number) {
                numbers.add(number);
            }
        }
        return numbers;
    }

    private static boolean containsValue(List<?> list, Object value) {
        for (Object element : list) {
            if (BasesValues.equal(element, value)) {
                return true;
            }
        }
        return false;
    }

    private Object fileMethod(BasesFile file, String name, List<Object> args) {
        Object first = args.isEmpty() ? null : args.get(0);
        switch (name) {
            case "asLink" -> {
                String display = first == null ? file.basename() : BasesValues.text(first);
                return new BasesLink(file.path(), display, false);
            }
            case "hasLink" -> {
                if (first == null) {
                    return false;
                }
                for (BasesLink link : file.links()) {
                    if (first instanceof BasesFile other) {
                        BasesFile resolved = vault.resolve(link, file);
                        if (resolved != null ? resolved.path().equals(other.path()) : other.isNamed(link.target())) {
                            return true;
                        }
                    } else if (link.sameTarget(first)) {
                        return true;
                    }
                }
                return false;
            }
            case "hasProperty" -> {
                return file.hasProperty(BasesValues.text(first));
            }
            case "hasTag" -> {
                for (Object arg : args) {
                    if (file.hasTag(BasesValues.text(arg))) {
                        return true;
                    }
                }
                return false;
            }
            case "inFolder" -> {
                return file.inFolder(BasesValues.text(first));
            }
            default -> throw unknown(name, file);
        }
    }
}
