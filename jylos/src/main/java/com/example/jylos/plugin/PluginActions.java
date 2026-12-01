package com.example.jylos.plugin;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * The links of plugin actions: {@code jylos://plugin/<pluginId>/<action>?key=value&…}, with
 * keys and values URL-encoded.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
public final class PluginActions {

    static final String PREFIX = "jylos://plugin/";

    /** A link split into its plugin, action and parameters. */
    public record Action(String pluginId, String action, Map<String, String> parameters) {
    }

    private PluginActions() {
    }

    static String link(String pluginId, String action, Map<String, String> parameters) {
        StringJoiner query = new StringJoiner("&");
        if (parameters != null) {
            parameters.forEach((key, value) -> query.add(encode(key) + "=" + encode(value)));
        }
        return PREFIX + encode(pluginId) + "/" + encode(action) + (query.length() > 0 ? "?" + query : "");
    }

    /** The action a link names, or {@code null} when it is not a plugin action's link. */
    public static Action parse(String link) {
        if (link == null || !link.startsWith(PREFIX)) {
            return null;
        }
        String rest = link.substring(PREFIX.length());
        int question = rest.indexOf('?');
        String path = question >= 0 ? rest.substring(0, question) : rest;
        int slash = path.indexOf('/');
        if (slash <= 0 || slash == path.length() - 1) {
            return null;
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        if (question >= 0) {
            for (String pair : rest.substring(question + 1).split("&")) {
                if (pair.isEmpty()) {
                    continue;
                }
                int equals = pair.indexOf('=');
                String key = decode(equals >= 0 ? pair.substring(0, equals) : pair);
                parameters.put(key, equals >= 0 ? decode(pair.substring(equals + 1)) : "");
            }
        }
        return new Action(decode(path.substring(0, slash)), decode(path.substring(slash + 1)), parameters);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text == null ? "" : text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String decode(String text) {
        return URLDecoder.decode(text.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
