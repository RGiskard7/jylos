package com.example.jylos.ui.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.EditorBlockRenderer;
import com.example.jylos.plugin.EditorBlockRendererRegistry;
import com.example.jylos.plugin.EditorInlineRenderer;
import com.example.jylos.plugin.PluginActionHandler;
import com.example.jylos.plugin.PluginActions;
import com.example.jylos.util.MarkdownProcessor;

/**
 * Produces the rendered HTML that the editor's Live Preview shows in place of fenced
 * blocks claimed by a plugin ({@link EditorBlockRenderer}).
 *
 * <h2>Why results are pushed, not pulled</h2>
 * <p>JavaScript inside a JavaFX {@code WebView} runs on the JavaFX Application Thread, so
 * a bridge call made from the editor's decoration loop would run the renderer — including
 * any note reading it does — on the UI thread, on every scroll tick that brings a block
 * into view. Instead the renderer runs here, on a background thread, and the finished
 * markup is handed to the editor as a plain lookup table; the editor never calls back.</p>
 *
 * <h2>Scheduling</h2>
 * <p>Renders are coalesced: typing schedules one after a short pause instead of one per
 * keystroke, while switching notes renders immediately so a block does not sit visibly as
 * source. Only the newest request survives — an older pending one is cancelled, and a
 * completed one is dropped if a newer request started while it was running.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class EditorBlockRenderSupport implements EditorBlockRendererRegistry {

    private static final Logger logger = LoggerConfig.getLogger(EditorBlockRenderSupport.class);

    /** Pause after the last keystroke before re-rendering blocks. */
    private static final long TYPING_DEBOUNCE_MS = 350;

    /**
     * A fenced block with an info string. The closing fence must repeat the opening one
     * exactly; a block whose fences do not pair off simply keeps showing its source,
     * which is the safe outcome for a half-typed block.
     */
    private static final Pattern FENCED_BLOCK = Pattern.compile(
            "^[ \\t]{0,3}(`{3,}|~{3,})[ \\t]*([A-Za-z0-9_+-]+)[ \\t]*$(.*?)^[ \\t]{0,3}\\1[ \\t]*$",
            Pattern.MULTILINE | Pattern.DOTALL);

    private final Map<String, Registration> renderersByLanguage = new ConcurrentHashMap<>();
    /** Inline renderers by the prefix their code starts with ({@code "="}). */
    private final Map<String, InlineRegistration> inlineRenderers = new ConcurrentHashMap<>();
    private volatile boolean darkTheme;
    /** Plugin actions by {@code pluginId + "/" + action}. */
    private final Map<String, InlineAction> actions = new ConcurrentHashMap<>();
    /** Told when a plugin adds or removes a renderer, so the open note is drawn again. */
    private volatile Runnable renderersChanged = () -> {
    };

    /** Renders a note embedded on a line of its own ({@code ![[link]]}), or null to leave it as source. */
    private volatile Function<String, String> embedRenderer = link -> null;

    private static final Pattern FENCE_LINE = Pattern.compile("^[ \\t]{0,3}(`{3,}|~{3,})");
    private static final Pattern CALLOUT_START = Pattern.compile("^[ \\t]{0,3}>[ \\t]?\\[![^\\]\\n]+\\]");
    private static final Pattern QUOTE_LINE = Pattern.compile("^[ \\t]{0,3}>");
    private static final Pattern EMBED_LINE = Pattern.compile("^!\\[\\[([^\\]\\n]+)\\]\\]$");
    private static final Pattern IMAGE = Pattern.compile("(?i).*\\.(png|jpe?g|gif|webp|svg|bmp|avif)$");

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "editor-block-render");
        thread.setDaemon(true);
        return thread;
    });

    private ScheduledFuture<?> pending;

    /** Guards against a slow render overwriting the result of a newer one. */
    private volatile long latestRequest;

    private record Registration(String pluginId, EditorBlockRenderer renderer) {
    }

    private record InlineRegistration(String pluginId, EditorInlineRenderer renderer) {
    }

    private record InlineAction(String pluginId, PluginActionHandler handler) {
    }

    /**
     * Inline code on one line, between equal runs of backticks: group 2 is the code. The
     * editor finds the same spans in its syntax tree and keys them the same way.
     */
    private static final Pattern INLINE_CODE = Pattern.compile("(?<!`)(`+)(?!`)(.+?)(?<!`)\\1(?!`)");

    void registerRenderer(String pluginId, String language, EditorBlockRenderer renderer) {
        if (pluginId == null || language == null || language.isBlank() || renderer == null) {
            return;
        }
        renderersByLanguage.put(normalizeLanguage(language), new Registration(pluginId, renderer));
    }

    void onRenderersChanged(Runnable listener) {
        this.renderersChanged = listener != null ? listener : () -> {
        };
    }

    @Override
    public void registerEditorBlockRenderer(String pluginId, String language, EditorBlockRenderer renderer) {
        registerRenderer(pluginId, language, renderer);
        renderersChanged.run();
    }

    @Override
    public void unregisterEditorBlockRenderers(String pluginId) {
        unregisterRenderers(pluginId);
        renderersChanged.run();
    }

    @Override
    public void registerEditorInlineRenderer(String pluginId, String prefix, EditorInlineRenderer renderer) {
        registerInlineRenderer(pluginId, prefix, renderer);
        renderersChanged.run();
    }

    @Override
    public void registerActionHandler(String pluginId, String action, PluginActionHandler handler) {
        if (pluginId != null && action != null && handler != null) {
            actions.put(pluginId + "/" + action, new InlineAction(pluginId, handler));
        }
    }

    /**
     * Runs the plugin action a clicked link names ({@code jylos://plugin/<id>/<action>?…}).
     *
     * @return whether a registered action ran
     */
    boolean runAction(String link) {
        PluginActions.Action action = PluginActions.parse(link);
        InlineAction registered = action == null ? null : actions.get(action.pluginId() + "/" + action.action());
        if (registered == null) {
            return false;
        }
        try {
            registered.handler().run(action.parameters());
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Plugin action '" + link + "' failed", e);
        }
        return true;
    }

    void unregisterRenderers(String pluginId) {
        if (pluginId != null) {
            actions.values().removeIf(registration -> pluginId.equals(registration.pluginId()));
            renderersByLanguage.values().removeIf(registration -> pluginId.equals(registration.pluginId()));
            inlineRenderers.values().removeIf(registration -> pluginId.equals(registration.pluginId()));
        }
    }

    /** Renders inline code starting with {@code prefix}, keyed {@code "inline\n" + code}. */
    void registerInlineRenderer(String pluginId, String prefix, EditorInlineRenderer renderer) {
        if (pluginId == null || prefix == null || prefix.isEmpty() || renderer == null) {
            return;
        }
        inlineRenderers.put(prefix, new InlineRegistration(pluginId, renderer));
    }

    /** Whether the editor is dark, told to renderers whose markup depends on it. */
    void setDarkTheme(boolean dark) {
        this.darkTheme = dark;
    }

    /** How to render a note embedded on its own line, given the link as written (without display text). */
    void setEmbedRenderer(Function<String, String> renderer) {
        this.embedRenderer = renderer != null ? renderer : link -> null;
    }

    /** True when no plugin claims any language or inline prefix, letting callers skip the work entirely. */
    boolean isEmpty() {
        return renderersByLanguage.isEmpty() && inlineRenderers.isEmpty();
    }

    /**
     * Schedules a render of every claimed block in {@code markdown}.
     *
     * @param note      the note being edited, passed through to the renderer
     * @param markdown  the current editor content
     * @param immediate {@code true} to render without the typing pause (note switches)
     * @param onRendered receives the block key to HTML table, on the scheduler thread
     */
    void requestRender(Note note, String markdown, boolean immediate, Consumer<Map<String, String>> onRendered) {
        // After shutdown (the app is closing) there is nothing to render for: plugins shutting
        // down still unregister their renderers, which asks for one more render.
        if (onRendered == null || scheduler.isShutdown()) {
            return;
        }
        cancelPending();
        if (markdown == null || markdown.isEmpty()) {
            // Still deliver, so the editor drops results left over from the previous note.
            onRendered.accept(Map.of());
            return;
        }

        long request = ++latestRequest;
        pending = scheduler.schedule(() -> {
            Map<String, String> rendered = render(note, markdown);
            if (request == latestRequest) {
                onRendered.accept(rendered);
            }
        }, immediate ? 0 : TYPING_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
    }

    private void cancelPending() {
        ScheduledFuture<?> current = pending;
        if (current != null) {
            current.cancel(false);
            pending = null;
        }
    }

    void shutdown() {
        cancelPending();
        renderersByLanguage.clear();
        scheduler.shutdownNow();
    }

    private Map<String, String> render(Note note, String markdown) {
        Map<String, String> rendered = new LinkedHashMap<>();
        for (HostBlock block : hostBlocks(markdown)) {
            if (rendered.containsKey(block.key())) {
                continue;
            }
            try {
                String html = "callout".equals(block.kind())
                        ? MarkdownProcessor.markdownToHtml(block.source())
                        : embedRenderer.apply(block.source());
                if (html != null && !html.isBlank()) {
                    rendered.put(block.key(), html);
                }
            } catch (RuntimeException e) {
                logger.log(Level.FINE, "Could not render " + block.kind() + " for Live Preview", e);
            }
        }
        for (Block block : extractBlocks(markdown)) {
            Registration registration = renderersByLanguage.get(block.language());
            if (registration == null || rendered.containsKey(block.key())) {
                continue;
            }
            try {
                String html = registration.renderer().render(note, block.body(), darkTheme);
                if (html != null && !html.isBlank()) {
                    rendered.put(block.key(), html);
                }
            } catch (RuntimeException e) {
                // A failing renderer leaves its block showing source; the note stays editable.
                logger.log(Level.WARNING, "Editor block renderer '" + registration.pluginId()
                        + "' failed for language '" + block.language() + "'", e);
            }
        }
        renderInline(note, markdown, rendered);
        return rendered;
    }

    /** The inline code of {@code markdown}, outside fenced code, that a registered prefix claims. */
    private void renderInline(Note note, String markdown, Map<String, String> rendered) {
        if (inlineRenderers.isEmpty()) {
            return;
        }
        for (String code : inlineCode(markdown)) {
            String key = inlineKey(code);
            if (rendered.containsKey(key)) {
                continue;
            }
            for (Map.Entry<String, InlineRegistration> entry : inlineRenderers.entrySet()) {
                if (!code.startsWith(entry.getKey()) || code.length() == entry.getKey().length()) {
                    continue;
                }
                try {
                    String html = entry.getValue().renderer().render(note, code, darkTheme);
                    if (html != null && !html.isBlank()) {
                        rendered.put(key, html);
                    }
                } catch (RuntimeException e) {
                    logger.log(Level.WARNING, "Editor inline renderer '" + entry.getValue().pluginId()
                            + "' failed for '" + entry.getKey() + "'", e);
                }
                break;
            }
        }
    }

    /** The key the editor looks an inline span up by: {@code "inline\n"} then the trimmed code. */
    static String inlineKey(String code) {
        return "inline\n" + (code == null ? "" : code.trim());
    }

    /** The trimmed code of every inline span outside fenced blocks, in document order. */
    static List<String> inlineCode(String markdown) {
        List<String> spans = new ArrayList<>();
        if (markdown == null || markdown.indexOf('`') < 0) {
            return spans;
        }
        String fence = null;
        for (String line : markdown.split("\n", -1)) {
            Matcher fenceMatch = FENCE_LINE.matcher(line);
            if (fenceMatch.find()) {
                String marker = fenceMatch.group(1);
                if (fence == null) {
                    fence = marker;
                } else if (marker.charAt(0) == fence.charAt(0) && marker.length() >= fence.length()) {
                    fence = null;
                }
                continue;
            }
            if (fence != null) {
                continue;
            }
            Matcher code = INLINE_CODE.matcher(line);
            while (code.find()) {
                String text = code.group(2).trim();
                if (!text.isEmpty()) {
                    spans.add(text);
                }
            }
        }
        return spans;
    }

    /**
     * A block the host renders for Live Preview without any plugin: a callout ({@code > [!type]}
     * and the quote lines after it) or a note embedded on a line of its own.
     *
     * @param key    the key the editor looks the HTML up by
     * @param kind   {@code callout} or {@code embed}
     * @param source the callout's lines, or the embed's link (display text dropped)
     */
    record HostBlock(String key, String kind, String source) {
    }

    /**
     * The callouts and line embeds of {@code markdown}, outside fenced code, found exactly as
     * the editor's {@code scanHostBlocks} finds them. Embeds of images are left to the editor.
     */
    static List<HostBlock> hostBlocks(String markdown) {
        List<HostBlock> blocks = new ArrayList<>();
        if (markdown == null || markdown.isEmpty()) {
            return blocks;
        }
        String[] lines = markdown.split("\n", -1);
        String fence = null;
        for (int i = 0; i < lines.length; i++) {
            Matcher fenceMatch = FENCE_LINE.matcher(lines[i]);
            boolean isFence = fenceMatch.find();
            if (fence != null) {
                if (isFence && fenceMatch.group(1).charAt(0) == fence.charAt(0)
                        && fenceMatch.group(1).length() >= fence.length()) {
                    fence = null;
                }
                continue;
            }
            if (isFence) {
                fence = fenceMatch.group(1);
                continue;
            }
            if (CALLOUT_START.matcher(lines[i]).find()) {
                StringBuilder source = new StringBuilder(lines[i]);
                while (i + 1 < lines.length && QUOTE_LINE.matcher(lines[i + 1]).find()) {
                    source.append('\n').append(lines[++i]);
                }
                blocks.add(new HostBlock("callout\n" + source, "callout", source.toString()));
                continue;
            }
            Matcher embed = EMBED_LINE.matcher(lines[i].strip());
            if (embed.matches()) {
                String link = embed.group(1);
                int pipe = link.indexOf('|');
                link = (pipe >= 0 ? link.substring(0, pipe) : link).strip();
                int hash = link.indexOf('#');
                if (!IMAGE.matcher(hash >= 0 ? link.substring(0, hash) : link).matches()) {
                    blocks.add(new HostBlock("embed\n" + link, "embed", link));
                }
            }
        }
        return blocks;
    }

    /** A claimed fenced block: its language, trimmed body, and the key the editor looks up by. */
    record Block(String language, String body) {

        String key() {
            return blockKey(language, body);
        }
    }

    /**
     * Key shared with the editor's Live Preview, which derives it from the syntax tree.
     * Both sides must agree exactly: lower-cased language, a newline, then the trimmed
     * body. The newline is unambiguous because an info string cannot contain one.
     */
    static String blockKey(String language, String body) {
        return normalizeLanguage(language) + "\n" + (body == null ? "" : body.trim());
    }

    static String normalizeLanguage(String language) {
        return language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
    }

    /** Finds every fenced block carrying an info string, in document order. */
    static List<Block> extractBlocks(String markdown) {
        List<Block> blocks = new ArrayList<>();
        if (markdown == null || markdown.isEmpty()) {
            return blocks;
        }
        Matcher matcher = FENCED_BLOCK.matcher(markdown);
        while (matcher.find()) {
            blocks.add(new Block(normalizeLanguage(matcher.group(2)), matcher.group(3).trim()));
        }
        return blocks;
    }

    /** Languages currently claimed by a plugin, for diagnostics and tests. */
    List<String> languages() {
        return List.copyOf(renderersByLanguage.keySet());
    }

    @Override
    public String toString() {
        return "EditorBlockRenderSupport" + Objects.toString(renderersByLanguage.keySet());
    }
}
