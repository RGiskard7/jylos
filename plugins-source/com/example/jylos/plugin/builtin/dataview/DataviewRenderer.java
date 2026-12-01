package com.example.jylos.plugin.builtin.dataview;

import com.example.jylos.data.models.Note;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import com.example.jylos.plugin.builtin.dataview.QueryEngine.QueryResult;
import com.example.jylos.plugin.builtin.dataview.QueryEngine.ResultGroup;
import com.example.jylos.plugin.builtin.dataview.QueryEngine.ResultRow;

/**
 * Renders query results as the HTML injected back into the note preview.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DataviewRenderer {

    private DataviewRenderer() {
    }

    /**
     * Draws Markdown as the page around the result does (the host's
     * {@code PluginContext.renderMarkdown}, for the note holding the query).
     */
    @FunctionalInterface
    interface Cells {
        String markdown(String markdown);
    }

    /** The link that ticks or unticks a task of {@code page} when its checkbox is clicked, or {@code null}. */
    @FunctionalInterface
    interface Toggles {
        String link(Page page, Task task);
    }

    /** The {@link Cells} for a query written in {@code note}, in a light or dark page. */
    @FunctionalInterface
    interface CellsFor {
        Cells of(Note note, boolean darkTheme);
    }

    static String render(QueryResult result) {
        return render(result, null);
    }

    /** As {@link #render(QueryResult)}, with Markdown in values drawn by {@code cells} when given. */
    static String render(QueryResult result, Cells cells) {
        return render(result, cells, null);
    }

    /** As {@link #render(QueryResult, Cells)}, with task checkboxes that tick through {@code toggles}. */
    static String render(QueryResult result, Cells cells, Toggles toggles) {
        if (result.total() == 0) {
            return "<div class=\"dataview dataview-empty\">No results.</div>";
        }
        return switch (result.kind()) {
            case TABLE -> renderTable(result, cells);
            case LIST -> renderList(result, cells);
            case TASK -> renderTasks(result, cells, toggles);
            case CALENDAR -> renderCalendar(result, LocalDate.now());
        };
    }

    /** An unparseable or failing query shows in place, so the note still renders. */
    static String renderError(String message, String query) {
        return "<div class=\"dataview dataview-error\">"
                + "<div class=\"dataview-error-title\">Dataview: " + Html.escape(message) + "</div>"
                + "<pre class=\"dataview-error-query\">" + Html.escape(query) + "</pre>"
                + "</div>";
    }

    // ── TABLE ────────────────────────────────────────────────────────────────

    private static String renderTable(QueryResult result, Cells cells) {
        StringBuilder out = new StringBuilder();
        for (ResultGroup group : result.groups()) {
            if (result.grouped()) {
                out.append(groupHeading(group, cells, countLabel(group.rows().size())));
            }
            out.append("<table class=\"dataview dataview-table\"><thead><tr>");
            for (String header : result.headers()) {
                out.append("<th>").append(Html.escape(header)).append("</th>");
            }
            out.append("</tr></thead><tbody>");
            for (ResultRow row : group.rows()) {
                out.append("<tr>");
                for (int column = 0; column < result.headers().size(); column++) {
                    Object value = column < row.values().size() ? row.values().get(column) : null;
                    out.append("<td>").append(DqlValue.toHtml(value, cells)).append("</td>");
                }
                out.append("</tr>");
            }
            out.append("</tbody></table>");
        }
        return out.toString();
    }

    // ── LIST ─────────────────────────────────────────────────────────────────

    private static String renderList(QueryResult result, Cells cells) {
        StringBuilder out = new StringBuilder();
        for (ResultGroup group : result.groups()) {
            if (result.grouped()) {
                out.append(groupHeading(group, cells, countLabel(group.rows().size())));
            }
            out.append("<ul class=\"dataview dataview-list\">");
            for (ResultRow row : group.rows()) {
                out.append("<li>");
                List<Object> values = row.values();
                for (int i = 0; i < values.size(); i++) {
                    if (i > 0) {
                        out.append(": ");
                    }
                    out.append(DqlValue.toHtml(values.get(i), cells));
                }
                out.append("</li>");
            }
            out.append("</ul>");
        }
        return out.toString();
    }

    // ── TASK ─────────────────────────────────────────────────────────────────

    private static String renderTasks(QueryResult result, Cells cells, Toggles toggles) {
        StringBuilder out = new StringBuilder();
        for (ResultGroup group : result.groups()) {
            out.append(groupHeading(group, cells, countLabel(group.rows().size())));
            // A matching task nested under another matching task shows under it, not twice;
            // a shown task brings its subtasks and notes along, matching or not.
            Set<Task> matched = Collections.newSetFromMap(new IdentityHashMap<>());
            Map<String, Map<Integer, Task>> itemsByPage = new HashMap<>();
            for (ResultRow row : group.rows()) {
                if (row.task() != null) {
                    matched.add(row.task());
                    Map<Integer, Task> byLine = itemsByPage.computeIfAbsent(row.page().id(), id -> new HashMap<>());
                    for (Task item : row.page().lists()) {
                        byLine.put(item.line(), item);
                    }
                }
            }
            out.append("<ul class=\"dataview dataview-tasks\">");
            for (ResultRow row : group.rows()) {
                Task task = row.task();
                if (task == null || hasMatchedAncestor(task, matched, itemsByPage.get(row.page().id()))) {
                    continue;
                }
                renderItem(out, task, row.page(), toggles);
            }
            out.append("</ul>");
        }
        return out.toString();
    }

    private static boolean hasMatchedAncestor(Task task, Set<Task> matched, Map<Integer, Task> byLine) {
        Task parent = byLine == null ? null : byLine.get(task.parentLine());
        while (parent != null) {
            if (matched.contains(parent)) {
                return true;
            }
            parent = byLine.get(parent.parentLine());
        }
        return false;
    }

    /** One item and, nested in real lists, everything under it. */
    private static void renderItem(StringBuilder out, Task item, Page page, Toggles toggles) {
        out.append("<li class=\"").append(item.isTask() ? "dataview-task" : "dataview-list-item")
                .append(item.completed() ? " is-done" : "").append("\">");
        if (item.isTask()) {
            String toggle = toggles == null ? null : toggles.link(page, item);
            out.append("<input type=\"checkbox\"")
                    .append(toggle != null ? " data-jylos-action=\"" + Html.escape(toggle) + "\"" : " disabled")
                    .append(item.completed() ? " checked" : "").append(">");
        }
        out.append("<span class=\"dataview-task-text\">").append(item.toHtmlText()).append("</span>");
        if (item.hasCustomStatus()) {
            out.append("<span class=\"dataview-task-status\">").append(Html.escape(item.status())).append("</span>");
        }
        if (!item.children().isEmpty()) {
            out.append("<ul class=\"dataview-subtasks\">");
            for (Task child : item.children()) {
                renderItem(out, child, page, toggles);
            }
            out.append("</ul>");
        }
        out.append("</li>");
    }

    // ── CALENDAR ─────────────────────────────────────────────────────────────

    /**
     * A calendar of the months that have notes, plus {@code today}'s, starting at today's: a
     * dot per note on its date, linked to it. Plain HTML and CSS, so it works where a script
     * would not run (the editor, the reading view's policy): hidden radio buttons pick the
     * month the arrows lead to.
     */
    static String renderCalendar(QueryResult result, LocalDate today) {
        TreeMap<YearMonth, TreeMap<LocalDate, List<Page>>> months = new TreeMap<>();
        months.put(YearMonth.from(today), new TreeMap<>());
        int dated = 0;
        for (ResultGroup group : result.groups()) {
            for (ResultRow row : group.rows()) {
                Object value = row.values().isEmpty() ? null : DqlValue.asDate(row.values().get(0));
                LocalDate date = value instanceof LocalDateTime time ? time.toLocalDate()
                        : value instanceof LocalDate day ? day : null;
                if (date == null || row.page() == null) {
                    continue;
                }
                months.computeIfAbsent(YearMonth.from(date), month -> new TreeMap<>())
                        .computeIfAbsent(date, day -> new ArrayList<>()).add(row.page());
                dated++;
            }
        }
        List<YearMonth> order = new ArrayList<>(months.keySet());
        String id = "dvc" + Integer.toHexString(Objects.hash(order.toString(), dated, months.toString()));
        StringBuilder out = new StringBuilder("<div class=\"dataview dataview-calendar\" data-jylos-interactive>");
        StringBuilder rules = new StringBuilder();
        for (int i = 0; i < order.size(); i++) {
            YearMonth month = order.get(i);
            out.append("<input type=\"radio\" class=\"dvc-pick\" name=\"").append(id).append("\" id=\"").append(id)
                    .append('-').append(i).append('"').append(month.equals(YearMonth.from(today)) ? " checked" : "")
                    .append(" data-pick=\"").append(month).append("\">");
            rules.append('#').append(id).append('-').append(i).append(":checked ~ .").append(id).append('-').append(i)
                    .append(i + 1 < order.size() ? ", " : "");
        }
        out.append("<style>").append(rules).append(" { display: block; }</style>");
        DateTimeFormatter title = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault());
        // Monday first, as the Calendar plugin and ISO weeks.
        DayOfWeek first = DayOfWeek.MONDAY;
        for (int i = 0; i < order.size(); i++) {
            YearMonth month = order.get(i);
            out.append("<div class=\"dvc-month ").append(id).append('-').append(i).append("\" data-month=\"")
                    .append(month).append("\"><div class=\"dvc-head\">");
            out.append(i > 0 ? "<label class=\"dvc-nav\" for=\"" + id + "-" + (i - 1) + "\">‹</label>"
                    : "<span class=\"dvc-nav\"></span>");
            out.append("<span class=\"dvc-title\">").append(Html.escape(month.format(title))).append("</span>");
            out.append(i + 1 < order.size() ? "<label class=\"dvc-nav\" for=\"" + id + "-" + (i + 1) + "\">›</label>"
                    : "<span class=\"dvc-nav\"></span>");
            out.append("</div><table class=\"dvc-grid\"><thead><tr>");
            for (int d = 0; d < 7; d++) {
                out.append("<th>").append(Html.escape(first.plus(d).getDisplayName(TextStyle.SHORT, Locale.getDefault())))
                        .append("</th>");
            }
            out.append("</tr></thead><tbody><tr>");
            int lead = (month.atDay(1).getDayOfWeek().getValue() - first.getValue() + 7) % 7;
            out.append("<td></td>".repeat(lead));
            int column = lead;
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                if (column == 7) {
                    out.append("</tr><tr>");
                    column = 0;
                }
                out.append("<td data-day=\"").append(date).append('"')
                        .append(date.equals(today) ? " class=\"dvc-today\"" : "").append("><span class=\"dvc-date\">")
                        .append(day).append("</span><span class=\"dvc-dots\">");
                for (Page page : months.get(month).getOrDefault(date, List.of())) {
                    out.append("<a class=\"wikilink dvc-dot\" href=\"jylos://open-note/")
                            .append(Html.escape(page.title().replace(" ", "%20"))).append("\" data-target=\"")
                            .append(Html.escape(page.title())).append("\" title=\"").append(Html.escape(page.title()))
                            .append("\"></a>");
                }
                out.append("</span></td>");
                column++;
            }
            out.append("<td></td>".repeat((7 - column) % 7)).append("</tr></tbody></table></div>");
        }
        return out.append("</div>").toString();
    }

    // ── Shared ───────────────────────────────────────────────────────────────

    private static String groupHeading(ResultGroup group, Cells cells, String count) {
        return "<div class=\"dataview-group-header\">"
                + DqlValue.toHtml(group.key(), cells)
                + "<span class=\"dataview-group-count\">" + count + "</span></div>";
    }

    private static String countLabel(int size) {
        return size + (size == 1 ? " result" : " results");
    }

    /**
     * Styles for the editor's Live Preview, where the theme is not known at render time.
     *
     * <p>Colours come from the CSS custom properties the editor theme already publishes,
     * so the same markup follows the light/dark switch without the renderer being told
     * which is active. Tables, lists and links are left to the editor's own baseline
     * styling for rendered blocks; only Dataview's own classes are defined here.</p>
     */
    static String editorStyles() {
        return """
                <style>
                .dataview-group-header {
                    margin: .9em 0 .3em; font-weight: 650;
                    display: flex; align-items: baseline; gap: .6em; }
                .dataview-group-header:first-child { margin-top: 0; }
                .dataview-group-count { font-size: .8em; font-weight: 400; color: var(--jylos-muted); }
                ul.dataview-tasks { list-style: none; padding-left: .2em; }
                li.dataview-task { list-style: none; margin: .25em 0; }
                li.dataview-task > input { margin: 0 .5em 0 0; vertical-align: -.1em; }
                li.dataview-task.is-done > .dataview-task-text { text-decoration: line-through; opacity: .65; }
                ul.dataview-subtasks { padding-left: 1.6em; margin: .15em 0; }
                li.dataview-list-item { margin: .2em 0; }
                .dataview-calendar input.dvc-pick, .dataview-calendar .dvc-month { display: none; }
                .dvc-head { display: flex; align-items: center; justify-content: space-between; margin: .2em 0 .4em; }
                .dvc-title { font-weight: 700; text-transform: capitalize; }
                .dvc-nav { width: 1.6em; text-align: center; cursor: pointer; color: var(--jylos-accent, #5563d6); user-select: none; }
                table.dvc-grid { border-collapse: collapse; width: 100%; table-layout: fixed; }
                table.dvc-grid th { font-weight: 400; font-size: .8em; color: var(--jylos-muted, #4a4d52); padding: .2em; }
                table.dvc-grid td { vertical-align: top; height: 2.6em; padding: .2em; border: 1px solid var(--jylos-border, #c6c9ce); }
                .dvc-date { font-size: .8em; color: var(--jylos-muted, #4a4d52); }
                td.dvc-today .dvc-date { color: var(--jylos-accent, #5563d6); font-weight: 700; }
                .dvc-dots { display: flex; flex-wrap: wrap; gap: 3px; margin-top: 2px; }
                a.dvc-dot { width: .55em; height: .55em; border-radius: 50%; background: var(--jylos-accent, #5563d6); display: inline-block; text-decoration: none; border: none; }
                .dataview-task-status {
                    font-size: .75em; border: 1px solid var(--jylos-border); border-radius: 4px;
                    padding: 0 5px; margin-left: .35em; color: var(--jylos-muted); }
                .dataview-empty { color: var(--jylos-muted); font-style: italic; }
                .dataview-error-title { color: #d1584f; font-weight: 600; margin-bottom: 4px; }
                .dataview-error-query {
                    margin: 0; background: transparent; border: none; padding: 0;
                    font-size: .85em; color: var(--jylos-muted); white-space: pre-wrap; }
                </style>
                """;
    }

    /**
     * Styles for every element the renderer emits, injected once per preview. Borders, the header
     * and muted text take the theme's colours from the reading view's CSS variables, with the
     * built-in theme's (docs/BRAND.md) as a fallback.
     */
    static String styles(boolean dark) {
        String border = "var(--jylos-border, " + (dark ? "#33353d" : "#c6c9ce") + ")";
        String headerBackground = "var(--jylos-panel, " + (dark ? "#1d1e23" : "#eef0f2") + ")";
        String muted = "var(--jylos-muted, " + (dark ? "#a4a7b0" : "#4a4d52") + ")";
        String errorBackground = dark ? "#3a2222" : "#fdf1f1";
        String errorBorder = dark ? "#7f3b3b" : "#e6b5b5";
        String errorText = dark ? "#ff8f8f" : "#b42318";

        return """
                <style>
                table.dataview-table { border-collapse: collapse; width: 100%%; margin: 1em 0; font-size: 0.95em; }
                table.dataview-table th, table.dataview-table td {
                    border: 1px solid %s; padding: 8px 10px; text-align: left; vertical-align: top; }
                table.dataview-table th { background: %s; font-weight: 600; }
                ul.dataview-list, ul.dataview-tasks { margin: 0.6em 0; padding-left: 1.4em; }
                ul.dataview-tasks { list-style: none; padding-left: 0.2em; }
                li.dataview-task { list-style: none; margin: 0.3em 0; }
                li.dataview-task > input { margin: 0 0.5em 0 0; vertical-align: -0.1em; }
                li.dataview-task.is-done > .dataview-task-text { text-decoration: line-through; opacity: 0.65; }
                ul.dataview-subtasks { padding-left: 1.6em; margin: 0.15em 0; }
                li.dataview-list-item { margin: 0.2em 0; }
                .dataview-calendar input.dvc-pick, .dataview-calendar .dvc-month { display: none; }
                .dvc-head { display: flex; align-items: center; justify-content: space-between; margin: 0.2em 0 0.4em; }
                .dvc-title { font-weight: 700; text-transform: capitalize; }
                .dvc-nav { width: 1.6em; text-align: center; cursor: pointer; color: var(--jylos-accent, #5563d6); user-select: none; }
                table.dvc-grid { border-collapse: collapse; width: 100%%; table-layout: fixed; }
                table.dvc-grid th { font-weight: 400; font-size: 0.8em; color: var(--jylos-muted, #4a4d52); padding: 0.2em; }
                table.dvc-grid td { vertical-align: top; height: 2.6em; padding: 0.2em; border: 1px solid var(--jylos-border, #c6c9ce); }
                .dvc-date { font-size: 0.8em; color: var(--jylos-muted, #4a4d52); }
                td.dvc-today .dvc-date { color: var(--jylos-accent, #5563d6); font-weight: 700; }
                .dvc-dots { display: flex; flex-wrap: wrap; gap: 3px; margin-top: 2px; }
                a.dvc-dot { width: 0.55em; height: 0.55em; border-radius: 50%%; background: var(--jylos-accent, #5563d6); display: inline-block; text-decoration: none; border: none; }
                .dataview-task-status {
                    font-size: 0.75em; border: 1px solid %s; border-radius: 4px;
                    padding: 0 5px; margin-left: 0.35em; color: %s; }
                .dataview-group-header {
                    margin: 1.2em 0 0.4em; font-weight: 650; font-size: 1.05em;
                    display: flex; align-items: baseline; gap: 0.6em; }
                .dataview-group-count { font-size: 0.8em; font-weight: 400; color: %s; }
                .dataview-empty { color: %s; font-style: italic; margin: 0.8em 0; }
                .dataview-error {
                    background: %s; border: 1px solid %s; border-radius: 6px;
                    padding: 10px 12px; margin: 1em 0; }
                .dataview-error-title { color: %s; font-weight: 600; margin-bottom: 6px; }
                .dataview-error-query {
                    margin: 0; background: transparent; border: none; padding: 0;
                    font-size: 0.85em; color: %s; white-space: pre-wrap; }
                .dataview-inline { border-bottom: 1px dotted %s; }
                </style>
                """.formatted(border, headerBackground, border, muted, muted, muted,
                errorBackground, errorBorder, errorText, muted, muted);
    }
}
