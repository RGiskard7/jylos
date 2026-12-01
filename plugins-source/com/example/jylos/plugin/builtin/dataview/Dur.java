package com.example.jylos.plugin.builtin.dataview;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A duration, kept in the units it was written in, as Dataview keeps it: {@code dur(1 month)}
 * is a calendar month (January 31 plus one month is February 28), not 30 days.
 *
 * <p>Where a duration meets a plain number (compared, added to one), it counts in days, with
 * a month as 30 days and a year as 365; that is also what a number next to a date means, so
 * queries written with day counts keep working.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
record Dur(double years, double months, double weeks, double days, double hours, double minutes,
        double seconds, double millis) {

    private static final Pattern PART = Pattern.compile(
            "(-?\\d+(?:\\.\\d+)?)\\s*(years|year|yrs|yr|months|month|mos|mo|weeks|week|wks|wk|w"
                    + "|days|day|d|hours|hour|hrs|hr|h|minutes|minute|mins|min|m|seconds|second|secs|sec|s)"
                    + "(?![a-z])");

    private static final String[] UNITS = {"year", "month", "week", "day", "hour", "minute", "second", "millisecond"};

    /** {@code "4 hr 15 min"}, {@code "4h15m"} or {@code "2 days, 6 minutes"}, or {@code null}. */
    static Dur parse(String text) {
        if (text == null) {
            return null;
        }
        String lower = text.trim().toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) {
            return null;
        }
        double[] parts = new double[8];
        Matcher matcher = PART.matcher(lower);
        int end = 0;
        boolean any = false;
        while (matcher.find()) {
            if (!lower.substring(end, matcher.start()).matches("[\\s,]*")) {
                return null;
            }
            any = true;
            double amount = Double.parseDouble(matcher.group(1));
            parts[unitIndex(matcher.group(2))] += amount;
            end = matcher.end();
        }
        if (!any || !lower.substring(end).isBlank()) {
            return null;
        }
        return of(parts);
    }

    private static int unitIndex(String unit) {
        return switch (unit) {
            case "years", "year", "yrs", "yr" -> 0;
            case "months", "month", "mos", "mo" -> 1;
            case "weeks", "week", "wks", "wk", "w" -> 2;
            case "days", "day", "d" -> 3;
            case "hours", "hour", "hrs", "hr", "h" -> 4;
            case "minutes", "minute", "mins", "min", "m" -> 5;
            default -> 6;
        };
    }

    private static Dur of(double[] p) {
        return new Dur(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7]);
    }

    private double[] parts() {
        return new double[] {years, months, weeks, days, hours, minutes, seconds, millis};
    }

    /** {@code later - earlier}, in years, months, days, hours, minutes, seconds and milliseconds. */
    static Dur between(LocalDateTime later, LocalDateTime earlier) {
        boolean negative = later.isBefore(earlier);
        LocalDateTime from = negative ? later : earlier;
        LocalDateTime to = negative ? earlier : later;
        Period period = Period.between(from.toLocalDate(), to.toLocalDate());
        LocalDateTime stepped = from.plus(period);
        if (stepped.isAfter(to)) {
            period = period.minusDays(1);
            stepped = from.plus(period);
        }
        long millisLeft = ChronoUnit.MILLIS.between(stepped, to);
        int sign = negative ? -1 : 1;
        double[] p = {period.getYears(), period.getMonths(), 0, period.getDays(),
                millisLeft / 3_600_000, millisLeft / 60_000 % 60, millisLeft / 1000 % 60, millisLeft % 1000};
        for (int i = 0; i < p.length; i++) {
            p[i] *= sign;
        }
        return of(p);
    }

    /** The date moved by this duration ({@code sign} 1 or -1), by calendar for months and years. */
    Object shift(Object date, int sign) {
        LocalDateTime start = date instanceof LocalDate local ? local.atStartOfDay() : (LocalDateTime) date;
        LocalDateTime moved = start
                .plusYears(sign * (long) years).plusMonths(sign * (long) months)
                .plusWeeks(sign * (long) weeks).plusDays(sign * (long) days)
                .plus(sign * Math.round(fractionalMillis()), ChronoUnit.MILLIS);
        boolean keepsDate = date instanceof LocalDate && moved.toLocalTime().equals(LocalTime.MIDNIGHT);
        return keepsDate ? moved.toLocalDate() : moved;
    }

    /** The time parts, plus what is left of fractional years, months, weeks and days, in milliseconds. */
    private double fractionalMillis() {
        double day = 86_400_000;
        return (years - (long) years) * 365 * day + (months - (long) months) * 30 * day
                + (weeks - (long) weeks) * 7 * day + (days - (long) days) * day
                + hours * 3_600_000 + minutes * 60_000 + seconds * 1000 + millis;
    }

    /** The whole duration in days, a month being 30 and a year 365. */
    double inDays() {
        return years * 365 + months * 30 + weeks * 7 + days + hours / 24 + minutes / 1440 + seconds / 86_400
                + millis / 86_400_000;
    }

    Dur plus(Dur other, int sign) {
        double[] a = parts();
        double[] b = other.parts();
        for (int i = 0; i < a.length; i++) {
            a[i] += sign * b[i];
        }
        return of(a);
    }

    Dur times(double factor) {
        double[] a = parts();
        for (int i = 0; i < a.length; i++) {
            a[i] *= factor;
        }
        return of(a);
    }

    /** A part by name ({@code years}, {@code days}…), as {@code (a - b).years}. */
    Object field(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "years", "year" -> years;
            case "months", "month" -> months;
            case "weeks", "week" -> weeks;
            case "days", "day" -> days;
            case "hours", "hour" -> hours;
            case "minutes", "minute" -> minutes;
            case "seconds", "second" -> seconds;
            case "milliseconds", "millisecond", "millis" -> millis;
            default -> null;
        };
    }

    /**
     * {@code durationformat(dur, format)}: {@code y M w d h m s S} are years, months, weeks,
     * days, hours, minutes, seconds and milliseconds, the duration spread over the ones the
     * format uses; text between single quotes stays as written.
     */
    String format(String pattern) {
        String tokens = "yMwdhmsS";
        double[] size = {365 * 86_400_000d, 30 * 86_400_000d, 7 * 86_400_000d, 86_400_000d, 3_600_000d, 60_000d,
                1000d, 1d};
        boolean[] used = new boolean[8];
        boolean quoted = false;
        for (char c : pattern.toCharArray()) {
            if (c == '\'') {
                quoted = !quoted;
            } else if (!quoted && tokens.indexOf(c) >= 0) {
                used[tokens.indexOf(c)] = true;
            }
        }
        double left = Math.abs(inDays() * 86_400_000d);
        long[] amount = new long[8];
        for (int i = 0; i < 8; i++) {
            if (used[i]) {
                amount[i] = (long) Math.floor(left / size[i] + 1e-9);
                left -= amount[i] * size[i];
            }
        }
        StringBuilder out = new StringBuilder(inDays() < 0 ? "-" : "");
        quoted = false;
        char[] chars = pattern.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            char c = chars[i];
            if (c == '\'') {
                quoted = !quoted;
                continue;
            }
            int unit = quoted ? -1 : tokens.indexOf(c);
            if (unit < 0) {
                out.append(c);
                continue;
            }
            int run = 1;
            while (i + 1 < chars.length && chars[i + 1] == c) {
                run++;
                i++;
            }
            String digits = Long.toString(amount[unit]);
            out.append("0".repeat(Math.max(0, run - digits.length()))).append(digits);
        }
        return out.toString();
    }

    /** {@code "2 days, 6 minutes"}: the parts that are not zero. */
    @Override
    public String toString() {
        List<String> words = new ArrayList<>();
        double[] p = parts();
        for (int i = 0; i < p.length; i++) {
            if (p[i] != 0) {
                String number = p[i] == Math.rint(p[i]) ? Long.toString((long) p[i]) : Double.toString(p[i]);
                words.add(number + " " + UNITS[i] + (Math.abs(p[i]) == 1 ? "" : "s"));
            }
        }
        return words.isEmpty() ? "0 seconds" : String.join(", ", words);
    }
}
