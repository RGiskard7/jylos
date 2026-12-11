package com.example.jylos.service;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.util.CanvasModel;
import com.example.jylos.util.WikiLinkResolver;

/**
 * What a note or a canvas says once files of the vault were renamed or moved: each of its links
 * that no longer reaches the file it reached points to it again. Only links to a file that
 * moved, or the links of a file that moved itself, change; each is written as it was: by name
 * when the name still finds the file from there (with the folder otherwise), as a path, or
 * relative ({@code ./}, {@code ../}), with or without {@code .md}, keeping its section, its
 * block, its text, whether it embeds, and in a Markdown link its encoding or angle brackets.
 * Links in code are not links. Pure text work, no storage.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class LinkUpdates {

    /** {@code [[target#section|text]]}: the target is group 1. */
    private static final Pattern WIKI = Pattern.compile("\\[\\[([^\\[\\]|#\\n]*)(#[^\\[\\]|\\n]*)?(\\|[^\\[\\]\\n]*)?\\]\\]");
    /** {@code [text](destination)}, an image too: the destination is group 1. */
    private static final Pattern MARKDOWN = Pattern.compile("\\[[^\\[\\]\\n]*\\]\\(([^()\\n]+)\\)");

    private LinkUpdates() {
    }

    /**
     * The vault before and after the moves: where links pointed and where they point now.
     *
     * @param moves old path to new path of each file that moved
     */
    public record Vault(LinkResolver before, LinkResolver after, Map<String, String> moves, Map<String, String> back) {

        /**
         * The vault whose files are now at {@code pathsAfter} (vault paths, with extension),
         * with {@code aliasesAfter} (alias to path), after {@code moves} (old path to new).
         */
        public static Vault of(Collection<String> pathsAfter, Map<String, String> aliasesAfter,
                Map<String, String> moves) {
            Map<String, String> back = new HashMap<>();
            moves.forEach((from, to) -> back.put(to, from));
            List<LinkResolver.Entry> after = new ArrayList<>();
            List<LinkResolver.Entry> before = new ArrayList<>();
            for (String path : pathsAfter) {
                after.add(entry(path));
                before.add(entry(back.getOrDefault(path, path)));
            }
            Map<String, String> aliasesBefore = new HashMap<>();
            aliasesAfter.forEach((alias, path) -> aliasesBefore.put(alias, back.getOrDefault(path, path)));
            return new Vault(new LinkResolver(before, aliasesBefore), new LinkResolver(after, aliasesAfter),
                    Map.copyOf(moves), Map.copyOf(back));
        }

        private static LinkResolver.Entry entry(String path) {
            return new LinkResolver.Entry(path, path.toLowerCase(Locale.ROOT).endsWith(".md"));
        }

        /** Where the file now at {@code path} was before the moves. */
        public String formerPath(String path) {
            return back.getOrDefault(path, path);
        }
    }

    /**
     * {@code text}, written in the file now at {@code source}, with its links pointed back to
     * the files they reached; the very same string when none changes.
     */
    public static String rewriteMarkdown(String text, String source, Vault vault) {
        if (text == null || text.isEmpty() || vault.moves().isEmpty()) {
            return text;
        }
        BitSet code = WikiLinkResolver.codeRanges(text);
        List<int[]> spans = new ArrayList<>();
        List<String> replacements = new ArrayList<>();

        Matcher wiki = WIKI.matcher(text);
        while (wiki.find()) {
            String target = wiki.group(1).strip();
            if (code.get(wiki.start()) || target.isEmpty()) {
                continue;
            }
            updated(target, source, vault).ifPresent(link -> {
                spans.add(new int[] {wiki.start(1), wiki.end(1)});
                replacements.add(link);
            });
        }

        Matcher markdown = MARKDOWN.matcher(text);
        while (markdown.find()) {
            if (code.get(markdown.start())) {
                continue;
            }
            String destination = markdown.group(1);
            boolean angled = destination.startsWith("<") && destination.endsWith(">");
            int start = markdown.start(1) + (angled ? 1 : 0);
            String written = angled ? destination.substring(1, destination.length() - 1) : destination;
            if (!angled && written.indexOf(' ') >= 0) {
                written = written.substring(0, written.indexOf(' ')); // [x](path "title")
            }
            int hash = written.indexOf('#');
            String path = hash >= 0 ? written.substring(0, hash) : written;
            if (path.isBlank() || path.contains("://") || path.startsWith("mailto:") || path.startsWith("jylos:")) {
                continue;
            }
            String target = WikiLinkResolver.urlDecode(path);
            updated(target, source, vault).ifPresent(link -> {
                spans.add(new int[] {start, start + path.length()});
                replacements.add(angled ? link : link.replace(" ", "%20"));
            });
        }

        if (spans.isEmpty()) {
            return text;
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < spans.size(); i++) {
            order.add(i);
        }
        order.sort((a, b) -> Integer.compare(spans.get(b)[0], spans.get(a)[0]));
        StringBuilder out = new StringBuilder(text);
        for (int i : order) {
            out.replace(spans.get(i)[0], spans.get(i)[1], replacements.get(i));
        }
        return out.toString();
    }

    /**
     * The canvas {@code json}, now at {@code source}, with its cards, its groups' backgrounds
     * and the links of its text cards pointed to where their files went (everything else as
     * it was); the very same string when nothing changes.
     */
    public static String rewriteCanvas(String json, String source, Vault vault) {
        if (json == null || json.isBlank() || vault.moves().isEmpty()) {
            return json;
        }
        CanvasModel.Document doc = CanvasModel.Document.parse(json);
        boolean changed = false;
        for (CanvasModel.CanvasNode node : doc.nodes()) {
            switch (node.type()) {
                case "file" -> {
                    String to = vault.moves().get(node.file());
                    if (to != null) {
                        doc.setNodeFile(node.id(), to);
                        changed = true;
                    }
                }
                case "group" -> {
                    String to = vault.moves().get(node.background());
                    if (to != null) {
                        doc.setGroupBackground(node.id(), to, node.backgroundStyle());
                        changed = true;
                    }
                }
                case "text" -> {
                    String text = rewriteMarkdown(node.text(), source, vault);
                    if (!text.equals(node.text())) {
                        doc.setNodeText(node.id(), text);
                        changed = true;
                    }
                }
                default -> {
                }
            }
        }
        return changed ? doc.toJson() : json;
    }

    /** The link to write in place of {@code target}, when it no longer reaches its file. */
    private static Optional<String> updated(String target, String source, Vault vault) {
        String sourceBefore = vault.formerPath(source);
        Optional<String> reached = vault.before().resolve(target, sourceBefore);
        if (reached.isEmpty()) {
            return Optional.empty();
        }
        String was = reached.get();
        if (!vault.moves().containsKey(was) && !vault.moves().containsKey(sourceBefore)) {
            return Optional.empty(); // neither moved: whatever it reaches now is not ours to change
        }
        String now = vault.moves().getOrDefault(was, was);
        if (vault.after().resolve(target, source).filter(now::equals).isPresent()) {
            return Optional.empty();
        }
        return Optional.of(linkTo(now, target, source, vault.after()));
    }

    /** How {@code target} is written when it is to reach {@code path} from {@code source}. */
    private static String linkTo(String path, String target, String source, LinkResolver after) {
        boolean note = path.toLowerCase(Locale.ROOT).endsWith(".md");
        String written = note && !target.toLowerCase(Locale.ROOT).endsWith(".md")
                ? path.substring(0, path.length() - 3) : path;
        if (target.startsWith("./") || target.startsWith("../")) {
            return relative(LinkResolver.dirname(source), written);
        }
        if (target.contains("/")) {
            return written;
        }
        String name = LinkResolver.basename(written);
        return after.resolve(name, source).filter(path::equals).isPresent() ? name : written;
    }

    /** {@code path} (from the vault's root) as seen from the folder {@code from}. */
    private static String relative(String from, String path) {
        List<String> base = from.isEmpty() ? List.of() : List.of(from.split("/"));
        List<String> parts = List.of(path.split("/"));
        int common = 0;
        while (common < base.size() && common < parts.size() - 1 && base.get(common).equals(parts.get(common))) {
            common++;
        }
        StringBuilder out = new StringBuilder();
        for (int i = common; i < base.size(); i++) {
            out.append("../");
        }
        if (out.isEmpty()) {
            out.append("./");
        }
        out.append(String.join("/", parts.subList(common, parts.size())));
        return out.toString();
    }
}
