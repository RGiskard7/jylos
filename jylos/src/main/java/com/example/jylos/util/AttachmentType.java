package com.example.jylos.util;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Classifies a vault file by its extension so the UI can decide whether to open
 * it in the Markdown editor or in a native viewer (image / PDF).
 *
 * <p>Notes are identified by a relative path id that includes the extension
 * (e.g. {@code "Folder/Note.md"}, {@code "Assets/diagram.png"}), so the same
 * helper works on ids, filenames and paths.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 1.6.0
 */
public enum AttachmentType {

    /** Editable Markdown/plain-text note (the default). */
    MARKDOWN,
    /** A PDF document, shown in the paginated PDF viewer. */
    PDF,
    /** A raster image, shown in the image viewer. */
    IMAGE,
    /** An Obsidian-compatible JSON Canvas, shown in the canvas viewer. */
    CANVAS,
    /**
     * A base: views of the vault's notes defined in YAML (Obsidian's {@code .base}), shown by
     * the plugin that draws it, or as text without one.
     *
     * @since 2.9.0
     */
    BASE;

    /**
     * Image extensions the image viewer shows: the ones JavaFX decodes, plus WebP, read
     * through ImageIO. SVG and AVIF are left out: the viewer cannot draw them.
     */
    private static final Set<String> IMAGE_EXTENSIONS =
            Set.of("png", "jpg", "jpeg", "gif", "bmp", "webp");

    /** Markdown / text extensions handled by the editor. */
    private static final Set<String> TEXT_EXTENSIONS =
            Set.of("md", "markdown", "txt");

    /** All non-text extensions the vault should surface alongside notes. */
    public static final Set<String> ATTACHMENT_EXTENSIONS = buildAttachmentExtensions();

    private static Set<String> buildAttachmentExtensions() {
        var all = new HashSet<>(IMAGE_EXTENSIONS);
        all.add("pdf");
        all.add("canvas");
        all.add("base");
        return Set.copyOf(all);
    }

    /**
     * Returns the lowercase extension of a filename/path/id.
     *
     * @param name filename, path or note id
     * @return extension without the leading dot, or an empty string
     */
    public static String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        String lower = name.toLowerCase(Locale.ROOT);
        int slash = Math.max(lower.lastIndexOf('/'), lower.lastIndexOf('\\'));
        int dot = lower.lastIndexOf('.');
        return dot > slash && dot >= 0 ? lower.substring(dot + 1) : "";
    }

    /**
     * Classifies a filename/path/id.
     *
     * @param name filename, path or note id
     * @return detected type; unknown or text extensions map to {@link #MARKDOWN}
     */
    public static AttachmentType fromName(String name) {
        String ext = extensionOf(name);
        if (ext.equals("pdf")) {
            return PDF;
        }
        if (ext.equals("canvas")) {
            return CANVAS;
        }
        if (ext.equals("base")) {
            return BASE;
        }
        if (IMAGE_EXTENSIONS.contains(ext)) {
            return IMAGE;
        }
        return MARKDOWN;
    }

    /**
     * Checks whether a name points to a non-Markdown attachment.
     *
     * @param name filename, path or note id
     * @return true for image, PDF, canvas or base files
     */
    public static boolean isAttachment(String name) {
        return fromName(name) != MARKDOWN;
    }

    /**
     * Checks whether a file should appear in the vault document list.
     *
     * @param name filename, path or note id
     * @return true for Markdown/text notes or known attachments
     */
    public static boolean isSupportedVaultFile(String name) {
        String ext = extensionOf(name);
        return TEXT_EXTENSIONS.contains(ext) || ATTACHMENT_EXTENSIONS.contains(ext);
    }

    /**
     * Whether a file of this type is text read and written as it is, with no frontmatter of
     * Jylos's around it (a canvas, a base); a note is text too, but not this kind.
     *
     * @since 2.9.0
     */
    public boolean isText() {
        return this == CANVAS || this == BASE;
    }

    /** @return true when this type is not {@link #MARKDOWN} */
    public boolean isAttachment() {
        return this != MARKDOWN;
    }
}
