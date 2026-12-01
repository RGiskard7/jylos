package com.example.jylos.ui.components;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.service.LinkSuggestion;
import com.example.jylos.ui.theme.ActiveThemePalette;
import com.example.jylos.ui.web.HtmlView;
import com.example.jylos.ui.web.JavaFxHtmlView;
import com.example.jylos.util.MarkdownPreview;
import com.example.jylos.util.ThemePalette;
import com.example.jylos.util.WikiLinkResolver;
import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javafx.application.Platform;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;

/**
 * JavaFX host for the offline CodeMirror 6 Markdown editor.
 *
 * <p>The component is the only Java-to-JavaScript boundary for text editing. It
 * owns the embedded editor page (an {@link HtmlView}), keeps a Java-side text
 * snapshot, and exposes typed operations used by the editor controller. Domain
 * state and persistence remain outside this class.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.0
 */
public final class MarkdownEditorView extends StackPane implements TextEditing {

    private static final Logger logger = LoggerConfig.getLogger(MarkdownEditorView.class);
    private static final Gson GSON = new Gson();
    private static final String HTML_RESOURCE = "/com/example/jylos/ui/editor/editor.html";
    private static final String BUNDLE_RESOURCE = "/com/example/jylos/ui/editor/editor.bundle.js";
    private static final String BUNDLE_PLACEHOLDER = "/*__JYLOS_EDITOR_BUNDLE__*/";

    /** The editor page (CodeMirror) and the way to talk to it. */
    private final JavaFxHtmlView page = new JavaFxHtmlView();
    private final EditorBridge bridge = new EditorBridge();
    private final Queue<Runnable> pendingActions = new ArrayDeque<>();
    private final ContextMenu editorContextMenu = new ContextMenu();
    private final MenuItem undoMenuItem = new MenuItem();
    private final MenuItem redoMenuItem = new MenuItem();
    private final MenuItem cutMenuItem = new MenuItem();
    private final MenuItem copyMenuItem = new MenuItem();
    private final MenuItem pasteMenuItem = new MenuItem();
    private final MenuItem selectAllMenuItem = new MenuItem();

    private Consumer<String> textChangeListener = text -> {
    };
    private BiConsumer<String, Boolean> wikiLinkHandler = (title, newTab) -> {
    };
    private Consumer<String> externalLinkHandler = url -> {
    };
    private Function<String, String> imageSourceResolver = source -> "";
    private Function<String, List<String>> linkHeadings = link -> List.of();
    private Consumer<String> tagHandler = tag -> {
    };
    private Consumer<String> actionHandler = link -> {
    };
    /** KaTeX is loaded into the editor page the first time a note has math. */
    private boolean mathLoaded;
    private UnaryOperator<String> insertionTransformer = UnaryOperator.identity();
    private String text = "";
    private boolean ready;
    private boolean darkTheme;
    private String accent = "";
    private double fontSize = 14;
    private boolean livePreviewEnabled = true;
    private boolean readableLineLength = false;
    private boolean editable;
    /** Plugin-rendered fenced blocks for the current document; see {@link #setBlockRenders}. */
    private Map<String, String> blockRenders = Map.of();
    private Map<String, String> labels = Map.of(
            "undo", "Undo",
            "redo", "Redo",
            "cut", "Cut",
            "copy", "Copy",
            "paste", "Paste",
            "selectAll", "Select All");

    public MarkdownEditorView() {
        getStyleClass().add("markdown-editor-view");
        page.getStyleClass().add("markdown-editor-webview");
        page.setContextMenuEnabled(false);
        page.setMinSize(0, 0);
        page.setPrefSize(0, 0);
        getChildren().add(page);
        installDesktopEditingIntegration();

        page.exposeBridge("javaEditor", bridge);
        page.onLoaded(this::initializeBridge);
        page.loadHtml(loadEditorHtml());
    }

    /** Sets the listener invoked after user or command-driven document changes. */
    public void setTextChangeListener(Consumer<String> listener) {
        textChangeListener = listener != null ? listener : text -> {
        };
    }

    /** Sets the plugin-backed transformation used by semantic editor insertions. */
    public void setInsertionTransformer(UnaryOperator<String> transformer) {
        insertionTransformer = transformer != null ? transformer : UnaryOperator.identity();
    }

    /**
     * Sets the handlers used by links followed in the editor: a note's link (and whether it
     * opens in a new tab: the middle button, or Cmd/Ctrl+Shift+click), and an external one.
     */
    public void setLinkHandlers(BiConsumer<String, Boolean> wikiLinks, Consumer<String> externalLinks) {
        wikiLinkHandler = wikiLinks != null ? wikiLinks : (title, newTab) -> {
        };
        externalLinkHandler = externalLinks != null ? externalLinks : url -> {
        };
    }

    /** What a Cmd/Ctrl+click on a {@code #tag} in Live Preview does (given the tag without {@code #}). */
    /** Runs a plugin action clicked in a rendered block (an element marked {@code data-jylos-action}). */
    public void setActionHandler(Consumer<String> handler) {
        this.actionHandler = handler != null ? handler : link -> {
        };
    }

    public void setTagHandler(Consumer<String> handler) {
        tagHandler = handler != null ? handler : tag -> {
        };
    }

    /** Sets the resolver that converts relative Markdown image paths to WebView-safe URIs. */
    public void setImageSourceResolver(Function<String, String> resolver) {
        imageSourceResolver = resolver != null ? resolver : source -> "";
    }

    /** Replaces the document and starts a fresh undo history. */
    public void setText(String value) {
        text = value != null ? value : "";
        if (ready) {
            // setDocument() builds a fresh CodeMirror state, which discards the block
            // renders held in it. They belong to the previous document anyway; the owning
            // controller pushes the new note's renders right after loading it.
            blockRenders = Map.of();
            execute("window.JylosEditor.setDocument(" + GSON.toJson(text) + ")");
            loadMathIfNeeded(text);
        }
    }

    /**
     * Loads the bundled KaTeX into the editor page the first time a document has math, and
     * tells Live Preview it can draw it. Notes without math never pay for it.
     */
    private void loadMathIfNeeded(String content) {
        if (mathLoaded || !ready || !MarkdownPreview.mightContainMath(content)) {
            return;
        }
        mathLoaded = true;
        execute(MarkdownPreview.katexScript());
        execute("(function(){var s=document.createElement('style');s.textContent="
                + GSON.toJson(MarkdownPreview.katexStylesheet())
                + ";document.head.appendChild(s);})()");
        execute("window.JylosEditor.setMathReady()");
    }

    /**
     * Supplies the HTML the Live Preview shows in place of plugin-claimed fenced blocks,
     * keyed as {@code language + "\n" + trimmed body}.
     *
     * <p>Pushed from the owning controller rather than fetched by the editor: JavaScript
     * in a {@code WebView} runs on the JavaFX Application Thread, so letting the editor
     * call back into Java while building decorations would run plugin code — and its I/O —
     * on the UI thread during scrolling.</p>
     *
     * @param renders block key to HTML; an empty map clears any previous results
     */
    public void setBlockRenders(Map<String, String> renders) {
        blockRenders = renders != null ? Map.copyOf(renders) : Map.of();
        whenReady(() -> execute("window.JylosEditor.setBlockRenders(" + GSON.toJson(blockRenders) + ")"));
    }

    /** Returns the latest editor snapshot without crossing the JavaScript bridge. */
    @Override
    public String getText() {
        return text;
    }

    public void clear() {
        setText("");
    }

    public String getSelectedText() {
        return stringResult("window.JylosEditor.getSelectedText()", "");
    }

    @Override
    public int getSelectionStart() {
        return intResult("window.JylosEditor.getSelectionFrom()", 0);
    }

    @Override
    public int getSelectionEnd() {
        return intResult("window.JylosEditor.getSelectionTo()", getSelectionStart());
    }

    /**
     * Where the document is shown now, as the position of {@code noteId} (its reading scroll
     * is not the editor's to know: 0); {@code null} before the editor page is ready.
     */
    public NotePosition viewPosition(String noteId) {
        String json = stringResult("window.JylosEditor.getViewPosition()", null);
        if (json == null) {
            return null;
        }
        JsonObject at = JsonParser.parseString(json).getAsJsonObject();
        return new NotePosition(noteId, at.get("top").getAsInt(), at.get("offset").getAsDouble(),
                at.get("anchor").getAsInt(), at.get("head").getAsInt(), 0);
    }

    /**
     * Shows the document where {@code position} says (its first line in sight and its
     * selection), or at its top with the caret at its start for {@code null}.
     */
    public void showViewPosition(NotePosition position) {
        String json = position == null ? "null" : GSON.toJson(Map.of("top", position.editorTop(),
                "offset", position.editorOffset(), "anchor", position.selectionAnchor(),
                "head", position.selectionHead()));
        whenReady(() -> execute("window.JylosEditor.setViewPosition(" + json + ")"));
    }

    public int getCaretPosition() {
        return intResult("window.JylosEditor.getCaretPosition()", 0);
    }

    public void replaceSelection(String value) {
        replaceSelection(value, -1);
    }

    @Override
    public void replaceSelection(String value, int cursorOffset) {
        String insertion = value != null ? value : "";
        whenReady(() -> execute("window.JylosEditor.replaceSelection("
                + GSON.toJson(insertion) + "," + cursorOffset + ")"));
    }

    public void replaceRange(int from, int to, String value, int caretPosition) {
        String insertion = value != null ? value : "";
        whenReady(() -> execute("window.JylosEditor.replaceRange("
                + from + "," + to + "," + GSON.toJson(insertion) + "," + caretPosition + ")"));
    }

    /** Applies a whole-document transformation as one undoable edit. */
    public void replaceDocument(String value) {
        String replacement = value != null ? value : "";
        whenReady(() -> execute("window.JylosEditor.replaceDocument(" + GSON.toJson(replacement) + ")"));
    }

    public boolean undo() {
        return editable && booleanResult("window.JylosEditor.undo()", false);
    }

    public boolean redo() {
        return editable && booleanResult("window.JylosEditor.redo()", false);
    }

    public void cut() {
        if (!editable) return;
        whenReady(() -> execute("window.JylosEditor.cut()"));
    }

    public void copy() {
        whenReady(() -> execute("window.JylosEditor.copy()"));
    }

    public void paste() {
        if (!editable) return;
        whenReady(() -> execute("window.JylosEditor.paste()"));
    }

    public void selectAll() {
        whenReady(() -> execute("window.JylosEditor.selectAll()"));
    }

    public void openSearch() {
        whenReady(() -> execute("window.JylosEditor.openSearch()"));
    }

    public void openReplace() {
        whenReady(() -> execute("window.JylosEditor.openReplace()"));
    }

    /** The notes {@code [[} suggests while a link is typed (see {@link LinkSuggestion}). */
    public void setLinkSuggestions(List<LinkSuggestion> notes) {
        List<LinkSuggestion> snapshot = notes != null ? List.copyOf(notes) : List.of();
        whenReady(() -> execute("window.JylosEditor.setLinkSuggestions(" + GSON.toJson(snapshot) + ")"));
    }

    /** The headings of the note a link names, for {@code [[Nota#}. */
    public void setLinkHeadingsProvider(Function<String, List<String>> provider) {
        linkHeadings = provider != null ? provider : link -> List.of();
    }

    public void setEditorLabels(Map<String, String> values) {
        labels = values != null ? Map.copyOf(values) : Map.of();
        updateContextMenuLabels();
        whenReady(() -> execute("window.JylosEditor.setLabels(" + GSON.toJson(labels) + ")"));
    }

    /** Dark or light, the accent chosen in Preferences, and the colours of the external theme in use. */
    public void setEditorTheme(boolean dark, String accentColor) {
        darkTheme = dark;
        accent = accentColor != null ? accentColor : "";
        ThemePalette palette = ActiveThemePalette.get();
        whenReady(() -> execute("window.JylosEditor.setTheme(" + themeConfig(darkTheme, accent, palette) + ")"));
    }

    /**
     * The theme as the editor page takes it. The page keeps what it was told before, so without
     * a palette it is told {@code null}, to go back to its own colours.
     */
    static String themeConfig(boolean dark, String accent, ThemePalette palette) {
        JsonObject config = new JsonObject();
        config.addProperty("dark", dark);
        config.addProperty("accent", accent != null ? accent : "");
        if (palette == null) {
            config.add("palette", JsonNull.INSTANCE);
        } else {
            JsonObject colours = new JsonObject();
            colours.addProperty("background", palette.background());
            colours.addProperty("foreground", palette.text());
            colours.addProperty("muted", palette.muted());
            colours.addProperty("panel", palette.header());
            colours.addProperty("surface", palette.surface());
            colours.addProperty("border", palette.border());
            // The accent behind selected text would hide it; the hover colour is soft enough.
            colours.addProperty("selection", palette.hover());
            colours.addProperty("accent", palette.accent());
            config.add("palette", colours);
        }
        // toString(), not Gson.toJson: Gson leaves out a null member, and the page would keep the last palette.
        return config.toString();
    }

    public void setEditorFontSize(double size) {
        fontSize = Math.max(10, Math.min(36, size));
        whenReady(() -> execute("window.JylosEditor.setFontSize(" + fontSize + ")"));
    }

    /**
     * Places the caret at the given character offset and scrolls its line to the top of the
     * editor (going to a heading), or as near as the end of the document allows.
     */
    public void scrollToPosition(int offset) {
        int safeOffset = Math.max(0, offset);
        whenReady(() -> execute("window.JylosEditor.scrollToOffset(" + safeOffset + ")"));
    }

    /** Enables or disables source-backed Live Preview without replacing the document. */
    public void setLivePreviewEnabled(boolean enabled) {
        livePreviewEnabled = enabled;
        whenReady(() -> execute("window.JylosEditor.setLivePreviewEnabled(" + enabled + ")"));
    }

    /** Returns the selected Markdown presentation mode. */
    public boolean isLivePreviewEnabled() {
        return livePreviewEnabled;
    }

    /** Obsidian-style centered content column: caps editor width, margins fill the rest. */
    public void setReadableLineLength(boolean enabled) {
        readableLineLength = enabled;
        whenReady(() -> execute("window.JylosEditor.setReadableLineLength(" + enabled + ")"));
    }

    /** Sets whether CodeMirror accepts document-changing commands and input. */
    public void setEditable(boolean value) {
        editable = value;
        whenReady(() -> execute("window.JylosEditor.setEditable(" + value + ")"));
    }

    /** Returns the editability selected by the owning editor controller. */
    public boolean isEditable() {
        return editable;
    }

    public void resetUndoHistory() {
        setText(text);
    }

    @Override
    public void requestFocus() {
        super.requestFocus();
        whenReady(() -> execute("window.JylosEditor.focus()"));
    }

    /** The editor page, for tests that look into it. */
    HtmlView page() {
        return page;
    }

    private void initializeBridge() {
        try {
            Map<String, Object> config = Map.of(
                    "dark", darkTheme,
                    "accent", accent,
                    "fontSize", fontSize,
                    "labels", labels,
                    "livePreview", livePreviewEnabled,
                    "readableLineLength", readableLineLength,
                    "editable", editable);
            String colourEmoji = MarkdownPreview.colourEmojiOverride(System.getProperty("os.name", ""));
            if (!colourEmoji.isEmpty()) {
                execute(colourEmoji);
            }
            execute("window.JylosEditor.initialize(" + GSON.toJson(config) + ")");
            ready = true;
            execute("window.JylosEditor.setDocument(" + GSON.toJson(text) + ")");
            loadMathIfNeeded(text);
            while (!pendingActions.isEmpty()) {
                pendingActions.remove().run();
            }
        } catch (RuntimeException e) {
            logger.log(Level.SEVERE, "Could not initialize CodeMirror bridge", e);
        }
    }

    /**
     * Keeps desktop text conventions outside WebKit: JavaFX owns the native menu
     * and platform shortcuts, while CodeMirror remains the sole document editor.
     */
    private void installDesktopEditingIntegration() {
        undoMenuItem.setOnAction(event -> undo());
        redoMenuItem.setOnAction(event -> redo());
        cutMenuItem.setOnAction(event -> cut());
        copyMenuItem.setOnAction(event -> copy());
        pasteMenuItem.setOnAction(event -> paste());
        selectAllMenuItem.setOnAction(event -> selectAll());
        editorContextMenu.getItems().setAll(
                undoMenuItem,
                redoMenuItem,
                new SeparatorMenuItem(),
                cutMenuItem,
                copyMenuItem,
                pasteMenuItem,
                new SeparatorMenuItem(),
                selectAllMenuItem);
        editorContextMenu.setOnShowing(event -> refreshContextMenuState());
        updateContextMenuLabels();

        page.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED, event -> {
            if (!ready) {
                return;
            }
            refreshContextMenuState();
            ContextMenus.show(editorContextMenu, page, event.getScreenX(), event.getScreenY());
            event.consume();
        });
        page.addEventFilter(KeyEvent.KEY_PRESSED, this::handleDesktopShortcut);
    }

    private void handleDesktopShortcut(KeyEvent event) {
        // JavaFX-side focus is authoritative here: CodeMirror's own internal
        // `document.activeElement` state (queried via the JS bridge) can lag a
        // tick behind after switching notes/panels, silently dropping the
        // shortcut since JavaFX WebView has no native clipboard paste to fall
        // back on for a contentEditable element.
        if (!ready || !event.isShortcutDown() || event.isAltDown() || !page.hasFocus()) {
            return;
        }

        KeyCode code = event.getCode();
        if (code == KeyCode.C) {
            copy();
        } else if (code == KeyCode.A) {
            selectAll();
        } else if (!editable) {
            return;
        } else if (code == KeyCode.X) {
            cut();
        } else if (code == KeyCode.V) {
            paste();
        } else if (code == KeyCode.Z) {
            if (event.isShiftDown()) {
                redo();
            } else {
                undo();
            }
        } else if (code == KeyCode.Y) {
            redo();
        } else {
            return;
        }
        event.consume();
    }

    private void refreshContextMenuState() {
        boolean hasSelection = booleanResult("window.JylosEditor.hasSelection()", false);
        undoMenuItem.setDisable(!editable || !booleanResult("window.JylosEditor.canUndo()", false));
        redoMenuItem.setDisable(!editable || !booleanResult("window.JylosEditor.canRedo()", false));
        cutMenuItem.setDisable(!editable || !hasSelection);
        copyMenuItem.setDisable(!hasSelection);
        pasteMenuItem.setDisable(!editable || !Clipboard.getSystemClipboard().hasString());
        selectAllMenuItem.setDisable(text.isEmpty());
    }

    private void updateContextMenuLabels() {
        undoMenuItem.setText(label("undo", "Undo"));
        redoMenuItem.setText(label("redo", "Redo"));
        cutMenuItem.setText(label("cut", "Cut"));
        copyMenuItem.setText(label("copy", "Copy"));
        pasteMenuItem.setText(label("paste", "Paste"));
        selectAllMenuItem.setText(label("selectAll", "Select All"));
    }

    private String label(String key, String fallback) {
        String value = labels.get(key);
        return value != null && !value.isBlank() ? value : fallback;
    }

    private String loadEditorHtml() {
        String html = readResource(HTML_RESOURCE);
        String bundle = readResource(BUNDLE_RESOURCE);
        if (!html.contains(BUNDLE_PLACEHOLDER)) {
            throw new IllegalStateException("CodeMirror HTML template is missing its bundle placeholder");
        }
        return html.replace(BUNDLE_PLACEHOLDER, bundle);
    }

    private String readResource(String resource) {
        try (InputStream stream = MarkdownEditorView.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Missing editor resource: " + resource);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read editor resource: " + resource, e);
        }
    }

    void whenReady(Runnable action) {
        Objects.requireNonNull(action, "action");
        if (ready) {
            action.run();
        } else {
            pendingActions.add(action);
        }
    }

    private Object execute(String script) {
        return page.evaluate(script);
    }

    private String stringResult(String script, String fallback) {
        if (!ready) {
            return fallback;
        }
        Object value = execute(script);
        return value instanceof String string ? string : fallback;
    }

    private int intResult(String script, int fallback) {
        if (!ready) {
            return fallback;
        }
        Object value = execute(script);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private boolean booleanResult(String script, boolean fallback) {
        if (!ready) {
            return fallback;
        }
        Object value = execute(script);
        return value instanceof Boolean result ? result : fallback;
    }

    private String transformInsertion(String value) {
        String input = value != null ? value : "";
        String transformed = insertionTransformer.apply(input);
        return transformed != null ? transformed : input;
    }

    /** Java object exposed only to the locally bundled editor page. */
    public final class EditorBridge {
        public void onDocumentChanged(String content) {
            text = content != null ? content : "";
            loadMathIfNeeded(text);
            textChangeListener.accept(text);
        }

        public String transformInsertion(String content) {
            return MarkdownEditorView.this.transformInsertion(content);
        }

        /** The headings of the note {@code link} names, as a JSON list, for {@code [[Nota#}. */
        public String headingsOf(String link) {
            List<String> headings = link != null && !link.isBlank() ? linkHeadings.apply(link) : null;
            return GSON.toJson(headings != null ? headings : List.of());
        }

        public void copyToClipboard(String content) {
            ClipboardContent clipboardContent = new ClipboardContent();
            clipboardContent.putString(content != null ? content : "");
            Clipboard.getSystemClipboard().setContent(clipboardContent);
        }

        public String readClipboard() {
            Clipboard clipboard = Clipboard.getSystemClipboard();
            return clipboard.hasString() ? clipboard.getString() : "";
        }

        public void openNote(String title) {
            follow(title, false);
        }

        /** A note's link followed with the middle button or Cmd/Ctrl+Shift: in a new tab. */
        public void openNoteInNewTab(String title) {
            follow(title, true);
        }

        private void follow(String title, boolean newTab) {
            // The link as written (folder path kept), so the right one of two same-named notes
            // opens, and its heading or block, so it opens there.
            String path = WikiLinkResolver.internalLinkPath(title);
            String subpath = WikiLinkResolver.subpathOf(title);
            String resolvedTitle = path != null && subpath != null ? path + "#" + subpath : path;
            String link = resolvedTitle != null ? resolvedTitle : title != null ? title : "";
            Platform.runLater(() -> wikiLinkHandler.accept(link, newTab));
        }

        public void openTag(String tag) {
            if (tag != null && !tag.isBlank()) {
                Platform.runLater(() -> tagHandler.accept(tag));
            }
        }

        public void openExternal(String url) {
            Platform.runLater(() -> externalLinkHandler.accept(url != null ? url : ""));
        }

        /** A click on an element a plugin marked with {@code data-jylos-action}: its link. */
        public void pluginAction(String link) {
            Platform.runLater(() -> actionHandler.accept(link));
        }

        public void openMarkdownLink(String target) {
            followMarkdownLink(target, false);
        }

        /** A Markdown link followed with the middle button or Cmd/Ctrl+Shift: a note's, in a new tab. */
        public void openMarkdownLinkInNewTab(String target) {
            followMarkdownLink(target, true);
        }

        private void followMarkdownLink(String target, boolean newTab) {
            String path = WikiLinkResolver.internalLinkPath(target);
            String subpath = WikiLinkResolver.subpathOf(target != null ? WikiLinkResolver.urlDecode(target) : null);
            String title = path != null && subpath != null ? path + "#" + subpath : path;
            if (title != null) {
                Platform.runLater(() -> wikiLinkHandler.accept(title, newTab));
            } else {
                Platform.runLater(() -> externalLinkHandler.accept(target != null ? target : ""));
            }
        }

        public String resolveImageSource(String source) {
            String resolved = imageSourceResolver.apply(source != null ? source : "");
            return resolved != null ? resolved : "";
        }

        /** An image the editor could not draw (WebP): answered later with a PNG copy, or "". */
        public void convertImage(String id, String source) {
            WebViewImages.convert(page, WebViewImages.EDITOR, id, source);
        }

        /**
         * Rasterises an emoji for the editor's emoji decoration, reusing the same cache
         * and bundled font as the Preview (see {@link MarkdownPreview}). The editor asks
         * for every emoji where the WebView draws no colour emoji, and elsewhere only for
         * sequences it cannot draw whole (skin tones, ZWJ, flags, keycaps).
         */
        public String rasterizeEmoji(String run) {
            String dataUri = MarkdownPreview.rasterizeEmojiRun(run, darkTheme);
            return dataUri != null ? dataUri : "";
        }

        public void onEditorError(String message) {
            Platform.runLater(() -> logger.severe("CodeMirror error: " + message));
        }
    }
}
