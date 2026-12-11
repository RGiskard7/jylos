package com.example.jylos.plugin.builtin.bases;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A link value: to a note or file of the vault ({@code [[Note]]}, {@code link("Note")},
 * {@code file.asLink()}), or to a web address ({@code link("https://…")}, a URL).
 *
 * @param target  what the link points at, as written: a note name or path, or the URL
 * @param display the text shown for it, or {@code null} for the target's own
 * @param url     whether it points at a web address rather than the vault
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
record BasesLink(String target, String display, boolean url) {

    private static final Pattern WIKI = Pattern.compile("!?\\[\\[([^\\]|#]*)(?:#[^\\]|]*)?(?:\\|([^\\]]*))?\\]\\]");

    BasesLink {
        target = target == null ? "" : target.trim();
        display = display == null || display.isBlank() ? null : display;
    }

    /** {@code [[Note]]} or {@code [[Note|Alias]]} as the whole text; null when it is not one. */
    static BasesLink parseWiki(String text) {
        if (text == null) {
            return null;
        }
        Matcher match = WIKI.matcher(text.trim());
        if (!match.matches()) {
            return null;
        }
        return new BasesLink(match.group(1), match.group(2), false);
    }

    /** {@code link(path, display)}: a URL when it is one, a wiki-link text read, else a path. */
    static BasesLink of(String path, String display) {
        String text = path == null ? "" : path.trim();
        if (text.matches("(?i)[a-z][a-z0-9+.-]*://.*") || text.toLowerCase(Locale.ROOT).startsWith("mailto:")) {
            return new BasesLink(text, display, true);
        }
        BasesLink wiki = parseWiki(text);
        if (wiki != null) {
            return new BasesLink(wiki.target(), display != null ? display : wiki.display(), false);
        }
        return new BasesLink(text, display, false);
    }

    /** The note name it points at: the target without folders or {@code .md}. */
    String name() {
        String name = target.substring(target.lastIndexOf('/') + 1);
        return name.toLowerCase(Locale.ROOT).endsWith(".md") ? name.substring(0, name.length() - 3) : name;
    }

    /** Whether it points at the same thing as {@code other}: a link, a file, or a path text. */
    boolean sameTarget(Object other) {
        if (other instanceof BasesLink link) {
            return url == link.url && (url ? target.equals(link.target) : name().equalsIgnoreCase(link.name()));
        }
        if (other instanceof BasesFile file) {
            return !url && file.isNamed(target);
        }
        if (other instanceof String text) {
            BasesLink link = of(text, null);
            return sameTarget(link);
        }
        return false;
    }

    @Override
    public String toString() {
        return display != null ? display : url ? target : name();
    }
}
