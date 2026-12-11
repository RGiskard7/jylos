package com.example.jylos.plugin.builtin.bases;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;
import com.example.jylos.service.LinkIndex;
import com.example.jylos.service.NoteService;
import com.example.jylos.service.TagService;

/**
 * The vault as bases see it: every file with its properties, tags and links, read from what
 * the app already knows of each note and kept until the note changes.
 *
 * <p>A note's tags and links written in its text come from a summary of the text the storage
 * keeps with the note ({@link NoteService#derived}), so a base does not read every file each
 * time it is drawn.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesIndex implements BasesSource {

    /** Names the summary of a note's text and the rules it was made with. */
    static final String SUMMARY_KEY = "bases@1";

    private static final Pattern WIKI_LINK = Pattern.compile("(!?)\\[\\[([^\\]|#\\n]+)(?:#[^\\]|\\n]*)?(?:\\|[^\\]\\n]*)?\\]\\]");

    private record Cached(String modified, BasesFile file) {
    }

    private final NoteService notes;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private volatile List<BasesFile> files;
    private volatile Map<String, BasesFile> byId;
    private volatile Map<String, List<BasesFile>> backlinks;
    private volatile LinkIndex links;
    /** Counts the changes to the vault: a build a change overtook is not kept. */
    private final AtomicLong generation = new AtomicLong();
    private final Object buildLock = new Object();

    BasesIndex(NoteService notes) {
        this.notes = Objects.requireNonNull(notes, "notes");
    }

    @Override
    public List<BasesFile> files() {
        List<BasesFile> current = files;
        if (current != null) {
            return current;
        }
        // One build at a time: a base drawn while the vault is being read waits for it.
        synchronized (buildLock) {
            current = files;
            if (current != null) {
                return current;
            }
            long seen = generation.get();
            Map<String, BasesFile> ids = new HashMap<>();
            current = build(ids);
            if (generation.get() == seen) {
                byId = ids;
                files = current;
            }
            return current;
        }
    }

    /**
     * Reads the vault in the background when it has a base file, so the first base drawn does
     * not wait for it.
     *
     * @return the thread reading it, or {@code null} when there is nothing to read it for
     */
    Thread warm() {
        boolean bases = false;
        try {
            for (Note note : notes.getAllNotes()) {
                if (note != null && note.getId() != null && !note.isDeleted()
                        && note.getId().toLowerCase(Locale.ROOT).endsWith(".base")) {
                    bases = true;
                    break;
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
        if (!bases) {
            return null;
        }
        Thread reader = new Thread(() -> {
            try {
                files();
            } catch (RuntimeException e) {
                // Read again when a base is drawn.
            }
        }, "bases-index");
        reader.setDaemon(true);
        reader.setPriority(Thread.MIN_PRIORITY);
        reader.start();
        return reader;
    }

    /** Whether the vault has been read since it last changed. */
    boolean built() {
        return files != null;
    }

    /** Forgets one note, read again the next time a base is drawn. */
    void invalidate(String id) {
        if (id != null) {
            cache.remove(id);
        }
        forgetVault();
    }

    /** Forgets every note. */
    void clear() {
        cache.clear();
        forgetVault();
    }

    private void forgetVault() {
        generation.incrementAndGet();
        files = null;
        byId = null;
        backlinks = null;
        links = null;
    }

    @Override
    public BasesFile resolve(BasesLink link, BasesFile from) {
        if (link == null || link.url()) {
            return null;
        }
        files();
        Map<String, BasesFile> ids = byId;
        try {
            Optional<String> id = linkIndex().resolveId(link.target(), from == null ? null : from.id());
            if (id.isPresent() && ids != null && ids.containsKey(id.get())) {
                return ids.get(id.get());
            }
        } catch (RuntimeException e) {
            // Fall back to the names below.
        }
        for (BasesFile file : files()) {
            if (file.isNamed(link.target())) {
                return file;
            }
        }
        return null;
    }

    @Override
    public List<BasesFile> backlinks(BasesFile file) {
        Map<String, List<BasesFile>> current = backlinks;
        if (current == null) {
            current = new HashMap<>();
            for (BasesFile source : files()) {
                Set<String> seen = new LinkedHashSet<>();
                for (BasesLink link : source.links()) {
                    BasesFile target = resolve(link, source);
                    if (target != null && target != source && seen.add(target.path())) {
                        current.computeIfAbsent(target.path(), ignored -> new ArrayList<>()).add(source);
                    }
                }
            }
            backlinks = current;
        }
        return current.getOrDefault(file.path(), List.of());
    }

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    @Override
    public boolean spanish() {
        return Locale.getDefault().getLanguage().equals("es");
    }

    /** The file of {@code note} for {@code this}: from the index, else read from the note itself. */
    BasesFile fileFor(Note note) {
        if (note == null || note.getId() == null) {
            return null;
        }
        files();
        Map<String, BasesFile> ids = byId;
        if (ids != null && ids.containsKey(note.getId())) {
            return ids.get(note.getId());
        }
        try {
            return read(note, note);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private LinkIndex linkIndex() {
        LinkIndex current = links;
        if (current == null) {
            current = notes.linkIndex();
            links = current;
        }
        return current;
    }

    private List<BasesFile> build(Map<String, BasesFile> ids) {
        List<BasesFile> built = new ArrayList<>();
        for (Note listed : notes.getAllNotes()) {
            if (listed == null || listed.getId() == null || listed.isDeleted() || listed.isPrivate()) {
                continue;
            }
            String id = listed.getId();
            Cached cached = cache.get(id);
            if (cached != null && Objects.equals(cached.modified(), listed.getModifiedDate())) {
                built.add(cached.file());
                ids.put(id, cached.file());
                continue;
            }
            try {
                Note full = listed.isMetadataComplete() ? listed : notes.getNoteById(id).orElse(listed);
                BasesFile file = read(listed, full);
                cache.put(id, new Cached(listed.getModifiedDate(), file));
                built.add(file);
                ids.put(id, file);
            } catch (RuntimeException e) {
                // One note the app cannot read (properties of an odd shape) is left out; the
                // rest of the vault stays in every base.
            }
        }
        return List.copyOf(built);
    }

    private BasesFile read(Note listed, Note full) {
        String id = full.getId();
        String path = pathOf(full);
        boolean note = path.toLowerCase(Locale.ROOT).endsWith(".md");

        Map<String, Object> properties = new LinkedHashMap<>();
        Set<String> tags = new LinkedHashSet<>();
        List<BasesLink> fileLinks = new ArrayList<>();
        if (note) {
            for (Map.Entry<String, Object> entry : notes.properties(full).entrySet()) {
                Object value = BasesValues.fromProperty(entry.getValue());
                properties.put(entry.getKey(), value);
                if (entry.getKey().equalsIgnoreCase("tags") || entry.getKey().equalsIgnoreCase("tag")) {
                    addTags(tags, value);
                }
                collectLinks(fileLinks, value);
            }
            List<Tag> noteTags = full.getTags();
            if (noteTags != null) {
                for (Tag tag : noteTags) {
                    if (tag != null && tag.getTitle() != null) {
                        addTag(tags, tag.getTitle());
                    }
                }
            }
            String summary = summary(listed, full);
            List<String> targets = full.getLinkTargets();
            for (String line : summary.split("\n")) {
                if (line.startsWith("#")) {
                    addTag(tags, line.substring(1));
                } else if (line.startsWith("[[") && (targets == null || targets.isEmpty())) {
                    fileLinks.add(new BasesLink(line.substring(2), null, false));
                }
            }
            if (targets != null) {
                for (String target : targets) {
                    fileLinks.add(new BasesLink(target, null, false));
                }
            }
        }

        return new BasesFile(id, path, properties, List.copyOf(tags), dedupe(fileLinks),
                date(full.getCreatedDate()), date(full.getModifiedDate()), size(id, full));
    }

    /** The tags and links written in the note's text, one per line ({@code #tag}, {@code [[target}). */
    private String summary(Note listed, Note full) {
        try {
            Optional<String> kept = notes.derived(listed, SUMMARY_KEY, BasesIndex::summarize);
            if (kept.isPresent()) {
                return kept.get();
            }
        } catch (RuntimeException e) {
            // Worked out from the note held below.
        }
        return summarize(full.getContent());
    }

    static String summarize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder summary = new StringBuilder();
        for (String tag : TagService.inlineTagsOf(text)) {
            summary.append('#').append(tag).append('\n');
        }
        Matcher link = WIKI_LINK.matcher(text);
        while (link.find()) {
            if (link.group(1).isEmpty()) {
                summary.append("[[").append(link.group(2).trim()).append('\n');
            }
        }
        return summary.toString();
    }

    private String pathOf(Note note) {
        try {
            String path = linkIndex().pathOf(note.getId());
            if (path != null && !path.isBlank()) {
                return path;
            }
        } catch (RuntimeException e) {
            // The id below.
        }
        String id = note.getId();
        if (id.contains(".")) {
            return id;
        }
        return (note.getTitle() == null ? id : note.getTitle()) + ".md";
    }

    private long size(String id, Note full) {
        try {
            Optional<Path> file = notes.getNoteFilePath(id);
            if (file.isPresent() && Files.isRegularFile(file.get())) {
                return Files.size(file.get());
            }
        } catch (IOException | RuntimeException e) {
            // The text's size below.
        }
        String content = full.getContent();
        return content == null ? -1 : content.getBytes(StandardCharsets.UTF_8).length;
    }

    private static LocalDateTime date(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        LocalDateTime date = BasesValues.parseDate(text);
        if (date == null && text.length() > 19) {
            date = BasesValues.parseDate(text.substring(0, 19));
        }
        if (date == null && text.length() >= 10) {
            date = BasesValues.parseDate(text.substring(0, 10));
        }
        return date;
    }

    private static void addTags(Set<String> tags, Object value) {
        if (value instanceof List<?> list) {
            for (Object element : list) {
                addTags(tags, element);
            }
        } else if (value instanceof String text) {
            for (String part : text.split("[,\\s]+")) {
                addTag(tags, part);
            }
        }
    }

    private static void addTag(Set<String> tags, String tag) {
        String clean = tag == null ? "" : tag.trim();
        while (clean.startsWith("#")) {
            clean = clean.substring(1);
        }
        if (clean.isEmpty()) {
            return;
        }
        for (String own : tags) {
            if (own.equalsIgnoreCase(clean)) {
                return;
            }
        }
        tags.add(clean);
    }

    private static void collectLinks(List<BasesLink> links, Object value) {
        if (value instanceof BasesLink link && !link.url()) {
            links.add(link);
        } else if (value instanceof List<?> list) {
            for (Object element : list) {
                collectLinks(links, element);
            }
        }
    }

    private static List<BasesLink> dedupe(List<BasesLink> links) {
        List<BasesLink> unique = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (BasesLink link : links) {
            if (seen.add(link.target().toLowerCase(Locale.ROOT))) {
                unique.add(link);
            }
        }
        return List.copyOf(unique);
    }
}
