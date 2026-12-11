package com.example.jylos.workspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

import com.example.jylos.AppDataDirectory;
import com.example.jylos.config.LoggerConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Where each canvas was being looked at, its {@link View}, so it opens there again, also after
 * a restart. Kept in Jylos' local app data by the canvas's path, never in the {@code .canvas}
 * file: the file holds the drawing, not how one person was looking at it.
 *
 * <p>Only the {@value #LIMIT} canvases looked at last are kept. A view follows its canvas, or
 * the folder holding it, when it is renamed or moved ({@link #moved}). A file that cannot be
 * read is ignored, and so is any view in it that could not be shown.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class CanvasViewStore {

    /** How many canvases' views are kept at most. */
    public static final int LIMIT = 200;

    private static final Logger logger = LoggerConfig.getLogger(CanvasViewStore.class);
    private static final String FILE_NAME = "canvas-views.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * A way of looking at a canvas: the point of the canvas at the centre of the view, in the
     * canvas's own coordinates, and the zoom ({@code 1} is the canvas's size).
     */
    public record View(double x, double y, double zoom) {

        /** Whether the view can be shown: finite numbers and a zoom above zero. */
        public boolean isShowable() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(zoom) && zoom > 0;
        }
    }

    private final Path file;
    /** The views by canvas path, the one looked at longest ago first. */
    private final Map<String, View> views = new LinkedHashMap<>();

    /** Default location: {@code <appData>/data/canvas-views.json}. */
    public CanvasViewStore() {
        this(Path.of(AppDataDirectory.getDataDirectory(), FILE_NAME));
    }

    public CanvasViewStore(Path file) {
        this.file = file;
        load();
    }

    /** The view the canvas at {@code canvas} was last left in, or empty if none is kept. */
    public synchronized Optional<View> get(Path canvas) {
        return canvas != null ? Optional.ofNullable(views.get(key(canvas))) : Optional.empty();
    }

    /** The canvas at {@code canvas} is now looked at as {@code view}; a view that cannot be shown is not kept. */
    public synchronized void put(Path canvas, View view) {
        if (canvas == null || view == null || !view.isShowable()) {
            return;
        }
        String key = key(canvas);
        if (view.equals(views.get(key)) && last().equals(key)) {
            return;
        }
        views.remove(key);
        views.put(key, view);
        while (views.size() > LIMIT) {
            views.remove(views.keySet().iterator().next());
        }
        save();
    }

    /**
     * The canvas, or the folder, at {@code from} is now at {@code to}: its view, or those of the
     * canvases inside it, follow.
     */
    public synchronized void moved(Path from, Path to) {
        if (from == null || to == null) {
            return;
        }
        String oldKey = key(from);
        String newKey = key(to);
        if (oldKey.equals(newKey)) {
            return;
        }
        String inside = oldKey + from.getFileSystem().getSeparator();
        boolean changed = false;
        for (String key : List.copyOf(views.keySet())) {
            String moved = key.equals(oldKey) ? newKey
                    : key.startsWith(inside) ? newKey + key.substring(oldKey.length()) : null;
            if (moved != null) {
                View view = views.remove(key);
                views.put(moved, view);
                changed = true;
            }
        }
        if (changed) {
            save();
        }
    }

    private String last() {
        String last = "";
        for (String key : views.keySet()) {
            last = key;
        }
        return last;
    }

    private static String key(Path canvas) {
        return canvas.toAbsolutePath().normalize().toString();
    }

    private void load() {
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
                return;
            }
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
                View view = viewOf(entry.getValue());
                if (view != null) {
                    views.put(entry.getKey(), view);
                }
            }
            while (views.size() > LIMIT) {
                views.remove(views.keySet().iterator().next());
            }
        } catch (IOException | JsonParseException | IllegalStateException e) {
            logger.warning("Ignoring unreadable canvas views in " + file + ": " + e.getMessage());
        }
    }

    private static View viewOf(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return null;
        }
        JsonObject object = element.getAsJsonObject();
        try {
            View view = new View(object.get("x").getAsDouble(), object.get("y").getAsDouble(),
                    object.get("zoom").getAsDouble());
            return view.isShowable() ? view : null;
        } catch (RuntimeException notANumber) {
            return null;
        }
    }

    private void save() {
        if (file == null) {
            return;
        }
        JsonObject root = new JsonObject();
        views.forEach((key, view) -> {
            JsonObject object = new JsonObject();
            object.addProperty("x", view.x());
            object.addProperty("y", view.y());
            object.addProperty("zoom", view.zoom());
            root.add(key, object);
        });
        try {
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            Path temp = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
            try {
                Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            logger.warning("Could not save canvas views to " + file + ": " + e.getMessage());
        }
    }
}
