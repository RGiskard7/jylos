package com.example.jylos.plugin;

import java.util.Map;

/**
 * What a plugin's MCP tool does when an agent calls it ({@link PluginContext#registerMcpTool}).
 * It runs on the MCP server's thread, not on the JavaFX Application Thread: it must not touch
 * the interface.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
@FunctionalInterface
public interface McpToolHandler {

    /**
     * @param arguments the call's arguments, as the tool's input schema describes them (numbers
     *                  as {@link Number}, lists as {@link java.util.List}, objects as {@link Map});
     *                  never {@code null}
     * @return what the agent gets back; a thrown exception reaches it as an error with its message
     */
    McpToolResult call(Map<String, Object> arguments) throws Exception;
}
