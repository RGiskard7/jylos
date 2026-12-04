package com.example.jylos.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import com.example.jylos.config.LoggerConfig;

/**
 * The MCP tools the plugins offer to agents ({@link PluginContext#registerMcpTool}), which the
 * MCP server publishes next to its own: such as Bases' {@code query_base}. The plugins do not
 * see each other's code; this registry is how one offers a tool the other serves.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public final class McpTools {

    /**
     * One tool.
     *
     * @param pluginId    the plugin that offers it
     * @param name        its name, as agents call it
     * @param description what it does, for the agent
     * @param inputSchema its arguments, as a JSON Schema object
     * @param hints       what it does to the vault, for the agent's client
     * @param handler     what it does
     */
    public record Tool(String pluginId, String name, String description, Map<String, Object> inputSchema,
            McpToolHints hints, McpToolHandler handler) {
    }

    private static final Logger logger = LoggerConfig.getLogger(McpTools.class);
    /** As MCP clients accept a tool name: lower case, digits and {@code _}, from a letter, up to 64. */
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{0,63}");
    private static final List<Tool> TOOLS = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private McpTools() {
    }

    static boolean register(String pluginId, String name, String description, Map<String, Object> inputSchema,
            McpToolHints hints, McpToolHandler handler) {
        if (pluginId == null || name == null || !NAME.matcher(name).matches() || handler == null) {
            return false;
        }
        // In its order (the agent reads the arguments as written), and closed to later changes.
        Map<String, Object> schema = Collections.unmodifiableMap(
                inputSchema != null ? new LinkedHashMap<>(inputSchema) : Map.of("type", "object"));
        Tool offered = new Tool(pluginId, name, description == null ? "" : description, schema,
                hints != null ? hints : McpToolHints.writes(true, false), handler);
        synchronized (TOOLS) {
            int at = indexOf(name);
            if (at >= 0 && !TOOLS.get(at).pluginId().equals(pluginId)) {
                logger.warning("Plugin " + pluginId + " cannot offer the MCP tool " + name + ": "
                        + TOOLS.get(at).pluginId() + " has it");
                return false;
            }
            if (at >= 0) {
                TOOLS.set(at, offered);
            } else {
                TOOLS.add(offered);
            }
        }
        changed();
        return true;
    }

    /** Drops every tool of {@code pluginId} (it was turned off). */
    public static void unregisterAll(String pluginId) {
        boolean removed;
        synchronized (TOOLS) {
            removed = pluginId != null && TOOLS.removeIf(tool -> tool.pluginId().equals(pluginId));
        }
        if (removed) {
            changed();
        }
    }

    /** The tools, in the order they were offered. */
    public static List<Tool> all() {
        synchronized (TOOLS) {
            return List.copyOf(TOOLS);
        }
    }

    /** Runs {@code listener} each time a tool comes, goes or is replaced, on the thread that changed it. */
    public static void addListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static int indexOf(String name) {
        for (int i = 0; i < TOOLS.size(); i++) {
            if (TOOLS.get(i).name().equals(name)) {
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
                logger.log(Level.WARNING, "An MCP tool listener failed", e);
            }
        }
    }
}
