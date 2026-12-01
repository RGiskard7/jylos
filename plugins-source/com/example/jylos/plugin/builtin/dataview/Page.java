package com.example.jylos.plugin.builtin.dataview;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A note as the query language sees it: implicit {@code file.*} attributes plus the
 * user-defined fields harvested from frontmatter and inline {@code key:: value} syntax.
 *
 * <p>Field names are matched case-insensitively and with spaces, hyphens and underscores
 * treated as equivalent, so {@code due-date}, {@code Due Date} and {@code due_date} all
 * resolve to the same field. Frontmatter is hand-written prose, not a schema, and users
 * are not consistent about the separator.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class Page {

    private final String id;
    private final String title;
    private final String path;
    private final String folder;
    private final Object created;
    private final Object modified;
    private final long size;
    private final boolean favorite;
    private final boolean pinned;
    private final List<String> tags;
    private final List<Link> outlinks;
    private final List<Task> tasks;
    private final Map<String, Object> fields;
    private final Map<String, Object> frontmatter;

    /** Filled in by {@link DataviewIndex} once every page is known. */
    private final Set<String> inlinks = new LinkedHashSet<>();

    Page(String id, String title, String path, String folder, Object created, Object modified,
            long size, boolean favorite, boolean pinned, List<String> tags, List<Link> outlinks,
            List<Task> tasks, Map<String, Object> fields) {
        this(id, title, path, folder, created, modified, size, favorite, pinned, tags, outlinks, tasks, fields,
                Map.of());
    }

    /** @param frontmatter the note's properties with their names as written, for {@code file.frontmatter} */
    Page(String id, String title, String path, String folder, Object created, Object modified,
            long size, boolean favorite, boolean pinned, List<String> tags, List<Link> outlinks,
            List<Task> tasks, Map<String, Object> fields, Map<String, Object> frontmatter) {
        this.frontmatter = frontmatter;
        this.id = id;
        this.title = title;
        this.path = path;
        this.folder = folder;
        this.created = created;
        this.modified = modified;
        this.size = size;
        this.favorite = favorite;
        this.pinned = pinned;
        this.tags = tags;
        this.outlinks = outlinks;
        this.tasks = tasks;
        this.fields = fields;
    }

    String id() {
        return id;
    }

    String title() {
        return title;
    }

    String folder() {
        return folder;
    }

    List<String> tags() {
        return tags;
    }

    List<Link> outlinks() {
        return outlinks;
    }

    /** The note's tasks: its list items with a checkbox. */
    List<Task> tasks() {
        List<Task> checkboxes = new ArrayList<>();
        for (Task item : tasks) {
            if (item.isTask()) {
                checkboxes.add(item);
            }
        }
        return checkboxes;
    }

    /** Every item of every list in the note, tasks included. */
    List<Task> lists() {
        return tasks;
    }

    Link link() {
        return Link.to(title);
    }

    void addInlink(String sourceTitle) {
        inlinks.add(sourceTitle);
    }

    /**
     * Normalises a field name so lookups ignore case and separator style. Applied to both
     * sides (stored keys and query identifiers) so they always meet in the middle.
     */
    static String normalizeKey(String name) {
        if (name == null) {
            return "";
        }
        // As Dataview canonicalises a field name: letters of any alphabet, digits and emoji
        // are kept; '-', '_' and runs of spaces are one separator; other punctuation goes
        // ("This is a Test." is this-is-a-test).
        StringBuilder out = new StringBuilder();
        name.trim().toLowerCase(Locale.ROOT).codePoints().forEach(c -> {
            if (Character.isLetterOrDigit(c) || Character.isExtendedPictographic(c) || c == 0xFE0F || c == 0x200D) {
                out.appendCodePoint(c);
            } else if (c == '-' || c == '_' || Character.isWhitespace(c)) {
                out.append(' ');
            }
        });
        return out.toString().trim().replaceAll(" +", " ");
    }

    /**
     * Resolves a top-level identifier: the implicit {@code file} object, otherwise a
     * user field. Returns {@code null} for unknown names, which queries treat as an
     * absent value rather than an error.
     */
    Object resolve(String name) {
        if ("file".equalsIgnoreCase(name)) {
            return fileObject();
        }
        return fields.get(normalizeKey(name));
    }

    boolean hasField(String name) {
        return fields.containsKey(normalizeKey(name));
    }

    Map<String, Object> userFields() {
        return fields;
    }

    /** The implicit {@code file.*} namespace, matching Dataview's attribute names. */
    private static final Pattern DAY_IN_NAME = Pattern.compile("(\\d{4})-?(\\d{2})-?(\\d{2})");

    /**
     * {@code file.day}: a {@code date} property if the note has one, else a date in its name
     * ({@code 2024-03-17} or {@code 20240317}), else nothing.
     */
    private Object day() {
        Object field = DqlValue.asDate(fields.get("date"));
        if (field != null) {
            return field instanceof LocalDateTime time ? time.toLocalDate() : field;
        }
        Matcher match = DAY_IN_NAME.matcher(title == null ? "" : title);
        if (match.find()) {
            Object parsed = DqlValue.parseDateLiteral(match.group(1) + "-" + match.group(2) + "-" + match.group(3));
            if (parsed != null) {
                return parsed;
            }
        }
        return null;
    }

    Map<String, Object> fileObject() {
        Map<String, Object> file = new LinkedHashMap<>();
        file.put("name", title);
        file.put("path", path);
        file.put("folder", folder);
        file.put("link", link());
        file.put("size", (double) size);
        file.put("ctime", created);
        file.put("cday", dayOf(created));
        file.put("mtime", modified);
        file.put("mday", dayOf(modified));
        // `tags` keeps the leading '#' (Dataview's `etags`); `etags` is kept as an alias
        // so queries written for either spelling behave the same.
        List<Object> tagValues = new ArrayList<>(tags);
        file.put("tags", tagValues);
        file.put("etags", tagValues);
        file.put("outlinks", new ArrayList<Object>(outlinks));
        List<Object> inlinkValues = new ArrayList<>();
        for (String source : inlinks) {
            inlinkValues.add(Link.to(source));
        }
        file.put("inlinks", inlinkValues);
        file.put("tasks", new ArrayList<Object>(tasks()));
        file.put("lists", new ArrayList<Object>(lists()));
        file.put("starred", favorite);
        file.put("pinned", pinned);
        int dot = path == null ? -1 : path.lastIndexOf('.');
        file.put("ext", dot >= 0 && dot > path.lastIndexOf('/') ? path.substring(dot + 1) : "md");
        Object aliases = fields.containsKey("aliases") ? fields.get("aliases") : fields.get("alias");
        file.put("aliases", aliases == null ? new ArrayList<>() : new ArrayList<>(DqlValue.asList(aliases)));
        file.put("day", day());
        file.put("frontmatter", new LinkedHashMap<>(frontmatter));
        return file;
    }

    private static Object dayOf(Object timestamp) {
        Object date = DqlValue.asDate(timestamp);
        if (date instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        return date;
    }

    @Override
    public String toString() {
        return title;
    }
}
