package com.example.jylos.plugin.builtin.dataview;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * A link value: a reference to another note, optionally to a heading or block in it and with
 * a display alias.
 *
 * <p>Links are first-class values in DQL: they can be compared, sorted, stored in frontmatter
 * lists and rendered as clickable anchors. {@code target} is the note as written (no
 * heading), matching how Jylos resolves wiki-links everywhere else.</p>
 *
 * @param target  the note this link points at
 * @param alias   what follows {@code |}, or {@code null}
 * @param embed   whether it is drawn embedded ({@code ![[Note]]} or {@code embed(link)})
 * @param subpath the heading or block id after {@code #} (without {@code ^}), or {@code null}
 * @param block   whether {@code subpath} is a block id ({@code #^id}) rather than a heading
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
record Link(String target, String alias, boolean embed, String subpath, boolean block) {

    Link {
        target = target == null ? "" : target.trim();
        alias = alias == null || alias.isBlank() ? null : alias.trim();
        subpath = subpath == null || subpath.isBlank() ? null : subpath.trim();
        block = block && subpath != null;
    }

    /** A link to a note shown as {@code display}; a display equal to the note is no alias. */
    Link(String target, String display) {
        this(target, display == null || display.trim().equals(target == null ? "" : target.trim()) ? null : display,
                false, null, false);
    }

    Link(String target, String display, boolean embed) {
        this(target, display == null || display.trim().equals(target == null ? "" : target.trim()) ? null : display,
                embed, null, false);
    }

    static Link to(String target) {
        return new Link(target, null);
    }

    /**
     * Reads what is inside {@code [[…]]}: {@code Note}, {@code Note|Alias},
     * {@code Note#Heading}, {@code Note#^block}, with {@code \|} as a literal bar.
     */
    static Link parse(String inner, boolean embed) {
        String text = inner == null ? "" : inner;
        int bar = -1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '|' && (i == 0 || text.charAt(i - 1) != '\\')) {
                bar = i;
                break;
            }
        }
        String path = (bar >= 0 ? text.substring(0, bar) : text).replace("\\|", "|");
        String alias = bar >= 0 ? text.substring(bar + 1).replace("\\|", "|") : null;
        String subpath = null;
        boolean block = false;
        int hash = path.indexOf('#');
        if (hash >= 0) {
            subpath = path.substring(hash + 1).trim();
            path = path.substring(0, hash);
            if (subpath.startsWith("^")) {
                block = true;
                subpath = subpath.substring(1);
            }
        }
        return new Link(path, alias, embed, subpath, block);
    }

    /** Same link, drawn embedded or not. */
    Link withEmbed(boolean embedded) {
        return new Link(target, alias, embedded, subpath, block);
    }

    /** What the reader sees: the alias, else the note. */
    String display() {
        return alias != null ? alias : target;
    }

    /** {@code file}, {@code header} or {@code block}. */
    String type() {
        return subpath == null ? "file" : block ? "block" : "header";
    }

    /** {@code meta(link)}: its parts, as an object. */
    Map<String, Object> meta() {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("display", alias);
        meta.put("embed", embed);
        meta.put("path", target);
        meta.put("subpath", subpath);
        meta.put("type", type());
        return meta;
    }

    /** Renders the anchor format the Jylos preview already intercepts for note opening. */
    String toHtml() {
        String sub = subpath == null ? "" : " data-subpath=\"" + Html.escape(block ? "^" + subpath : subpath) + "\"";
        return "<a class=\"wikilink\" href=\"jylos://open-note/" + encode(target)
                + "\" data-target=\"" + Html.escape(target) + "\"" + sub
                + ">" + Html.escape(display()) + "</a>";
    }

    /**
     * Mirrors {@code WikiLinkResolver.encodeTitle}: the preview's click handler reads the
     * note title from {@code data-target}, but the href must still be a well-formed URL
     * so the WebView does not mangle it before the handler runs.
     */
    private static String encode(String title) {
        return title.replace(" ", "%20")
                .replace("#", "%23")
                .replace("&", "%26")
                .replace("\"", "%22")
                .replace("'", "%27");
    }

    /**
     * Orders by note (ignoring case), then a link to the whole note before one to a part of
     * it, then by heading or block.
     */
    int compareTo(Link other) {
        int byTarget = target.compareToIgnoreCase(other.target);
        if (byTarget != 0) {
            return byTarget;
        }
        if (!Objects.equals(subpath, other.subpath)) {
            if (subpath == null) {
                return -1;
            }
            if (other.subpath == null) {
                return 1;
            }
            int bySubpath = subpath.compareToIgnoreCase(other.subpath);
            if (bySubpath != 0) {
                return bySubpath;
            }
        }
        return Boolean.compare(block, other.block);
    }

    /** Same note (ignoring case), same heading or block; the alias and embedding do not count. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Link link && compareTo(link) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(target.toLowerCase(Locale.ROOT),
                subpath == null ? null : subpath.toLowerCase(Locale.ROOT), block);
    }

    @Override
    public String toString() {
        return display();
    }
}
