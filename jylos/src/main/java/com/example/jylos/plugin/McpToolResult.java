package com.example.jylos.plugin;

import java.util.Map;

/**
 * What a plugin's MCP tool gives back: a text for the agent to read, optionally the same as
 * data (an object it can read field by field), and whether the call failed.
 *
 * @param text  what the agent reads
 * @param data  the result as an object (JSON), or {@code null}
 * @param error whether the call failed; {@code text} then says why
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public record McpToolResult(String text, Map<String, Object> data, boolean error) {

    /** A text. */
    public static McpToolResult of(String text) {
        return new McpToolResult(text, null, false);
    }

    /** A text and the same as data. */
    public static McpToolResult of(String text, Map<String, Object> data) {
        return new McpToolResult(text, data, false);
    }

    /** A failed call, and why. */
    public static McpToolResult error(String message) {
        return new McpToolResult(message, null, true);
    }
}
