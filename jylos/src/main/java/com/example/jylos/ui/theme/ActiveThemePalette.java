package com.example.jylos.ui.theme;

import com.example.jylos.util.ThemePalette;

/**
 * The colours of the theme in use, built-in or external, for what the window's stylesheets do not
 * reach (the editor, the reading view, the graph); {@code null} only if they could not be read,
 * and then each of those keeps its own. Set each time the theme is applied, before what depends
 * on it is redrawn.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.6.0
 */
public final class ActiveThemePalette {

    private static volatile ThemePalette current;

    private ActiveThemePalette() {
    }

    public static ThemePalette get() {
        return current;
    }

    static void set(ThemePalette palette) {
        current = palette;
    }
}
