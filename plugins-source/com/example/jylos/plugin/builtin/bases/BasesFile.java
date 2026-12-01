package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A file of the vault as a base sees it: its path and what the vault knows of it. A note has
 * its properties, tags and links; another file (an image, a PDF) has none of them.
 *
 * @param id         the note's id in the vault
 * @param path       its path from the vault's root, with its extension ({@code Libros/Dune.md})
 * @param properties its properties, already values of the language ({@link BasesValues#fromProperty})
 * @param tags       its tags, from its properties and its text, without {@code #}
 * @param links      the links it has, in its text and its properties
 * @param ctime      when it was created, or {@code null}
 * @param mtime      when it was last changed, or {@code null}
 * @param size       its size in bytes, or {@code -1} when not known
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
record BasesFile(String id, String path, Map<String, Object> properties, List<String> tags,
        List<BasesLink> links, LocalDateTime ctime, LocalDateTime mtime, long size) {

    BasesFile {
        path = path == null ? "" : path.replace('\\', '/');
        properties = properties == null ? Map.of() : properties;
        tags = tags == null ? List.of() : tags;
        links = links == null ? List.of() : links;
    }

    /** {@code Dune.md}. */
    String name() {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** {@code Dune}. */
    String basename() {
        String name = name();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /** {@code md}. */
    String ext() {
        String name = name();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1) : "";
    }

    /** {@code Libros}; {@code /} for the vault's root. */
    String folder() {
        int slash = path.lastIndexOf('/');
        return slash > 0 ? path.substring(0, slash) : "/";
    }

    boolean isNote() {
        return ext().equalsIgnoreCase("md");
    }

    /** Whether {@code target} (a note name, or a path with or without {@code .md}) names it. */
    boolean isNamed(String target) {
        if (target == null) {
            return false;
        }
        String wanted = target.trim().replace('\\', '/');
        if (wanted.startsWith("/")) {
            wanted = wanted.substring(1);
        }
        if (wanted.equalsIgnoreCase(path)) {
            return true;
        }
        if (isNote() && wanted.equalsIgnoreCase(path.substring(0, path.length() - 3))) {
            return true;
        }
        return !wanted.contains("/") && (wanted.equalsIgnoreCase(basename()) || wanted.equalsIgnoreCase(name()));
    }

    /** {@code inFolder}: in that folder or one inside it. */
    boolean inFolder(String folder) {
        String wanted = folder == null ? "" : folder.trim().replace('\\', '/');
        while (wanted.startsWith("/")) {
            wanted = wanted.substring(1);
        }
        while (wanted.endsWith("/")) {
            wanted = wanted.substring(0, wanted.length() - 1);
        }
        if (wanted.isEmpty()) {
            return true;
        }
        String own = folder().equals("/") ? "" : folder();
        String lowerOwn = own.toLowerCase(Locale.ROOT);
        String lowerWanted = wanted.toLowerCase(Locale.ROOT);
        return lowerOwn.equals(lowerWanted) || lowerOwn.startsWith(lowerWanted + "/");
    }

    /** {@code hasTag}: that tag or one nested in it ({@code libro} matches {@code libro/ficción}). */
    boolean hasTag(String tag) {
        if (tag == null) {
            return false;
        }
        String wanted = tag.trim();
        if (wanted.startsWith("#")) {
            wanted = wanted.substring(1);
        }
        String lower = wanted.toLowerCase(Locale.ROOT);
        for (String own : tags) {
            String ownLower = own.toLowerCase(Locale.ROOT);
            if (ownLower.equals(lower) || ownLower.startsWith(lower + "/")) {
                return true;
            }
        }
        return false;
    }

    /** A property by name, as written or, failing that, ignoring case. */
    Object property(String name) {
        if (properties.containsKey(name)) {
            return properties.get(name);
        }
        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    boolean hasProperty(String name) {
        if (properties.containsKey(name)) {
            return true;
        }
        for (String key : properties.keySet()) {
            if (key.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return basename();
    }
}
