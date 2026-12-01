package com.example.jylos.ui.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.util.ThemePalette;

/**
 * A theme's colours reach the editor, the reading view and the graph: an external theme's over its
 * base, and the built-in light and dark themes' own variables.
 */
class ActiveThemePaletteTest {

    @AfterEach
    void forget() {
        ActiveThemePalette.set(null);
    }

    @Test
    void anExternalThemeGivesItsColoursOverItsBase(@TempDir Path dir) throws Exception {
        Path css = dir.resolve("theme.css");
        Files.writeString(css, ".root { -fx-base-bg: #282828; -fx-text-main: #ebdbb2; }");
        ThemeCatalog.ThemeDescriptor theme = new ThemeCatalog.ThemeDescriptor("gruvbox", "Gruvbox", "external",
                css.toUri().toString(), true, "dark");
        ThemeCommand command = new ThemeCommand();

        ThemePalette palette = command.externalPalette(theme, command.resolveBuiltinStylesheet("dark", ThemeCommand.class));

        assertEquals("#282828", palette.background());
        assertEquals("#ebdbb2", palette.text());
        assertEquals("#33353d", palette.border(), "the dark base's, which the theme leaves");
    }

    @Test
    void theBuiltInThemesGiveTheirOwnVariables() {
        ThemeCommand command = new ThemeCommand();

        ThemePalette dark = command.builtinPalette(command.resolveBuiltinStylesheet("dark", ThemeCommand.class));
        ThemePalette light = command.builtinPalette(command.resolveBuiltinStylesheet("light", ThemeCommand.class));

        assertEquals("#18191d", dark.background(), "graphite with a cool tint, not the old grey");
        assertEquals("#e3e4e8", dark.text());
        assertEquals("#8ea0ff", dark.accent());
        assertEquals("#5563d6", dark.selection());
        assertEquals("#868a94", dark.faint(), "the later .root block's, which wins in the window too");
        assertEquals("#fafafa", light.background());
        assertEquals("#1f2024", light.text());
        assertEquals("#5563d6", light.accent());
    }

    @Test
    void aThemeWithoutItsOwnBaseUsesOnlyItsStylesheet(@TempDir Path dir) throws Exception {
        Path css = dir.resolve("theme.css");
        Files.writeString(css, ".root { -fx-accent: #d79921; }");
        ThemeCatalog.ThemeDescriptor theme = new ThemeCatalog.ThemeDescriptor("partial", "Partial", "external",
                css.toUri().toString(), true, "none");

        assertNull(new ThemeCommand().externalPalette(theme, null), "no background or text: nothing to follow");
    }

    @Test
    void theActivePaletteIsTheOneSetLast() {
        ThemePalette palette = ThemePalette.fromStylesheets(List.of(
                ".root { -fx-base-bg: #282828; -fx-text-main: #ebdbb2; }"));

        ActiveThemePalette.set(palette);
        assertEquals(palette, ActiveThemePalette.get());
        ActiveThemePalette.set(null);
        assertNull(ActiveThemePalette.get());
    }
}
