package com.example.jylos.plugin.builtin.bases;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The view last chosen in each base's tab, for the session: the one it shows when drawn again,
 * and the one the commands act on.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesSelection {

    private final Map<String, Integer> chosen = new ConcurrentHashMap<>();

    /** The view at {@code index} was chosen in the tab of {@code file}. */
    void choose(String file, int index) {
        if (file != null && index >= 0) {
            chosen.put(file, index);
        }
    }

    /** The view last chosen in the tab of {@code file}; the first when none was. */
    int of(String file) {
        return file == null ? 0 : chosen.getOrDefault(file, 0);
    }

    /** A base renamed: its choice follows it. */
    void moved(String from, String to) {
        Integer index = from == null ? null : chosen.remove(from);
        if (index != null && to != null) {
            chosen.put(to, index);
        }
    }
}
