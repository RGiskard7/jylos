package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Inline fields as Dataview reads them: {@code [key:: value]} and {@code (key:: value)}
 * anywhere in a line, a whole line {@code Key:: value}, and on a task the date emojis
 * (📅 due, ✅ completion, ➕ created, 🛫 start, ⏳ scheduled).
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
final class InlineFields {

    /** A field found in a line: its key as written, its raw value, and where it was. */
    record Field(String key, String value, int start, int end) {
    }

    private static final Map<Character, Character> WRAPPERS = Map.of('[', ']', '(', ')');

    private static final String DATE = "\\s*(\\d{4}-\\d{2}-\\d{2})";
    private static final Map<String, Pattern> EMOJI_FIELDS = new LinkedHashMap<>();

    static {
        EMOJI_FIELDS.put("created", Pattern.compile("➕" + DATE));
        EMOJI_FIELDS.put("start", Pattern.compile("🛫" + DATE));
        EMOJI_FIELDS.put("scheduled", Pattern.compile("[⏳⌛]" + DATE));
        EMOJI_FIELDS.put("due", Pattern.compile("(?:📅|📆|🗓️?)" + DATE));
        EMOJI_FIELDS.put("completion", Pattern.compile("✅" + DATE));
    }

    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern WIKI = Pattern.compile("!?\\[\\[([^\\[\\]]*?)\\]\\]");

    private InlineFields() {
    }

    /** The bracketed fields of a line ({@code [k:: v]}, {@code (k:: v)}), plus the date emojis when it is a task. */
    static List<Field> bracketed(String line, boolean task) {
        List<Field> fields = new ArrayList<>();
        for (Map.Entry<Character, Character> wrapper : WRAPPERS.entrySet()) {
            int found = line.indexOf(wrapper.getKey());
            while (found >= 0) {
                Field field = fieldAt(line, found, wrapper.getKey(), wrapper.getValue());
                if (field == null) {
                    found = line.indexOf(wrapper.getKey(), found + 1);
                    continue;
                }
                fields.add(field);
                found = line.indexOf(wrapper.getKey(), field.end());
            }
        }
        if (task) {
            for (Map.Entry<String, Pattern> emoji : EMOJI_FIELDS.entrySet()) {
                Matcher matcher = emoji.getValue().matcher(line);
                if (matcher.find()) {
                    fields.add(new Field(emoji.getKey(), matcher.group(1), matcher.start(), matcher.end()));
                }
            }
        }
        fields.sort((a, b) -> Integer.compare(a.start(), b.start()));
        List<Field> kept = new ArrayList<>();
        for (Field field : fields) {
            if (kept.isEmpty() || kept.get(kept.size() - 1).end() < field.start()) {
                kept.add(field);
            }
        }
        return kept;
    }

    private static Field fieldAt(String line, int start, char open, char close) {
        int separator = line.indexOf("::", start + 1);
        if (separator < 0) {
            return null;
        }
        String key = line.substring(start + 1, separator).trim();
        if (key.isEmpty() || key.indexOf('[') >= 0 || key.indexOf(']') >= 0 || key.indexOf('(') >= 0
                || key.indexOf(')') >= 0) {
            return null;
        }
        int nesting = 0;
        boolean escaped = false;
        for (int i = separator + 2; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\') {
                escaped = !escaped;
                continue;
            }
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == open) {
                nesting++;
            } else if (c == close) {
                nesting--;
            }
            if (nesting < 0) {
                return new Field(key, line.substring(separator + 2, i).trim(), start, i + 1);
            }
        }
        return null;
    }

    private static final Pattern FULL_LINE_KEY = Pattern.compile(
            "^[^\\p{L}\\p{N}_]*((?:[\\p{L}\\p{N}_\\s/-]|\\p{IsEmoji}|\\uFE0F|\\u200D)+?)[_*~`]*$");

    /** {@code Key:: value} filling a line (Markdown marks around the key are dropped), or {@code null}. */
    static Field fullLine(String text) {
        int separator = text.indexOf("::");
        if (separator <= 0) {
            return null;
        }
        Matcher key = FULL_LINE_KEY.matcher(text.substring(0, separator).trim());
        if (!key.matches() || key.group(1).isBlank()) {
            return null;
        }
        return new Field(key.group(1).trim(), text.substring(separator + 2).trim(), 0, text.length());
    }

    /** The text with the bracketed fields of {@code fields} taken out. */
    static String without(String line, List<Field> fields) {
        StringBuilder out = new StringBuilder();
        int last = 0;
        for (Field field : fields) {
            if (field.start() >= last) {
                out.append(line, last, field.start());
                last = field.end();
            }
        }
        return out.append(line.substring(Math.min(last, line.length()))).toString();
    }

    /**
     * A field's value: a number, a quoted text, a date, a duration, a link, a tag,
     * {@code true}/{@code false} or {@code null}; several of those separated by commas make a
     * list (a trailing comma too). Anything else stays the text written, commas and all.
     */
    static Object value(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        List<String> parts = splitTopLevel(text);
        if (parts.size() > 1) {
            if (parts.get(parts.size() - 1).isBlank()) {
                parts.remove(parts.size() - 1);
            }
            List<Object> list = new ArrayList<>();
            for (String part : parts) {
                Object[] atom = atom(part.trim());
                if (atom == null) {
                    return text;
                }
                list.add(atom[0]);
            }
            return list;
        }
        Object[] atom = atom(text);
        return atom != null ? atom[0] : text;
    }

    /** A single value, wrapped so a {@code null} result is still a match; {@code null} when it is not one. */
    private static Object[] atom(String text) {
        if (text.isEmpty()) {
            return null;
        }
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            String inner = text.substring(1, text.length() - 1);
            if (!inner.replace("\\\"", "").contains("\"")) {
                return new Object[] {inner.replace("\\\"", "\"").replace("\\\\", "\\")};
            }
        }
        if (NUMBER.matcher(text).matches()) {
            return new Object[] {Double.parseDouble(text)};
        }
        if (text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false")) {
            return new Object[] {Boolean.parseBoolean(text.toLowerCase())};
        }
        if (text.equals("null")) {
            return new Object[] {null};
        }
        Object date = DqlValue.parseDateLiteral(text);
        if (date != null) {
            return new Object[] {date};
        }
        Matcher wiki = WIKI.matcher(text);
        if (wiki.matches()) {
            return new Object[] {Link.parse(wiki.group(1), text.startsWith("!"))};
        }
        if (text.startsWith("#") && text.length() > 1 && !text.contains(" ")) {
            return new Object[] {text};
        }
        Dur duration = Dur.parse(text);
        if (duration != null) {
            return new Object[] {duration};
        }
        return null;
    }

    /** Splits on commas outside quotes and {@code [[…]]}. */
    private static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        int brackets = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                quoted = !quoted;
            } else if (!quoted && c == '[') {
                brackets++;
            } else if (!quoted && c == ']') {
                brackets = Math.max(0, brackets - 1);
            } else if (!quoted && brackets == 0 && c == ',') {
                parts.add(current.toString());
                current.setLength(0);
                continue;
            }
            current.append(c);
        }
        parts.add(current.toString());
        return parts;
    }
}
