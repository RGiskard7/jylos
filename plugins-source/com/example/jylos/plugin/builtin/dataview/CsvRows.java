package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The rows of a CSV file as pages a query can select ({@code FROM csv("data/books.csv")}):
 * the first line names the columns, and each later line is a row whose cells are its fields.
 * Cells in double quotes may hold commas, line breaks and doubled quotes.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
final class CsvRows {

    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");

    private CsvRows() {
    }

    static List<Page> parse(String text, String path) {
        List<List<String>> records = records(text == null ? "" : text);
        List<Page> rows = new ArrayList<>();
        if (records.isEmpty()) {
            return rows;
        }
        List<String> headers = records.get(0);
        for (int r = 1; r < records.size(); r++) {
            List<String> cells = records.get(r);
            if (cells.size() == 1 && cells.get(0).isBlank()) {
                continue;
            }
            Map<String, Object> fields = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                fields.put(Page.normalizeKey(headers.get(c)), c < cells.size() ? typed(cells.get(c)) : null);
            }
            rows.add(new Page(path + "#" + r, path, path, "", null, null, 0, false, false, List.of(), List.of(),
                    List.of(), fields));
        }
        return rows;
    }

    /** A cell as a value: a number, {@code true}/{@code false}, a date, a link, or text. */
    private static Object typed(String cell) {
        String text = cell.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (NUMBER.matcher(text).matches()) {
            return Double.parseDouble(text);
        }
        if (text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(text.toLowerCase());
        }
        Object date = DqlValue.parseDateLiteral(text);
        if (date != null) {
            return date;
        }
        if (text.startsWith("[[") && text.endsWith("]]")) {
            return Link.parse(text.substring(2, text.length() - 2), false);
        }
        return cell;
    }

    private static List<List<String>> records(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                record.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                record.add(cell.toString());
                cell.setLength(0);
                records.add(record);
                record = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !record.isEmpty()) {
            record.add(cell.toString());
            records.add(record);
        }
        return records;
    }
}
