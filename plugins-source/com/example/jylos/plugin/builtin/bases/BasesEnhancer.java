package com.example.jylos.plugin.builtin.bases;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.PreviewContext;
import com.example.jylos.plugin.PreviewEnhancer;

/**
 * Draws the bases of a note in the reading view: each <code>```base</code> block, which the
 * Markdown renderer has already made a code block, is replaced by the base's views.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesEnhancer implements PreviewEnhancer {

    private static final Pattern BLOCK = Pattern.compile(
            "<pre><code class=\"language-base\">(.*?)</code></pre>", Pattern.DOTALL);

    /** Draws one base for a note: its YAML, the note, whether the theme is dark. */
    @FunctionalInterface
    interface Drawer {
        String draw(String yaml, Note note, boolean dark);
    }

    private final Drawer drawer;

    BasesEnhancer(Drawer drawer) {
        this.drawer = drawer;
    }

    @Override
    public String getHeadInjections() {
        return "";
    }

    @Override
    public String transformHtml(PreviewContext context, String html) {
        if (html == null || !html.contains("class=\"language-base\"")) {
            return html;
        }
        Note note = context == null ? null : context.note();
        boolean dark = context != null && context.darkTheme();
        Matcher block = BLOCK.matcher(html);
        StringBuilder out = new StringBuilder();
        boolean drawn = false;
        while (block.find()) {
            String yaml = unescape(block.group(1));
            block.appendReplacement(out, Matcher.quoteReplacement(drawer.draw(yaml, note, dark)));
            drawn = true;
        }
        block.appendTail(out);
        return drawn ? BasesRenderer.styles(dark) + out : html;
    }

    static String unescape(String html) {
        return html.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&#x27;", "'").replace("&amp;", "&");
    }
}
