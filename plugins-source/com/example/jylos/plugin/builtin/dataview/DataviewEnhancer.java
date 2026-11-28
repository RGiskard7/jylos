package com.example.jylos.plugin.builtin.dataview;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.plugin.PreviewContext;
import com.example.jylos.plugin.PreviewEnhancer;

/**
 * Finds queries in the rendered preview and replaces them with their results.
 *
 * <h2>Why post-processing rendered HTML</h2>
 * <p>Queries are authored as fenced <code>```dataview</code> blocks, so by the time this
 * runs CommonMark has already turned them into {@code <pre><code class="language-dataview">}
 * with their operators HTML-escaped. Working on the rendered output (rather than the raw
 * Markdown) means the query text is located exactly where the Markdown parser decided a
 * code block really was — a fence inside a blockquote or a list stays correctly scoped,
 * and a query shown as an example inside a nested fence is not executed by mistake.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DataviewEnhancer implements PreviewEnhancer {

    /** Fenced query blocks, keeping the language so unsupported dialects can be reported. */
    private static final Pattern BLOCK = Pattern.compile(
            "<pre><code class=\"language-(dataview|dataviewjs)\">(.*?)</code></pre>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Inline queries: `= expression` rendered by CommonMark as an inline code span. */
    private static final Pattern INLINE = Pattern.compile(
            "<code>\\s*=\\s*([^<]+?)\\s*</code>");

    private final PageSource index;
    private final DataviewRunner runner;

    private final DataviewRenderer.CellsFor cellsFor;

    DataviewEnhancer(PageSource index, DataviewRunner runner) {
        this(index, runner, null);
    }

    /** @param cellsFor draws Markdown in results as the page does; {@code null} keeps it as text */
    DataviewEnhancer(PageSource index, DataviewRunner runner, DataviewRenderer.CellsFor cellsFor) {
        this.index = index;
        this.runner = runner;
        this.cellsFor = cellsFor;
    }

    @Override
    public String getHeadInjections() {
        // Theme is not known here; the rendered-body transform injects the themed
        // stylesheet instead, and only when the note actually contains a query.
        return "";
    }

    @Override
    public String transformHtml(PreviewContext context, String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        boolean hasBlock = html.contains("class=\"language-dataview");
        boolean hasInline = html.contains("<code>");
        if (!hasBlock && !hasInline) {
            return html;
        }

        Page currentPage = runner.resolvePage(context == null ? null : context.note());
        String result = html;
        boolean rendered = false;

        if (hasBlock) {
            String replaced = replaceBlocks(result, currentPage, cells(context));
            rendered = !replaced.equals(result);
            result = replaced;
        }
        if (hasInline) {
            String replaced = replaceInline(result, currentPage, cells(context));
            rendered |= !replaced.equals(result);
            result = replaced;
        }

        return rendered ? DataviewRenderer.styles(context != null && context.darkTheme()) + result : result;
    }

    private DataviewRenderer.Cells cells(PreviewContext context) {
        return cellsFor == null ? null
                : cellsFor.of(context == null ? null : context.note(), context != null && context.darkTheme());
    }

    private String replaceBlocks(String html, Page currentPage, DataviewRenderer.Cells cells) {
        Matcher matcher = BLOCK.matcher(html);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String language = matcher.group(1).toLowerCase();
            String query = Html.unescape(matcher.group(2)).trim();
            String replacement = "dataviewjs".equals(language)
                    ? DataviewRenderer.renderError(
                            "JavaScript queries (dataviewjs) are not supported — use a "
                                    + "dataview query block instead.", query)
                    : runner.render(query, currentPage, cells);
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private String replaceInline(String html, Page currentPage, DataviewRenderer.Cells cells) {
        Matcher matcher = INLINE.matcher(html);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String expression = Html.unescape(matcher.group(1)).trim();
            // Anything that is not a valid expression stays exactly as the reader wrote it:
            // `= 1 +` in prose is far more likely than a broken query.
            String rendered = runner.renderInline("= " + expression, currentPage, cells);
            String replacement = rendered != null ? rendered : matcher.group(0);
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
