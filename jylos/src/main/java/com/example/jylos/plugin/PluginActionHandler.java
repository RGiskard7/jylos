package com.example.jylos.plugin;

import java.util.Map;

/**
 * What a plugin does when the reader clicks an element of its own output (a checkbox, a
 * button) marked with {@code data-jylos-action}, in the reading view or the editor's Live
 * Preview. See {@link PluginContext#registerActionHandler}.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
@FunctionalInterface
public interface PluginActionHandler {
    /**
     * Runs the action, on the JavaFX Application Thread.
     *
     * @param parameters the query parameters of the action's link, decoded
     */
    void run(Map<String, String> parameters);
}
