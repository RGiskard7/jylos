package com.example.jylos.plugin;

/**
 * Draws a kind of file of the vault that is not a note (a {@code .base}, say): in its own tab,
 * and where a note embeds it ({@code ![[Books.base]]}, {@code ![[Books.base#View]]}) in the
 * reading view and in the editor's Live Preview. Registered with
 * {@link PluginContext#registerFileView}.
 *
 * <h2>Threading and cost</h2>
 * <p>Called on a background thread, never on the JavaFX Application Thread, each time the
 * page or the embed is drawn again (the file or the note showing it changed, the theme
 * changed), so it may read notes but should stay proportionate to its work.</p>
 *
 * <h2>Returned markup</h2>
 * <p>The HTML goes into the page as it is, with no styles of the plugin's around it: put the
 * {@code <style>} it needs in it, and escape anything taken from the vault. Script does not
 * run (the reading view's Content-Security-Policy); controls that switch something without
 * script (radio buttons and CSS) work, marked {@code data-jylos-interactive} for Live Preview,
 * and {@link PluginContext#actionLink} reaches the plugin.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
@FunctionalInterface
public interface FileViewRenderer {

    /**
     * Draws one file.
     *
     * @param request the file, its text, and where it is shown
     * @return the HTML to show, or {@code null} to show a notice that it could not be drawn
     */
    String render(FileViewRequest request);
}
