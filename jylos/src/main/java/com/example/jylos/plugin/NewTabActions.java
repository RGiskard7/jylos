package com.example.jylos.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;

/**
 * What the plugins offer in an empty tab (a new tab, or no note open), next to a new note, a
 * new canvas, going to a file, the graph and the Kanban board: such as a new base.
 *
 * <p>One registry for the app, as there is one editor. A plugin registers through
 * {@link PluginContext#registerNewTabAction}; its actions go when it is turned off.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class NewTabActions {

    /**
     * One action of an empty tab.
     *
     * @param pluginId    the plugin that offers it
     * @param id          its id, unique within the plugin
     * @param label       what the tile says
     * @param iconLiteral an Ikonli Feather literal (such as {@code "fth-database"}), or {@code null}
     * @param action      what it does, on the JavaFX Application Thread
     */
    public record Action(String pluginId, String id, String label, String iconLiteral, Runnable action) {
    }

    private static final Logger logger = LoggerConfig.getLogger(NewTabActions.class);
    private static final List<Action> ACTIONS = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private NewTabActions() {
    }

    static void register(String pluginId, String id, String label, String iconLiteral, Runnable action) {
        if (pluginId == null || id == null || label == null || label.isBlank() || action == null) {
            return;
        }
        Action offered = new Action(pluginId, id, label.strip(), iconLiteral, action);
        synchronized (ACTIONS) {
            int at = indexOf(pluginId, id);
            if (at >= 0) {
                ACTIONS.set(at, offered);
            } else {
                ACTIONS.add(offered);
            }
        }
        changed();
    }

    /** Drops every action of {@code pluginId} (it was turned off). */
    public static void unregisterAll(String pluginId) {
        boolean removed;
        synchronized (ACTIONS) {
            removed = pluginId != null && ACTIONS.removeIf(action -> action.pluginId().equals(pluginId));
        }
        if (removed) {
            changed();
        }
    }

    /** The actions, in the order the plugins offered them. */
    public static List<Action> all() {
        synchronized (ACTIONS) {
            return List.copyOf(ACTIONS);
        }
    }

    /** Runs {@code listener} each time an action comes or goes, on the thread that changed it. */
    public static void addListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static int indexOf(String pluginId, String id) {
        for (int i = 0; i < ACTIONS.size(); i++) {
            if (ACTIONS.get(i).pluginId().equals(pluginId) && ACTIONS.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static void changed() {
        for (Runnable listener : LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "An empty-tab action listener failed", e);
            }
        }
    }
}
