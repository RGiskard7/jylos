package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

import com.example.jylos.plugin.builtin.bases.BasesValues.Html;
import com.example.jylos.plugin.builtin.bases.BasesValues.Icon;
import com.example.jylos.plugin.builtin.bases.BasesValues.Image;

/**
 * The HTML of a base: each view as a table or a list, under tabs to switch between them when
 * there are several. The tabs are radio buttons and CSS, so they work where a page runs no
 * scripts (the reading view) and in Live Preview alike.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesRenderer {

    /** Draws Markdown as the note around the base would: images, embeds, formatting. */
    @FunctionalInterface
    interface Cells {
        String markdown(String markdown);
    }

    /** The most views a base switches between with tabs; more are drawn but not reachable. */
    static final int MAX_VIEWS = 12;

    private static final AtomicInteger INSTANCES = new AtomicInteger();

    private static final Pattern MARKDOWN_SIGNS = Pattern.compile("[*_`~=$!\\[\\]#\\n]");

    private BasesRenderer() {
    }

    /** One entry per view: its result, or the error it gave. */
    record Drawn(BaseSpec.View view, BasesResult result, String error) {
    }

    static String render(BaseSpec spec, List<Drawn> views, Cells cells) {
        return render(spec, views, cells, 0, null);
    }

    /**
     * @param selected  the view shown first when there are tabs
     * @param tabAction the link each tab tells the plugin it was chosen with, by index, or {@code null}
     */
    static String render(BaseSpec spec, List<Drawn> views, Cells cells, int selected, IntFunction<String> tabAction) {
        StringBuilder out = new StringBuilder("<div class=\"bases\" data-jylos-interactive=\"true\">");
        if (views.size() == 1) {
            Drawn only = views.get(0);
            out.append("<div class=\"bases-head\">");
            if (only.view().name() != null) {
                out.append("<span class=\"bases-title\">").append(escape(only.view().name())).append("</span>");
            }
            out.append(count(only)).append("</div>");
            view(out, spec, only, cells);
        } else {
            String group = "bases-" + INSTANCES.incrementAndGet();
            int shown = Math.min(views.size(), MAX_VIEWS);
            for (int i = 0; i < shown; i++) {
                out.append("<input type=\"radio\" class=\"bases-pick bases-pick-").append(i).append("\" name=\"")
                        .append(group).append("\" id=\"").append(group).append('-').append(i).append('"')
                        .append(i == selected ? " checked" : "").append('>');
            }
            out.append("<div class=\"bases-tabs\">");
            for (int i = 0; i < shown; i++) {
                Drawn drawn = views.get(i);
                String name = drawn.view().name() != null ? drawn.view().name()
                        : BasesPlugin.tr("view.untitled", "View") + " " + (i + 1);
                out.append("<label class=\"bases-tab bases-tab-").append(i).append("\" for=\"").append(group)
                        .append('-').append(i).append('"');
                if (tabAction != null) {
                    out.append(" data-jylos-action=\"").append(escape(tabAction.apply(i))).append('"');
                }
                out.append('>').append(escape(name)).append("</label>");
            }
            out.append("</div><div class=\"bases-views\">");
            for (int i = 0; i < shown; i++) {
                out.append("<div class=\"bases-view bases-view-").append(i).append("\">");
                out.append("<div class=\"bases-head\">").append(count(views.get(i))).append("</div>");
                view(out, spec, views.get(i), cells);
                out.append("</div>");
            }
            out.append("</div>");
        }
        return out.append("</div>").toString();
    }

    private static String count(Drawn drawn) {
        if (drawn.result() == null) {
            return "";
        }
        int size = drawn.result().size();
        String label = size == 1 ? BasesPlugin.tr("count.one", "1 result")
                : BasesPlugin.tr("count.many", "{0} results").replace("{0}", Integer.toString(size));
        return "<span class=\"bases-count\">" + escape(label) + "</span>";
    }

    private static void view(StringBuilder out, BaseSpec spec, Drawn drawn, Cells cells) {
        if (drawn.error() != null) {
            out.append(error(drawn.error()));
            return;
        }
        BasesResult result = drawn.result();
        if (result.size() == 0) {
            out.append("<div class=\"bases-empty\">").append(escape(BasesPlugin.tr("empty", "No files match.")))
                    .append("</div>");
            return;
        }
        String type = drawn.view().type();
        boolean list = type.equalsIgnoreCase("list");
        if (!list && !type.equalsIgnoreCase("table")) {
            out.append("<div class=\"bases-note\">")
                    .append(escape(BasesPlugin.tr("view.asTable", "The {0} view is shown as a table.")
                            .replace("{0}", type)))
                    .append("</div>");
        }
        for (BasesResult.Group group : result.groups()) {
            if (result.grouped()) {
                String key = BasesValues.isEmpty(group.key()) ? BasesPlugin.tr("group.none", "No value")
                        : null;
                out.append("<div class=\"bases-group-header\"><span class=\"bases-group-key\">")
                        .append(key != null ? escape(key) : html(group.key(), cells))
                        .append("</span><span class=\"bases-group-count\">").append(group.rows().size())
                        .append("</span></div>");
            }
            if (list) {
                list(out, result, group);
            } else {
                table(out, spec, result, group, result.grouped() ? group.summaries() : result.summaries(),
                        result.grouped(), cells);
            }
        }
    }

    private static void table(StringBuilder out, BaseSpec spec, BasesResult result, BasesResult.Group group,
            Map<String, Object> summaries, boolean summaryOnTop, Cells cells) {
        out.append("<table class=\"bases-table\"><thead><tr>");
        for (String column : result.columns()) {
            out.append("<th>").append(escape(spec.displayName(column))).append("</th>");
        }
        out.append("</tr>");
        if (summaryOnTop && !summaries.isEmpty()) {
            summaryRow(out, result, summaries, cells);
        }
        out.append("</thead><tbody>");
        for (BasesResult.Row row : group.rows()) {
            out.append("<tr>");
            for (String column : result.columns()) {
                out.append("<td>").append(cell(row, column, cells)).append("</td>");
            }
            out.append("</tr>");
        }
        out.append("</tbody>");
        if (!summaryOnTop && !summaries.isEmpty()) {
            out.append("<tfoot>");
            summaryRow(out, result, summaries, cells);
            out.append("</tfoot>");
        }
        out.append("</table>");
    }

    private static void summaryRow(StringBuilder out, BasesResult result, Map<String, Object> summaries,
            Cells cells) {
        out.append("<tr class=\"bases-summary\">");
        for (String column : result.columns()) {
            out.append("<td>");
            if (summaries.containsKey(column)) {
                String name = result.view().summaries().entrySet().stream()
                        .filter(entry -> column.equals(entry.getKey()) || column.equals("note." + entry.getKey())
                                || ("note." + column).equals(entry.getKey()))
                        .map(Map.Entry::getValue).findFirst().orElse("");
                out.append("<span class=\"bases-summary-name\">").append(escape(name)).append("</span> ")
                        .append("<span class=\"bases-summary-value\">").append(summary(summaries.get(column), cells))
                        .append("</span>");
            }
            out.append("</td>");
        }
        out.append("</tr>");
    }

    /** A summary: a number with two decimals at most, as an average or a deviation is read. */
    private static String summary(Object value, Cells cells) {
        if (value instanceof Double number && !number.isNaN() && !number.isInfinite()) {
            return escape(BasesValues.number(BasesValues.round(number, 2)));
        }
        return html(value, cells);
    }

    private static void list(StringBuilder out, BasesResult result, BasesResult.Group group) {
        out.append("<ul class=\"bases-list\">");
        for (BasesResult.Row row : group.rows()) {
            out.append("<li>");
            boolean first = true;
            for (String column : result.columns()) {
                Object value = row.cells().get(column);
                if (BasesValues.isEmpty(value) && !column.equals("file.name")) {
                    continue;
                }
                if (!first) {
                    out.append("<span class=\"bases-sep\"> · </span>");
                }
                out.append(cell(row, column, null));
                first = false;
            }
            out.append("</li>");
        }
        out.append("</ul>");
    }

    /** A cell: {@code file.name} is a link to the file, the rest their value. */
    private static String cell(BasesResult.Row row, String column, Cells cells) {
        if (column.equals("file.name") && row.cells().get(column) instanceof String) {
            return fileLink(row.file(), row.file().isNote() ? row.file().basename() : row.file().name());
        }
        return html(row.cells().get(column), cells);
    }

    /** The HTML of a value. */
    static String html(Object value, Cells cells) {
        if (value == null) {
            return "";
        }
        if (value instanceof BasesResult.CellError error) {
            return "<span class=\"bases-cell-error\">" + escape(error.message()) + "</span>";
        }
        if (value instanceof BasesFile file) {
            return fileLink(file, file.basename());
        }
        if (value instanceof BasesLink link) {
            if (link.url()) {
                return "<a class=\"external-link\" href=\"" + escape(link.target()) + "\">" + escape(link.toString())
                        + "</a>";
            }
            String target = link.target();
            if (target.toLowerCase(Locale.ROOT).endsWith(".md")) {
                target = target.substring(0, target.length() - 3);
            }
            return wikiLink(target, link.toString());
        }
        if (value instanceof Boolean bool) {
            return "<input type=\"checkbox\" disabled" + (bool ? " checked" : "") + ">";
        }
        if (value instanceof Html html) {
            return html.html();
        }
        if (value instanceof Image image) {
            String source = image.source();
            if (source.matches("(?i)(https?|data):.*")) {
                return "<img class=\"bases-image\" src=\"" + escape(source) + "\" alt=\"\">";
            }
            return cells != null ? unwrapParagraph(cells.markdown("![[" + source + "]]")) : escape(source);
        }
        if (value instanceof Icon icon) {
            return "<span class=\"bases-icon\">" + escape(icon.name()) + "</span>";
        }
        if (value instanceof List<?> list) {
            StringBuilder out = new StringBuilder();
            for (Object element : list) {
                if (out.length() > 0) {
                    out.append(", ");
                }
                out.append(html(element, cells));
            }
            return out.toString();
        }
        if (value instanceof String text && cells != null && MARKDOWN_SIGNS.matcher(text).find()) {
            return unwrapParagraph(cells.markdown(text.replace("<", "&lt;").replace(">", "&gt;")));
        }
        if (value instanceof LocalDateTime || value instanceof Double || value instanceof String) {
            return escape(BasesValues.text(value));
        }
        return escape(BasesValues.text(value));
    }

    private static String fileLink(BasesFile file, String display) {
        String path = file.path();
        String target = file.isNote() ? path.substring(0, path.length() - 3) : path;
        return wikiLink(target, display);
    }

    /** The anchor the reading view and Live Preview already open notes from. */
    private static String wikiLink(String target, String display) {
        return "<a class=\"wikilink\" href=\"jylos://open-note/" + encode(target) + "\" data-target=\""
                + escape(target) + "\">" + escape(display) + "</a>";
    }

    private static String encode(String title) {
        return title.replace(" ", "%20").replace("#", "%23").replace("&", "%26").replace("\"", "%22")
                .replace("'", "%27");
    }

    private static String unwrapParagraph(String html) {
        if (html == null) {
            return "";
        }
        String trimmed = html.strip();
        if (trimmed.startsWith("<p>") && trimmed.endsWith("</p>") && trimmed.indexOf("<p>", 3) < 0) {
            return trimmed.substring(3, trimmed.length() - 4);
        }
        return trimmed;
    }

    static String error(String message) {
        return "<div class=\"bases-error\"><div class=\"bases-error-title\">"
                + escape(BasesPlugin.tr("error.title", "This base cannot be shown")) + "</div><pre class=\"bases-error-detail\">"
                + escape(message) + "</pre></div>";
    }

    static String escape(String text) {
        return BasesEvaluator.escapeHtml(text == null ? "" : text);
    }

    /**
     * The styles of a base. Colours come from the theme's CSS variables, with the built-in
     * theme's (docs/BRAND.md) as a fallback where a page does not publish them.
     */
    static String styles(boolean dark) {
        String border = "var(--jylos-border, " + (dark ? "#33353d" : "#c6c9ce") + ")";
        String panel = "var(--jylos-panel, " + (dark ? "#1d1e23" : "#eef0f2") + ")";
        String muted = "var(--jylos-muted, " + (dark ? "#a4a7b0" : "#4a4d52") + ")";
        String accent = "var(--jylos-accent, #5563d6)";
        String errorBackground = dark ? "#3a2222" : "#fdf1f1";
        String errorBorder = dark ? "#7f3b3b" : "#e6b5b5";
        String errorText = dark ? "#ff8f8f" : "#b42318";
        StringBuilder css = new StringBuilder("<style>\n");
        css.append(".bases { margin: 1em 0; }\n");
        css.append(".bases-head { display: flex; align-items: baseline; gap: .8em; margin: .2em 0 .4em; }\n");
        css.append(".bases-title { font-weight: 650; }\n");
        css.append(".bases-count, .bases-group-count, .bases-summary-name, .bases-note { color: ").append(muted)
                .append("; font-size: .85em; }\n");
        css.append("table.bases-table { border-collapse: collapse; width: 100%; margin: .3em 0 .8em; font-size: .95em; }\n");
        css.append("table.bases-table th, table.bases-table td { border: 1px solid ").append(border)
                .append("; padding: 6px 10px; text-align: left; vertical-align: top; }\n");
        css.append("table.bases-table th { background: ").append(panel).append("; font-weight: 600; }\n");
        css.append("tr.bases-summary td { background: ").append(panel).append("; }\n");
        css.append("ul.bases-list { margin: .3em 0 .8em; padding-left: 1.4em; }\n");
        css.append("ul.bases-list li { margin: .2em 0; }\n");
        css.append(".bases-sep { color: ").append(muted).append("; }\n");
        css.append(".bases-group-header { display: flex; align-items: baseline; gap: .6em; margin: .9em 0 .2em; font-weight: 650; }\n");
        css.append(".bases-empty { color: ").append(muted).append("; font-style: italic; margin: .6em 0; }\n");
        css.append(".bases-cell-error { color: ").append(errorText).append("; font-size: .85em; }\n");
        css.append(".bases-image { max-width: 100%; max-height: 12em; }\n");
        css.append(".bases-error { background: ").append(errorBackground).append("; border: 1px solid ")
                .append(errorBorder).append("; border-radius: 6px; padding: 10px 12px; margin: 1em 0; }\n");
        css.append(".bases-error-title { color: ").append(errorText).append("; font-weight: 600; margin-bottom: 6px; }\n");
        css.append(".bases-error-detail { margin: 0; background: transparent; border: none; padding: 0; font-size: .85em; color: ")
                .append(muted).append("; white-space: pre-wrap; }\n");
        css.append(".bases input.bases-pick { display: none; }\n");
        css.append(".bases-tabs { display: flex; flex-wrap: wrap; gap: .3em; border-bottom: 1px solid ").append(border)
                .append("; margin-bottom: .4em; }\n");
        css.append(".bases-tab { padding: .25em .8em; cursor: pointer; color: ").append(muted)
                .append("; border-bottom: 2px solid transparent; margin-bottom: -1px; user-select: none; }\n");
        css.append(".bases-view { display: none; }\n");
        for (int i = 0; i < MAX_VIEWS; i++) {
            css.append(".bases-pick-").append(i).append(":checked ~ .bases-views > .bases-view-").append(i)
                    .append(" { display: block; }\n");
            css.append(".bases-pick-").append(i).append(":checked ~ .bases-tabs > .bases-tab-").append(i)
                    .append(" { color: ").append(accent).append("; border-bottom-color: ").append(accent)
                    .append("; font-weight: 600; }\n");
        }
        return css.append("</style>\n").toString();
    }
}
