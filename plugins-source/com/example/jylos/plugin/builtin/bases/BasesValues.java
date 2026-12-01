package com.example.jylos.plugin.builtin.bases;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The values of the Bases language and what can be done with any of them: truthiness,
 * equality, order, their text, their type's name.
 *
 * <p>A value is {@code null}, a {@code Boolean}, a {@code Double}, a {@code String}, a
 * {@code List<Object>}, a {@code Map<String, Object>} (an object), a {@code LocalDateTime} (a
 * date; a date without time is at midnight), or one of the records here: {@link Duration},
 * {@link BasesLink}, {@link BasesFile}, {@link BasesExpr.Regex}, {@link Html}, {@link Image} and
 * {@link Icon}.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesValues {

    private BasesValues() {
    }

    /** A length of time: calendar months (a year is twelve) plus a fixed number of milliseconds. */
    record Duration(long months, long millis) {

        private static final long DAY = 86_400_000L;

        private static final Pattern PART = Pattern.compile(
                "([+-]?\\d+(?:\\.\\d+)?)\\s*(years|year|y|months|month|M|weeks|week|w|days|day|d"
                        + "|hours|hour|h|minutes|minute|m|seconds|second|s|milliseconds|millisecond|ms)\\b");

        /** {@code "1M"}, {@code "7d"}, {@code "1 hour"}, {@code "2y 3d"}; null when it is not one. */
        static Duration parse(String text) {
            if (text == null || text.isBlank()) {
                return null;
            }
            Matcher part = PART.matcher(text.trim());
            long months = 0;
            double millis = 0;
            int end = 0;
            boolean any = false;
            while (part.find()) {
                if (!text.trim().substring(end, part.start()).isBlank()) {
                    return null;
                }
                any = true;
                end = part.end();
                double amount = Double.parseDouble(part.group(1));
                switch (part.group(2)) {
                    case "years", "year", "y" -> months += Math.round(amount * 12);
                    case "months", "month", "M" -> months += Math.round(amount);
                    case "weeks", "week", "w" -> millis += amount * 7 * DAY;
                    case "days", "day", "d" -> millis += amount * DAY;
                    case "hours", "hour", "h" -> millis += amount * 3_600_000L;
                    case "minutes", "minute", "m" -> millis += amount * 60_000L;
                    case "seconds", "second", "s" -> millis += amount * 1000L;
                    default -> millis += amount;
                }
            }
            if (!any || !text.trim().substring(end).isBlank()) {
                return null;
            }
            return new Duration(months, Math.round(millis));
        }

        /** The time between two dates. */
        static Duration between(LocalDateTime from, LocalDateTime to) {
            return new Duration(0, ChronoUnit.MILLIS.between(from, to));
        }

        LocalDateTime addTo(LocalDateTime date, int sign) {
            return date.plusMonths(sign * months).plus(sign * millis, ChronoUnit.MILLIS);
        }

        /** Approximate length in milliseconds, a month taken as 30 days, to compare and order. */
        double approximateMillis() {
            return months * 30.0 * DAY + millis;
        }

        Duration times(double factor) {
            return new Duration(Math.round(months * factor), Math.round(millis * factor));
        }

        Duration plus(Duration other, int sign) {
            return new Duration(months + sign * other.months, millis + sign * other.millis);
        }

        @Override
        public String toString() {
            List<String> parts = new ArrayList<>();
            long years = months / 12;
            long restMonths = months % 12;
            unit(parts, years, "year");
            unit(parts, restMonths, "month");
            long rest = Math.abs(millis);
            String sign = millis < 0 && months == 0 ? "-" : "";
            unit(parts, rest / DAY, "day");
            rest %= DAY;
            unit(parts, rest / 3_600_000L, "hour");
            rest %= 3_600_000L;
            unit(parts, rest / 60_000L, "minute");
            rest %= 60_000L;
            unit(parts, rest / 1000L, "second");
            if (parts.isEmpty()) {
                return "0 seconds";
            }
            return sign + String.join(", ", parts);
        }

        private static void unit(List<String> parts, long amount, String name) {
            if (amount != 0) {
                parts.add(amount + " " + name + (Math.abs(amount) == 1 ? "" : "s"));
            }
        }
    }

    /** HTML a formula built with {@code html()}: drawn as it is. */
    record Html(String html) {
        @Override
        public String toString() {
            return html;
        }
    }

    /** An image a formula asked for with {@code image()}: a vault path or a URL. */
    record Image(String source) {
        @Override
        public String toString() {
            return source;
        }
    }

    /** An icon a formula asked for with {@code icon()}, by name. */
    record Icon(String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    // ── Conversions ─────────────────────────────────────────────────────────

    /**
     * What a value read from a note's properties is in the language: whole numbers and
     * decimals become numbers, dates become dates, a {@code [[link]]} becomes a link, lists
     * and maps are converted through.
     */
    static Object fromProperty(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            return number.doubleValue();
        }
        if (raw instanceof Boolean || raw instanceof Double) {
            return raw;
        }
        if (raw instanceof Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.of("UTC"));
        }
        if (raw instanceof LocalDate date) {
            return date.atStartOfDay();
        }
        if (raw instanceof LocalDateTime) {
            return raw;
        }
        if (raw instanceof ZonedDateTime date) {
            return date.toLocalDateTime();
        }
        if (raw instanceof OffsetDateTime date) {
            return date.toLocalDateTime();
        }
        if (raw instanceof Collection<?> collection) {
            List<Object> list = new ArrayList<>();
            for (Object element : collection) {
                list.add(fromProperty(element));
            }
            return list;
        }
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> object = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                object.put(String.valueOf(entry.getKey()), fromProperty(entry.getValue()));
            }
            return object;
        }
        String text = raw.toString();
        BasesLink link = BasesLink.parseWiki(text);
        if (link != null) {
            return link;
        }
        LocalDateTime date = parseDate(text);
        return date != null ? date : text;
    }

    private static final Pattern DATE = Pattern.compile(
            "(\\d{4})-(\\d{2})-(\\d{2})(?:[T ](\\d{1,2}):(\\d{2})(?::(\\d{2})(?:\\.(\\d{1,3})\\d*)?)?)?(Z|[+-]\\d{2}:?\\d{2})?");

    /** {@code YYYY-MM-DD}, with an optional time ({@code HH:mm}, {@code HH:mm:ss}); else null. */
    static LocalDateTime parseDate(String text) {
        if (text == null) {
            return null;
        }
        Matcher match = DATE.matcher(text.trim());
        if (!match.matches()) {
            return null;
        }
        try {
            LocalDate day = LocalDate.of(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
                    Integer.parseInt(match.group(3)));
            if (match.group(4) == null) {
                return day.atStartOfDay();
            }
            int millis = match.group(7) == null ? 0
                    : Integer.parseInt((match.group(7) + "00").substring(0, 3));
            LocalDateTime local = day.atTime(LocalTime.of(Integer.parseInt(match.group(4)),
                    Integer.parseInt(match.group(5)), match.group(6) == null ? 0 : Integer.parseInt(match.group(6)),
                    millis * 1_000_000));
            if (match.group(8) == null) {
                return local;
            }
            // A time with its zone (the app keeps file dates in UTC) is shown in the reader's own.
            String zone = match.group(8);
            ZoneOffset offset = zone.equals("Z") ? ZoneOffset.UTC
                    : ZoneOffset.of(zone.length() == 5 ? zone.substring(0, 3) + ":" + zone.substring(3) : zone);
            return local.atOffset(offset).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The value as a date, when it is one or a text that reads as one; else null. */
    static LocalDateTime asDate(Object value) {
        if (value instanceof LocalDateTime date) {
            return date;
        }
        if (value instanceof String text) {
            return parseDate(text);
        }
        return null;
    }

    /** The value as a number, when it is one (or a boolean, or a numeric text); else null. */
    static Double asNumber(Object value) {
        if (value instanceof Double number) {
            return number;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof Boolean bool) {
            return bool ? 1.0 : 0.0;
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.valueOf(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    // ── Any value ───────────────────────────────────────────────────────────

    static boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Double number) {
            return number != 0 && !number.isNaN();
        }
        if (value instanceof String text) {
            return !text.isEmpty();
        }
        if (value instanceof List<?> list) {
            return !list.isEmpty();
        }
        if (value instanceof Map<?, ?> map) {
            return !map.isEmpty();
        }
        return true;
    }

    /** Empty as {@code isEmpty()} and the Empty and Filled summaries read it. */
    static boolean isEmpty(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String text) {
            return text.isEmpty();
        }
        if (value instanceof List<?> list) {
            return list.isEmpty();
        }
        if (value instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }

    static String typeOf(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean) {
            return "boolean";
        }
        if (value instanceof Double || value instanceof Number) {
            return "number";
        }
        if (value instanceof String) {
            return "string";
        }
        if (value instanceof List<?>) {
            return "list";
        }
        if (value instanceof Map<?, ?>) {
            return "object";
        }
        if (value instanceof LocalDateTime) {
            return "date";
        }
        if (value instanceof Duration) {
            return "duration";
        }
        if (value instanceof BasesLink link) {
            return link.url() ? "url" : "link";
        }
        if (value instanceof BasesFile) {
            return "file";
        }
        if (value instanceof BasesExpr.Regex) {
            return "regexp";
        }
        if (value instanceof Html) {
            return "html";
        }
        if (value instanceof Image) {
            return "image";
        }
        if (value instanceof Icon) {
            return "icon";
        }
        return "unknown";
    }

    /** Equality of {@code ==}: numbers by value, a link and the file or path it names. */
    static boolean equal(Object left, Object right) {
        if (left == null || right == null) {
            return left == right;
        }
        if (left instanceof Double || right instanceof Double) {
            Double a = left instanceof String ? null : asNumber(left);
            Double b = right instanceof String ? null : asNumber(right);
            if (a != null && b != null) {
                return a.doubleValue() == b.doubleValue();
            }
            return false;
        }
        if (left instanceof LocalDateTime || right instanceof LocalDateTime) {
            LocalDateTime a = asDate(left);
            LocalDateTime b = asDate(right);
            return a != null && a.equals(b);
        }
        if (left instanceof BasesLink link) {
            return link.sameTarget(right);
        }
        if (right instanceof BasesLink link) {
            return link.sameTarget(left);
        }
        if (left instanceof BasesFile file && right instanceof BasesFile other) {
            return file.path().equals(other.path());
        }
        if (left instanceof List<?> a && right instanceof List<?> b) {
            if (a.size() != b.size()) {
                return false;
            }
            for (int i = 0; i < a.size(); i++) {
                if (!equal(a.get(i), b.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (left instanceof Duration a && right instanceof Duration b) {
            return a.approximateMillis() == b.approximateMillis();
        }
        return left.equals(right);
    }

    /**
     * The order of {@code <}, {@code >} and sorting: numbers, dates, durations and texts each
     * among themselves; null when the two cannot be ordered.
     */
    static Integer compare(Object left, Object right) {
        if (left == null || right == null) {
            return null;
        }
        if (left instanceof Duration a && right instanceof Duration b) {
            return Double.compare(a.approximateMillis(), b.approximateMillis());
        }
        if (left instanceof LocalDateTime || right instanceof LocalDateTime) {
            LocalDateTime a = asDate(left);
            LocalDateTime b = asDate(right);
            return a != null && b != null ? a.compareTo(b) : null;
        }
        if (left instanceof Double || left instanceof Boolean || right instanceof Double || right instanceof Boolean) {
            Double a = asNumber(left);
            Double b = asNumber(right);
            return a != null && b != null ? Double.compare(a, b) : null;
        }
        return compareText(text(left), text(right));
    }

    /** Texts in the order a reader expects: accents next to their letter, case after the letter. */
    private static final Collator COLLATOR = collator();

    private static Collator collator() {
        Collator collator = Collator.getInstance(Locale.ROOT);
        collator.setStrength(Collator.TERTIARY);
        return collator;
    }

    static int compareText(String left, String right) {
        return COLLATOR.compare(left, right);
    }

    /**
     * Order for sorting rows: empty values last, then numbers, dates and texts as
     * {@link #compare}; values of different types by the name of their type.
     */
    static int sortOrder(Object left, Object right) {
        boolean leftEmpty = isEmpty(left);
        boolean rightEmpty = isEmpty(right);
        if (leftEmpty || rightEmpty) {
            return Boolean.compare(leftEmpty, rightEmpty);
        }
        Integer order = compare(left, right);
        if (order != null) {
            return order;
        }
        int byType = typeOf(left).compareTo(typeOf(right));
        return byType != 0 ? byType : compareText(text(left), text(right));
    }

    // ── Text ────────────────────────────────────────────────────────────────

    /** The text of a value, as {@code toString()} and string concatenation give it. */
    static String text(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Double number) {
            return number(number);
        }
        if (value instanceof LocalDateTime date) {
            return date.toLocalTime().equals(LocalTime.MIDNIGHT)
                    ? date.toLocalDate().toString()
                    : formatDate(date, date.getSecond() == 0 ? "YYYY-MM-DD HH:mm" : "YYYY-MM-DD HH:mm:ss");
        }
        if (value instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object element : list) {
                parts.add(text(element));
            }
            return String.join(", ", parts);
        }
        if (value instanceof Map<?, ?> map) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                parts.add(entry.getKey() + ": " + text(entry.getValue()));
            }
            return "{" + String.join(", ", parts) + "}";
        }
        if (value instanceof BasesFile file) {
            return file.basename();
        }
        if (value instanceof BasesExpr.Regex regex) {
            return "/" + regex.pattern().pattern() + "/" + (regex.global() ? "g" : "");
        }
        return value.toString();
    }

    /** A number as JavaScript writes it: no {@code .0} on a whole one. */
    static String number(double number) {
        if (Double.isNaN(number)) {
            return "NaN";
        }
        if (Double.isInfinite(number)) {
            return number > 0 ? "Infinity" : "-Infinity";
        }
        if (number == Math.rint(number) && Math.abs(number) < 1e15) {
            return Long.toString((long) number);
        }
        return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
    }

    /** {@code round(digits)}: half away from zero for positive, as JavaScript's Math.round. */
    static double round(double number, int digits) {
        if (digits <= 0) {
            return Math.floor(number + 0.5);
        }
        return BigDecimal.valueOf(number).setScale(digits, RoundingMode.HALF_UP).doubleValue();
    }

    static String toFixed(double number, int digits) {
        return BigDecimal.valueOf(number).setScale(Math.max(0, digits), RoundingMode.HALF_UP).toPlainString();
    }

    // ── Dates ───────────────────────────────────────────────────────────────

    private static final Pattern MOMENT_TOKEN = Pattern.compile(
            "\\[[^\\]]*\\]|YYYY|YY|MMMM|MMM|MM|M|Do|DD|D|dddd|ddd|dd|d|HH|H|hh|h|mm|m|ss|s|SSS|A|a|Q|X|x|ZZ|Z");

    /** A date written with a Moment.js format ({@code YYYY-MM-DD}, {@code D MMMM YYYY}…). */
    static String formatDate(LocalDateTime date, String format) {
        Locale locale = Locale.getDefault();
        StringBuilder out = new StringBuilder();
        Matcher token = MOMENT_TOKEN.matcher(format);
        int last = 0;
        while (token.find()) {
            out.append(format, last, token.start());
            String t = token.group();
            int hour12 = date.getHour() % 12 == 0 ? 12 : date.getHour() % 12;
            out.append(switch (t) {
                case "YYYY" -> String.format(Locale.ROOT, "%04d", date.getYear());
                case "YY" -> String.format(Locale.ROOT, "%02d", Math.floorMod(date.getYear(), 100));
                case "MMMM" -> date.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, locale);
                case "MMM" -> date.getMonth().getDisplayName(TextStyle.SHORT_STANDALONE, locale);
                case "MM" -> two(date.getMonthValue());
                case "M" -> Integer.toString(date.getMonthValue());
                case "Do" -> ordinal(date.getDayOfMonth(), locale);
                case "DD" -> two(date.getDayOfMonth());
                case "D" -> Integer.toString(date.getDayOfMonth());
                case "dddd" -> date.getDayOfWeek().getDisplayName(TextStyle.FULL, locale);
                case "ddd" -> date.getDayOfWeek().getDisplayName(TextStyle.SHORT, locale);
                case "dd" -> date.getDayOfWeek().getDisplayName(TextStyle.SHORT, locale).substring(0, 2);
                case "d" -> Integer.toString(date.getDayOfWeek().getValue() % 7);
                case "HH" -> two(date.getHour());
                case "H" -> Integer.toString(date.getHour());
                case "hh" -> two(hour12);
                case "h" -> Integer.toString(hour12);
                case "mm" -> two(date.getMinute());
                case "m" -> Integer.toString(date.getMinute());
                case "ss" -> two(date.getSecond());
                case "s" -> Integer.toString(date.getSecond());
                case "SSS" -> String.format(Locale.ROOT, "%03d", date.getNano() / 1_000_000);
                case "A" -> date.getHour() < 12 ? "AM" : "PM";
                case "a" -> date.getHour() < 12 ? "am" : "pm";
                case "Q" -> Integer.toString((date.getMonthValue() - 1) / 3 + 1);
                case "X" -> Long.toString(date.atZone(ZoneId.systemDefault()).toEpochSecond());
                case "x" -> Long.toString(date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
                case "Z", "ZZ" -> {
                    String offset = date.atZone(ZoneId.systemDefault()).getOffset().getId();
                    offset = offset.equals("Z") ? "+00:00" : offset;
                    yield t.equals("ZZ") ? offset.replace(":", "") : offset;
                }
                default -> t.substring(1, t.length() - 1);
            });
            last = token.end();
        }
        out.append(format.substring(last));
        return out.toString();
    }

    private static String two(int number) {
        return String.format(Locale.ROOT, "%02d", number);
    }

    private static String ordinal(int day, Locale locale) {
        if (locale.getLanguage().equals("es")) {
            return day + "º";
        }
        int lastTwo = day % 100;
        String suffix = lastTwo >= 11 && lastTwo <= 13 ? "th"
                : switch (day % 10) {
                    case 1 -> "st";
                    case 2 -> "nd";
                    case 3 -> "rd";
                    default -> "th";
                };
        return day + suffix;
    }

    /** {@code relative()}: {@code 3 days ago}, {@code in 2 hours}. */
    static String relative(LocalDateTime date, LocalDateTime now, boolean spanish) {
        long seconds = ChronoUnit.SECONDS.between(date, now);
        boolean past = seconds >= 0;
        long abs = Math.abs(seconds);
        String amount;
        if (abs < 45) {
            amount = spanish ? "unos segundos" : "a few seconds";
        } else if (abs < 90) {
            amount = spanish ? "un minuto" : "a minute";
        } else if (abs < 45 * 60) {
            amount = plural(Math.round(abs / 60.0), spanish ? "minuto" : "minute", spanish);
        } else if (abs < 90 * 60) {
            amount = spanish ? "una hora" : "an hour";
        } else if (abs < 22 * 3600) {
            amount = plural(Math.round(abs / 3600.0), spanish ? "hora" : "hour", spanish);
        } else if (abs < 36 * 3600) {
            amount = spanish ? "un día" : "a day";
        } else if (abs < 26 * 86400) {
            amount = plural(Math.round(abs / 86400.0), spanish ? "día" : "day", spanish);
        } else if (abs < 45 * 86400) {
            amount = spanish ? "un mes" : "a month";
        } else if (abs < 320 * 86400) {
            amount = plural(Math.round(abs / (30.4 * 86400)), spanish ? "mes" : "month", spanish);
        } else if (abs < 548 * 86400) {
            amount = spanish ? "un año" : "a year";
        } else {
            amount = plural(Math.round(abs / (365.25 * 86400)), spanish ? "año" : "year", spanish);
        }
        if (spanish) {
            return past ? "hace " + amount : "dentro de " + amount;
        }
        return past ? amount + " ago" : "in " + amount;
    }

    private static String plural(long amount, String unit, boolean spanish) {
        if (amount == 1) {
            return amount + " " + unit;
        }
        if (spanish) {
            return amount + " " + (unit.equals("mes") ? "meses" : unit + "s");
        }
        return amount + " " + unit + "s";
    }

    static boolean sameValue(Object left, Object right) {
        return Objects.equals(left, right) || equal(left, right);
    }
}
