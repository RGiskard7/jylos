package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.example.jylos.plugin.builtin.bases.BasesValues.Duration;

/**
 * The default summaries a view can put under a column ({@code summaries: {price: Average}}):
 * Average, Min, Max, Sum, Range, Median, Stddev, Earliest, Latest, Checked, Unchecked, Empty,
 * Filled and Unique.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesSummaries {

    private BasesSummaries() {
    }

    /** Whether {@code name} is one of the default summaries, in any case. */
    static boolean isDefault(String name) {
        return name != null && switch (name.toLowerCase(Locale.ROOT)) {
            case "average", "min", "max", "sum", "range", "median", "stddev", "earliest", "latest",
                    "checked", "unchecked", "empty", "filled", "unique" -> true;
            default -> false;
        };
    }

    /** The summary {@code name} of a column's {@code values}; null when it has nothing to say. */
    static Object compute(String name, List<Object> values) {
        List<Double> numbers = new ArrayList<>();
        List<LocalDateTime> dates = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof Double number && !number.isNaN()) {
                numbers.add(number);
            } else if (value instanceof LocalDateTime date) {
                dates.add(date);
            }
        }
        switch (name.toLowerCase(Locale.ROOT)) {
            case "average" -> {
                return numbers.isEmpty() ? null : sum(numbers) / numbers.size();
            }
            case "sum" -> {
                return numbers.isEmpty() ? null : sum(numbers);
            }
            case "min" -> {
                return numbers.isEmpty() ? null : Collections.min(numbers);
            }
            case "max" -> {
                return numbers.isEmpty() ? null : Collections.max(numbers);
            }
            case "range" -> {
                if (!numbers.isEmpty()) {
                    return Collections.max(numbers) - Collections.min(numbers);
                }
                return dates.isEmpty() ? null : Duration.between(Collections.min(dates), Collections.max(dates));
            }
            case "median" -> {
                return median(numbers);
            }
            case "stddev" -> {
                if (numbers.isEmpty()) {
                    return null;
                }
                double mean = sum(numbers) / numbers.size();
                double squares = 0;
                for (double number : numbers) {
                    squares += (number - mean) * (number - mean);
                }
                return Math.sqrt(squares / numbers.size());
            }
            case "earliest" -> {
                return dates.isEmpty() ? null : Collections.min(dates);
            }
            case "latest" -> {
                return dates.isEmpty() ? null : Collections.max(dates);
            }
            case "checked", "unchecked" -> {
                boolean wanted = name.equalsIgnoreCase("checked");
                double count = 0;
                for (Object value : values) {
                    if (value instanceof Boolean bool && bool == wanted) {
                        count++;
                    }
                }
                return count;
            }
            case "empty", "filled" -> {
                double empty = 0;
                for (Object value : values) {
                    if (BasesValues.isEmpty(value)) {
                        empty++;
                    }
                }
                return name.equalsIgnoreCase("empty") ? empty : values.size() - empty;
            }
            case "unique" -> {
                List<Object> unique = new ArrayList<>();
                for (Object value : values) {
                    if (BasesValues.isEmpty(value)) {
                        continue;
                    }
                    boolean seen = false;
                    for (Object other : unique) {
                        if (BasesValues.equal(other, value)) {
                            seen = true;
                            break;
                        }
                    }
                    if (!seen) {
                        unique.add(value);
                    }
                }
                return (double) unique.size();
            }
            default -> {
                return null;
            }
        }
    }

    static Double median(List<Double> numbers) {
        if (numbers.isEmpty()) {
            return null;
        }
        List<Double> sorted = new ArrayList<>(numbers);
        Collections.sort(sorted);
        int middle = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(middle) : (sorted.get(middle - 1) + sorted.get(middle)) / 2;
    }

    private static double sum(List<Double> numbers) {
        double sum = 0;
        for (double number : numbers) {
            sum += number;
        }
        return sum;
    }
}
