package com.example.jylos.plugin;

import com.example.jylos.data.models.Note;

/**
 * What a {@link FileViewRenderer} draws: a file of the vault and where it is shown.
 *
 * @param file      the file as the link names it ({@code Books.base}, {@code Folder/Books.base});
 *                  in its own tab, its path from the vault's root
 * @param content   the file's text as saved
 * @param subpath   what follows {@code #} in the embed ({@code ![[Books.base#View]]}: {@code View}),
 *                  or {@code null}
 * @param source    the note showing it: the note that embeds it, or the file itself in its own
 *                  tab; {@code null} when unknown
 * @param darkTheme whether the page it goes into is dark
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public record FileViewRequest(String file, String content, String subpath, Note source, boolean darkTheme) {
}
