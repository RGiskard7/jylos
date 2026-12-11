package com.example.jylos.plugin.builtin.mcp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.example.jylos.plugin.McpToolResult;
import com.example.jylos.plugin.McpTools;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;

/**
 * Serves the tools other plugins offer ({@link McpTools}, such as Bases' {@code query_base})
 * next to this server's own, and keeps them in step: a tool offered, replaced or taken away
 * while the server runs is added, replaced or removed, and the clients are told the list
 * changed. A plugin's tool never takes the name of one of this server's own.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class PluginTools implements AutoCloseable {

    private static final Logger logger = Logger.getLogger(PluginTools.class.getName());

    private final McpSyncServer server;
    private final Set<String> ownNames;
    /** The tools served now, by name: the very record offered, so a replacement is seen. */
    private final Map<String, McpTools.Tool> served = new HashMap<>();
    private final Runnable listener = this::sync;

    /**
     * Serves the tools offered now, and those offered from now on.
     *
     * @param ownNames the names of the server's own tools
     */
    PluginTools(McpSyncServer server, Set<String> ownNames) {
        this.server = server;
        this.ownNames = Set.copyOf(ownNames);
        McpTools.addListener(listener);
        sync();
    }

    /** Serves what the plugins offer now. */
    synchronized void sync() {
        Map<String, McpTools.Tool> offered = new HashMap<>();
        for (McpTools.Tool tool : McpTools.all()) {
            if (ownNames.contains(tool.name())) {
                logger.fine("The MCP tool " + tool.name() + " of " + tool.pluginId()
                        + " has the name of one of the server's own and is not served");
                continue;
            }
            offered.put(tool.name(), tool);
        }
        boolean changed = false;
        for (String name : List.copyOf(served.keySet())) {
            if (offered.get(name) != served.get(name)) {
                remove(name);
                changed = true;
            }
        }
        for (McpTools.Tool tool : offered.values()) {
            if (!served.containsKey(tool.name())) {
                try {
                    server.addTool(spec(tool));
                    served.put(tool.name(), tool);
                    changed = true;
                } catch (RuntimeException e) {
                    logger.log(Level.WARNING, "Could not serve the MCP tool " + tool.name(), e);
                }
            }
        }
        if (changed) {
            try {
                server.notifyToolsListChanged();
            } catch (RuntimeException e) {
                logger.log(Level.FINE, "Could not tell the clients the tools changed", e);
            }
        }
    }

    private void remove(String name) {
        served.remove(name);
        try {
            server.removeTool(name);
        } catch (RuntimeException e) {
            logger.log(Level.FINE, "Could not take away the MCP tool " + name, e);
        }
    }

    /** Stops following the plugins' tools (the server is stopping). */
    @Override
    public void close() {
        McpTools.removeListener(listener);
    }

    /** A plugin's tool as the server serves it: its handler's result, or its exception as an error. */
    static SyncToolSpecification spec(McpTools.Tool tool) {
        Tool described = Tool.builder(tool.name(), tool.inputSchema())
                .description(tool.description())
                .annotations(tool.hints().readOnly() ? McpSupport.readOnly()
                        : McpSupport.writes(tool.hints().destructive(), tool.hints().idempotent()))
                .build();
        return SyncToolSpecification.builder()
                .tool(described)
                .callHandler((exchange, request) -> {
                    Map<String, Object> arguments = request.arguments() != null ? request.arguments() : Map.of();
                    try {
                        McpToolResult result = tool.handler().call(arguments);
                        if (result == null) {
                            return McpSupport.errorResult("The tool " + tool.name() + " gave nothing back.");
                        }
                        CallToolResult.Builder built = CallToolResult.builder()
                                .addTextContent(result.text() != null ? result.text() : "")
                                .isError(result.error());
                        if (result.data() != null) {
                            built.structuredContent(result.data());
                        }
                        return built.build();
                    } catch (Exception | LinkageError e) {
                        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                        return McpSupport.errorResult(message);
                    }
                })
                .build();
    }
}
