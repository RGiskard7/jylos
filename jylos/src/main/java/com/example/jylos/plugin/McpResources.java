package com.example.jylos.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import com.example.jylos.config.LoggerConfig;

/**
 * The MCP resources the plugins offer to agents ({@link PluginContext#registerMcpResource}),
 * which the MCP server lists and serves next to its own: such as the guide to the format of a
 * base, {@code jylos://guides/bases}. As with {@link McpTools}, this registry is how a plugin
 * offers something the MCP server serves without either seeing the other's code.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class McpResources {

    /**
     * One resource.
     *
     * @param pluginId    the plugin that offers it
     * @param uri         its address, {@code jylos://…}
     * @param name        its name, for the agent
     * @param description what it is, for the agent
     * @param mimeType    its type, such as {@code text/markdown}
     * @param content     its text, read each time an agent reads it
     */
    public record Resource(String pluginId, String uri, String name, String description, String mimeType,
            Supplier<String> content) {
    }

    private static final Logger logger = LoggerConfig.getLogger(McpResources.class);
    /** {@code jylos://} and something after it, without spaces. */
    private static final Pattern URI = Pattern.compile("jylos://\\S+");
    private static final List<Resource> RESOURCES = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private McpResources() {
    }

    static boolean register(String pluginId, String uri, String name, String description, String mimeType,
            Supplier<String> content) {
        if (pluginId == null || uri == null || !URI.matcher(uri).matches() || content == null) {
            return false;
        }
        Resource offered = new Resource(pluginId, uri, name == null || name.isBlank() ? uri : name,
                description == null ? "" : description,
                mimeType == null || mimeType.isBlank() ? "text/plain" : mimeType, content);
        synchronized (RESOURCES) {
            int at = indexOf(uri);
            if (at >= 0 && !RESOURCES.get(at).pluginId().equals(pluginId)) {
                logger.warning("Plugin " + pluginId + " cannot offer the MCP resource " + uri + ": "
                        + RESOURCES.get(at).pluginId() + " has it");
                return false;
            }
            if (at >= 0) {
                RESOURCES.set(at, offered);
            } else {
                RESOURCES.add(offered);
            }
        }
        changed();
        return true;
    }

    /** Drops every resource of {@code pluginId} (it was turned off). */
    public static void unregisterAll(String pluginId) {
        boolean removed;
        synchronized (RESOURCES) {
            removed = pluginId != null && RESOURCES.removeIf(resource -> resource.pluginId().equals(pluginId));
        }
        if (removed) {
            changed();
        }
    }

    /** The resources, in the order they were offered. */
    public static List<Resource> all() {
        synchronized (RESOURCES) {
            return List.copyOf(RESOURCES);
        }
    }

    /** Runs {@code listener} each time a resource comes, goes or is replaced, on the thread that changed it. */
    public static void addListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static int indexOf(String uri) {
        for (int i = 0; i < RESOURCES.size(); i++) {
            if (RESOURCES.get(i).uri().equals(uri)) {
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
                logger.log(Level.WARNING, "An MCP resource listener failed", e);
            }
        }
    }
}
