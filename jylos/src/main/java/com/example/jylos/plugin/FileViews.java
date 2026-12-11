package com.example.jylos.plugin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;

/**
 * The plugins' {@link FileViewRenderer}s, by the extension of the files they draw: what the
 * reading view, the editor's embeds and a file's own tab ask when a file is not a note.
 *
 * <p>One registry for the app, as the Markdown renderer that embeds files is shared by every
 * place that draws a note. A plugin registers through {@link PluginContext#registerFileView};
 * its views go when it is turned off.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class FileViews {

    private static final Logger logger = LoggerConfig.getLogger(FileViews.class);

    /** How many files drawn inside one another (a view that embeds a file that embeds…). */
    static final int MAX_DEPTH = 2;

    private record Entry(String pluginId, FileViewRenderer renderer) {
    }

    /**
     * What drawing a file gave.
     *
     * @param html    the plugin's HTML, or {@code null} when there is none
     * @param problem why there is none: {@code "too-deep"}, {@code "error"} or {@code "empty"}
     * @param message the plugin's error, for the notice
     */
    public record Drawn(String html, String problem, String message) {
    }

    private static final Map<String, Entry> VIEWS = new ConcurrentHashMap<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private FileViews() {
    }

    static void register(String pluginId, String extension, FileViewRenderer renderer) {
        String key = normalize(extension);
        if (pluginId == null || key.isEmpty() || renderer == null) {
            return;
        }
        VIEWS.put(key, new Entry(pluginId, renderer));
        changed();
    }

    /** Drops every view of {@code pluginId} (it was turned off). */
    public static void unregisterAll(String pluginId) {
        if (pluginId != null && VIEWS.values().removeIf(entry -> entry.pluginId().equals(pluginId))) {
            changed();
        }
    }

    /** Whether a plugin draws the files with {@code extension} ({@code base} or {@code .base}). */
    public static boolean has(String extension) {
        return VIEWS.containsKey(normalize(extension));
    }

    /**
     * Runs {@code listener} each time a view comes or goes, or a plugin asks for its files to be
     * drawn again: to draw what is open again.
     */
    public static void addListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    /**
     * Draws {@code request} with the view for {@code extension}. A view that throws, returns
     * nothing, or is reached inside {@link #MAX_DEPTH} files drawn in one another gives the
     * reason instead.
     */
    public static Drawn draw(String extension, FileViewRequest request) {
        Entry entry = VIEWS.get(normalize(extension));
        if (entry == null) {
            return new Drawn(null, "empty", null);
        }
        int[] depth = DEPTH.get();
        if (depth[0] >= MAX_DEPTH) {
            return new Drawn(null, "too-deep", null);
        }
        depth[0]++;
        try {
            String html = entry.renderer().render(request);
            return html == null ? new Drawn(null, "empty", null) : new Drawn(html, null, null);
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.WARNING, "The view of " + entry.pluginId() + " could not draw " + request.file(), e);
            return new Drawn(null, "error", e.getMessage());
        } finally {
            depth[0]--;
        }
    }

    /** Asks what shows the files to draw them again. */
    static void redraw() {
        changed();
    }

    private static void changed() {
        for (Runnable listener : LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "A file view listener failed", e);
            }
        }
    }

    private static String normalize(String extension) {
        if (extension == null) {
            return "";
        }
        String key = extension.strip().toLowerCase(Locale.ROOT);
        return key.startsWith(".") ? key.substring(1) : key;
    }
}
