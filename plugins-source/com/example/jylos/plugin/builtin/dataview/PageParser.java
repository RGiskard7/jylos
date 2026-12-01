package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;
import com.example.jylos.service.TagService;

/**
 * Extracts query-visible metadata from a note's raw Markdown.
 *
 * <p>Parsing is done here rather than reused from the app's own frontmatter handling so
 * the same rules apply in both storage modes: the filesystem vault exposes parsed YAML
 * on the note model, but SQLite storage does not, and a query must not silently return
 * different results depending on where the vault is stored.</p>
 *
 * <h2>Recognised metadata</h2>
 * <ul>
 *   <li>YAML frontmatter between {@code ---} fences (scalars, inline and block lists)</li>
 *   <li>Inline fields: {@code key:: value} on its own line, or bracketed
 *       {@code [key:: value]} / {@code (key:: value)} anywhere in a line</li>
 *   <li>{@code #tags} in the body plus frontmatter {@code tags}/{@code tag}</li>
 *   <li>Checklist items {@code - [ ] …} / {@code - [x] …}</li>
 * </ul>
 *
 * <p>Fenced code blocks are skipped when scanning the body: a shell comment or a CSS
 * colour inside a code sample is not a tag, and {@code ::} in code is not a field.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class PageParser {

    static final Pattern FRONTMATTER = Pattern.compile("^---\\r?\\n(.*?)\\r?\\n---\\s*?(\\r?\\n|$)",
            Pattern.DOTALL);
    private static final Pattern TASK_LINE = Pattern.compile("^(\\s*)[-*+]\\s+\\[(.)\\]\\s*(.*)$");
    private static final Pattern WIKI_LINK = Pattern.compile("\\[\\[([^\\[\\]\\n]+?)\\]\\]");

    /**
     * Names the {@link PageSummary} kept in the vault's cache and the rules it was made with:
     * bump it whenever the patterns above, {@link #mayMatter} or {@code parseBody} change, so
     * summaries made with the old rules are made again.
     */
    static final String SUMMARY_KEY = "dataview@3";

    private PageParser() {
    }

    /**
     * Whether {@link #parse} can find anything on {@code line} (a task, a field, a tag, a link)
     * or it opens or closes a code block: what a {@link PageSummary} keeps of a text.
     */
    static boolean mayMatter(String line) {
        String trimmed = line.trim();
        return trimmed.startsWith("```") || trimmed.startsWith("~~~")
                || TASK_LINE.matcher(line).matches()
                || LIST_ITEM.matcher(line).matches() // file.lists and the nesting of tasks
                || HEADING.matcher(line).matches() // the section of a task
                || line.contains("::") // every inline field, own line or bracketed, has it
                || !TagService.inlineTagsOf(line).isEmpty()
                || WIKI_LINK.matcher(line).find();
    }

    static Page parse(Note note, String folderName, String path) {
        return parse(note, folderName, path, -1);
    }

    /**
     * @param textLength the length of the note's text when its content is a {@link PageSummary}
     *                   of it; negative to take the content's own
     */
    static Page parse(Note note, String folderName, String path, long textLength) {
        String raw = note.getContent() == null ? "" : note.getContent();

        Map<String, Object> fields = new LinkedHashMap<>();
        Map<String, Object> frontmatterFields = new LinkedHashMap<>();
        List<String> tags = new ArrayList<>();

        String body = raw;
        Matcher frontmatter = FRONTMATTER.matcher(raw);
        if (frontmatter.find()) {
            parseFrontmatter(frontmatter.group(1), fields, tags, frontmatterFields);
            body = raw.substring(frontmatter.end());
        } else if (note.getStructuredFrontmatterProperties() != null) {
            // No literal frontmatter in the content we hold (SQLite storage strips it, and
            // an attachment has none) — fall back to whatever the model already carries.
            for (Map.Entry<String, Object> entry : note.getStructuredFrontmatterProperties().entrySet()) {
                fields.put(Page.normalizeKey(entry.getKey()), coerce(entry.getValue()));
                frontmatterFields.put(entry.getKey(), coerce(entry.getValue()));
            }
            collectTagField(fields, tags);
        }

        List<Task> tasks = new ArrayList<>();
        parseBody(body, note.getTitle(), fields, tags, tasks);
        for (Task item : tasks) {
            for (String tag : item.tags()) {
                addTag(tags, tag);
            }
        }

        for (Tag tag : safeTags(note)) {
            if (tag != null && tag.getTitle() != null) {
                addTag(tags, tag.getTitle());
            }
        }

        List<Link> outlinks = new ArrayList<>();
        List<String> targets = note.getLinkTargets();
        if (targets != null && !targets.isEmpty()) {
            for (String target : targets) {
                outlinks.add(Link.to(target));
            }
        } else {
            Matcher links = WIKI_LINK.matcher(body);
            while (links.find()) {
                String target = links.group(1).split("\\|", 2)[0].split("#", 2)[0].trim();
                if (!target.isEmpty()) {
                    outlinks.add(Link.to(target));
                }
            }
        }

        return new Page(
                note.getId(),
                note.getTitle() == null ? "" : note.getTitle(),
                path,
                folderName,
                DqlValue.asDate(note.getCreatedDate()),
                DqlValue.asDate(note.getModifiedDate()),
                textLength >= 0 ? textLength : raw.length(),
                note.isFavorite(),
                note.isPinned(),
                tags,
                outlinks,
                tasks,
                fields,
                frontmatterFields);
    }

    private static List<Tag> safeTags(Note note) {
        List<Tag> noteTags = note.getTags();
        return noteTags == null ? List.of() : noteTags;
    }

    // ── Frontmatter ──────────────────────────────────────────────────────────

    /** Reads the properties into {@code fields} (by normalised name) and {@code raw} (as written). */
    private static void parseFrontmatter(String yaml, Map<String, Object> fields, List<String> tags,
            Map<String, Object> raw) {
        String[] lines = yaml.split("\r?\n");
        String pendingKey = null;
        List<Object> pendingList = null;

        for (String line : lines) {
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            String trimmed = line.trim();

            // A "- item" line continues the list opened by the previous "key:" line.
            if (trimmed.startsWith("- ") || trimmed.equals("-")) {
                if (pendingKey != null) {
                    if (pendingList == null) {
                        pendingList = new ArrayList<>();
                    }
                    pendingList.add(coerce(stripQuotes(trimmed.length() > 1 ? trimmed.substring(1).trim() : "")));
                }
                continue;
            }

            if (pendingKey != null) {
                fields.put(Page.normalizeKey(pendingKey), pendingList != null ? pendingList : null);
                raw.put(pendingKey, pendingList);
                pendingKey = null;
                pendingList = null;
            }

            int separator = trimmed.indexOf(':');
            if (separator <= 0) {
                continue;
            }
            String key = trimmed.substring(0, separator).trim();
            String value = trimmed.substring(separator + 1).trim();
            if (value.isEmpty()) {
                pendingKey = key;
                continue;
            }
            fields.put(Page.normalizeKey(key), coerceYamlValue(value));
            raw.put(key, fields.get(Page.normalizeKey(key)));
        }
        if (pendingKey != null) {
            fields.put(Page.normalizeKey(pendingKey), pendingList != null ? pendingList : null);
            raw.put(pendingKey, pendingList);
        }
        collectTagField(fields, tags);
    }

    /** Promotes a frontmatter {@code tags}/{@code tag} field into the page's tag list. */
    private static void collectTagField(Map<String, Object> fields, List<String> tags) {
        for (String key : new String[] { "tags", "tag" }) {
            Object value = fields.get(key);
            if (value == null) {
                continue;
            }
            // "tag: hello goodbye" and "tag: hello, goodbye" are two tags each.
            for (Object element : DqlValue.asList(value)) {
                for (String tag : DqlValue.toDisplayString(element).split("[,\\s]+")) {
                    if (!tag.isBlank()) {
                        addTag(tags, tag);
                    }
                }
            }
        }
    }

    private static Object coerceYamlValue(String value) {
        String text = value.trim();
        if (text.startsWith("[") && text.endsWith("]")) {
            List<Object> list = new ArrayList<>();
            String inner = text.substring(1, text.length() - 1).trim();
            if (!inner.isEmpty()) {
                for (String element : splitTopLevel(inner)) {
                    list.add(coerce(stripQuotes(element.trim())));
                }
            }
            return list;
        }
        return coerce(stripQuotes(text));
    }

    /** Splits a YAML flow sequence on commas that are not inside quotes or brackets. */
    private static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        char quote = 0;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
                current.append(c);
                continue;
            }
            switch (c) {
                case '"', '\'' -> {
                    quote = c;
                    current.append(c);
                }
                case '[', '{' -> {
                    depth++;
                    current.append(c);
                }
                case ']', '}' -> {
                    depth--;
                    current.append(c);
                }
                case ',' -> {
                    if (depth == 0) {
                        parts.add(current.toString());
                        current.setLength(0);
                    } else {
                        current.append(c);
                    }
                }
                default -> current.append(c);
            }
        }
        if (current.length() > 0) {
            parts.add(current.toString());
        }
        return parts;
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    // ── Body ─────────────────────────────────────────────────────────────────

    private static final Pattern LIST_ITEM = Pattern.compile("^(\\s*)([-*+]|\\d+[.)])\\s+(?:\\[(.)\\]\\s*)?(.*)$");
    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.*?)\\s*#*\\s*$");
    private static final Pattern BLOCK_ID = Pattern.compile("\\s\\^([A-Za-z0-9-]+)\\s*$");
    /** A tag as Dataview finds one in a list item: {@code #} and what follows up to punctuation. */
    private static final Pattern ITEM_TAG = Pattern.compile("#[^\\s,;.:!?'\"`()\\[\\]{}]+");

    /**
     * Reads the note's body: inline fields (bracketed anywhere, or a whole {@code Key:: value}
     * line), tags, and every list item with its checkbox, fields, tags, heading and nesting.
     */
    private static void parseBody(String body, String noteTitle, Map<String, Object> fields,
            List<String> tags, List<Task> items) {
        String[] lines = body.split("\r?\n", -1);
        boolean inFence = false;
        String section = null;
        List<Task> open = new ArrayList<>();
        String title = noteTitle == null ? "" : noteTitle;

        for (int lineNumber = 0; lineNumber < lines.length; lineNumber++) {
            String line = lines[lineNumber];
            String trimmed = line.trim();

            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                inFence = !inFence;
                continue;
            }
            if (inFence) {
                continue;
            }

            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                section = headingForLink(heading.group(1));
                open.clear();
                collectTags(line, tags);
                continue;
            }

            Matcher item = LIST_ITEM.matcher(line);
            if (item.matches()) {
                items.add(listItem(item, lineNumber, title, section, open, fields));
                collectTags(item.group(4), tags);
                continue;
            }

            if (!trimmed.isEmpty() && !Character.isWhitespace(line.charAt(0))) {
                open.clear();
            }

            List<InlineFields.Field> found = InlineFields.bracketed(line, false);
            for (InlineFields.Field field : found) {
                fields.put(Page.normalizeKey(field.key()), InlineFields.value(field.value()));
            }
            if (found.isEmpty()) {
                InlineFields.Field whole = InlineFields.fullLine(trimmed);
                if (whole != null) {
                    fields.put(Page.normalizeKey(whole.key()), InlineFields.value(whole.value()));
                    collectTags(whole.value(), tags);
                    continue;
                }
            }
            collectTags(InlineFields.without(line, found), tags);
        }
    }

    /** One list item: its checkbox, fields, tags, block id and place in the list. */
    private static Task listItem(Matcher item, int lineNumber, String title, String section, List<Task> open,
            Map<String, Object> pageFields) {
        int indent = item.group(1).replace("\t", "    ").length();
        String status = item.group(3);
        String text = item.group(4);
        List<InlineFields.Field> found = InlineFields.bracketed(text, status != null);
        Map<String, Object> itemFields = new LinkedHashMap<>();
        for (InlineFields.Field field : found) {
            itemFields.put(Page.normalizeKey(field.key()), InlineFields.value(field.value()));
        }
        if (status == null && found.isEmpty()) {
            InlineFields.Field whole = InlineFields.fullLine(text);
            if (whole != null) {
                itemFields.put(Page.normalizeKey(whole.key()), InlineFields.value(whole.value()));
            }
        }
        String visible = InlineFields.without(text, found).trim();
        String blockId = null;
        Matcher block = BLOCK_ID.matcher(" " + visible);
        if (block.find()) {
            blockId = block.group(1);
            visible = (" " + visible).substring(0, block.start()).trim();
        }
        while (!open.isEmpty() && open.get(open.size() - 1).indent() >= indent) {
            open.remove(open.size() - 1);
        }
        Task parent = open.isEmpty() ? null : open.get(open.size() - 1);
        Task listed = new Task(visible, status != null && "x".equalsIgnoreCase(status), status, lineNumber,
                indent, title, itemFields, itemTags(text), section, blockId,
                parent == null ? -1 : parent.line(), new ArrayList<>());
        if (parent != null) {
            parent.children().add(listed);
        }
        open.add(listed);
        if (status == null) {
            // A plain item's fields belong to the note, as a line's do.
            pageFields.putAll(itemFields);
        }
        return listed;
    }

    /** The tags in a list item's text, as Dataview finds them ({@code #one,#two} is two). */
    private static List<String> itemTags(String text) {
        LinkedHashSet<String> found = new LinkedHashSet<>();
        Matcher matcher = ITEM_TAG.matcher(text);
        while (matcher.find()) {
            String tag = matcher.group();
            if (tag.length() > 1 && !tag.substring(1).chars().allMatch(Character::isDigit)) {
                found.add(tag);
            }
        }
        return new ArrayList<>(found);
    }

    /**
     * A heading as a link names it: links and Markdown marks dropped, runs of anything that is
     * not a letter, digit, {@code _} or {@code -} made one space ({@code **Header** *Value} is
     * {@code Header Value}).
     */
    static String headingForLink(String heading) {
        String text = Html.WIKI_LINK.matcher(heading).replaceAll(match -> {
            Link link = Link.parse(match.group(1), false);
            return Matcher.quoteReplacement(link.alias() != null ? link.target() + " " + link.alias() : link.target());
        });
        StringBuilder out = new StringBuilder();
        text.codePoints().forEach(c -> {
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || Character.isExtendedPictographic(c)
                    || c == 0xFE0F || c == 0x200D) {
                out.appendCodePoint(c);
            } else {
                out.append(' ');
            }
        });
        return out.toString().trim().replaceAll("\\s+", " ");
    }

    private static void collectTags(String text, List<String> tags) {
        for (String tag : TagService.inlineTagsOf(text)) {
            addTag(tags, tag);
        }
    }

    private static void addTag(List<String> tags, String rawTag) {
        if (rawTag == null || rawTag.isBlank()) {
            return;
        }
        String normalized = rawTag.trim();
        if (!normalized.startsWith("#")) {
            normalized = "#" + normalized;
        }
        for (String existing : tags) {
            if (existing.equalsIgnoreCase(normalized)) {
                return;
            }
        }
        tags.add(normalized);
    }

    // ── Scalar coercion ──────────────────────────────────────────────────────

    /** Turns raw text into the most specific value type it clearly represents. */
    static Object coerce(Object raw) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof CharSequence)) {
            if (raw instanceof Number number) {
                return number.doubleValue();
            }
            if (raw instanceof List<?> list) {
                List<Object> coerced = new ArrayList<>(list.size());
                for (Object element : list) {
                    coerced.add(coerce(element));
                }
                return coerced;
            }
            return raw;
        }

        String text = raw.toString().trim();
        if (text.isEmpty()) {
            return "";
        }
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return Boolean.parseBoolean(text);
        }
        if ("null".equalsIgnoreCase(text) || "~".equals(text)) {
            return null;
        }

        Matcher link = WIKI_LINK.matcher(text);
        if (link.matches()) {
            return Link.parse(link.group(1), false);
        }

        // A comma-separated inline field is a list, matching how Dataview reads
        // "genres:: sci-fi, drama" — but only when it is not just prose with commas.
        if (text.contains(",") && text.length() < 300 && !text.contains(". ")) {
            String[] parts = text.split(",");
            if (parts.length > 1) {
                List<Object> list = new ArrayList<>(parts.length);
                boolean allShort = true;
                for (String part : parts) {
                    String element = part.trim();
                    if (element.isEmpty() || element.contains(" ") && element.length() > 40) {
                        allShort = false;
                        break;
                    }
                    list.add(coerceLeaf(element));
                }
                if (allShort) {
                    return list;
                }
            }
        }

        return coerceLeaf(text);
    }

    /** Coerces a single scalar without list splitting, avoiding infinite recursion. */
    private static Object coerceLeaf(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException ignored) {
            // not numeric — try date next
        }
        Object date = DqlValue.asDate(text);
        if (date != null && text.length() >= 8 && text.charAt(4) == '-') {
            return date;
        }
        Matcher link = WIKI_LINK.matcher(text);
        if (link.matches()) {
            return Link.parse(link.group(1), false);
        }
        return text;
    }
}
