package com.example.jylos.ui.controller;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.kordamp.ikonli.javafx.FontIcon;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.AppEvent;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.FileViews;
import com.example.jylos.service.NoteService;
import com.example.jylos.ui.UiNodes;
import com.example.jylos.ui.components.MarkdownEditorView;
import com.example.jylos.ui.web.HtmlView;
import com.example.jylos.ui.web.JavaFxHtmlView;
import com.example.jylos.util.AttachmentType;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;

/**
 * A file a plugin draws ({@link FileViews}, such as a {@code .base}) shown as its view in its
 * own tab, or as its text when asked ("view as text", remembered per file for the session).
 *
 * <p>It also owns what such a file changes in the editor around it: the header button that
 * switches it (shared with board notes), source mode, no properties, tags or format bar.</p>
 *
 * <p>The view is the reading view's page with the file embedded in it, drawn for the file
 * itself: links, tags, a plugin's actions and the theme work as in any page. The text is the
 * editor's, so unsaved state, conflicts with outside changes and autosave are the editor's, as
 * for any note; switching to the view saves the text first, as the view draws the file as
 * saved.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class EditorFileViewSupport {

    /** The header's nodes a file of this kind changes, and the format bar. */
    record Chrome(Node panes, Node noteOnlyControls, FontIcon layerIcon, Tooltip layerTip, Node propertiesButton,
            Node tagsButton, FormatToolbarSupport formatBar, BiFunction<String, String, String> text) {
    }

    private final Supplier<StackPane> layer;
    private final EditorPreviewSupport.Host editor;
    private final Consumer<String> runAction;
    private final BooleanSupplier darkTheme;
    private final Runnable saveText;
    private final BooleanSupplier idle;
    private final Runnable reload;
    /** A plugin that draws files came or went: the open file is shown again, unless it is being edited. */
    private final Runnable pluginsChanged;
    /** Files switched to their text in this session. */
    private final Set<String> asText = new HashSet<>();
    private Chrome chrome;
    private HtmlView page;
    private EditorPreviewSupport view;
    private Note shown;
    private Note open;
    /** Live Preview as the user chose it; a base is edited in source mode whatever it says. */
    private boolean livePreviewPreferred = true;

    /**
     * @param layer     where the view is drawn, over the source and reading panes
     * @param editor    the editor's reading view: its vault, links, tags and text size
     * @param runAction runs a plugin's action clicked (its link)
     * @param darkTheme whether the dark theme is on
     * @param saveText  saves the text being edited, if it changed
     * @param idle      whether the open file has no unsaved changes
     * @param reload    loads the open file again
     */
    EditorFileViewSupport(Supplier<StackPane> layer, EditorPreviewSupport.Host editor, Consumer<String> runAction,
            BooleanSupplier darkTheme, Runnable saveText, BooleanSupplier idle, Runnable reload) {
        this.layer = layer;
        this.editor = editor;
        this.runAction = runAction;
        this.darkTheme = darkTheme;
        this.saveText = saveText;
        this.idle = idle;
        this.reload = reload;
        this.pluginsChanged = () -> Platform.runLater(() -> {
            if (isTextFile(open) && this.idle.getAsBoolean()) {
                this.reload.run();
            }
        });
        FileViews.addListener(pluginsChanged);
    }

    /** Takes the header's nodes, once the editor's view is loaded. */
    void wire(Chrome chrome) {
        this.chrome = chrome;
    }

    /** Draws the open base again when the vault changes, inside or outside the app. */
    void listenTo(EventBus bus, List<EventBus.Subscription> subscriptions) {
        for (Class<? extends AppEvent> event : List.of(NoteEvents.NoteCreatedEvent.class,
                NoteEvents.NoteSavedEvent.class, NoteEvents.NoteUpdatedEvent.class, NoteEvents.NoteDeletedEvent.class,
                NoteEvents.NotesRefreshRequestedEvent.class, NoteEvents.ExternalNoteChangesEvent.class)) {
            subscriptions.add(bus.subscribe(event, ignored -> Platform.runLater(this::refresh)));
        }
    }

    /** Whether {@code note} is a text file that is not a note (a base): no properties, no tags, no Markdown. */
    static boolean isTextFile(Note note) {
        return note != null && AttachmentType.fromName(note.getId()) == AttachmentType.BASE;
    }

    /** The text the reading view draws for {@code note}: a base's as the code it is, not as Markdown. */
    static String forReading(Note note, String text) {
        return isTextFile(note) ? "````yaml\n" + text + "\n````" : text;
    }

    /** The user chose Live Preview or source mode. */
    void livePreviewChosen(boolean enabled) {
        livePreviewPreferred = enabled;
    }

    /**
     * A file is loaded in the editor: a base is edited in source mode (Live Preview would draw a
     * YAML list as a list), without properties, tags or format bar; a note as the user chose.
     */
    void prepare(Note note, MarkdownEditorView area) {
        open = note;
        boolean text = isTextFile(note);
        if (area != null && area.isLivePreviewEnabled() != (livePreviewPreferred && !text)) {
            area.setLivePreviewEnabled(livePreviewPreferred && !text);
        }
        if (chrome != null) {
            UiNodes.show(chrome.propertiesButton(), !text);
            UiNodes.show(chrome.tagsButton(), !text);
            chrome.formatBar().setSuppressed(text);
        }
    }

    /** Shows the open board note as its board, or its panes. */
    void showBoard(boolean board) {
        showLayer(board, "fth-columns", chrome.text().apply("kanban.view_markdown", "View as Markdown"),
                chrome.text().apply("kanban.view_board", "View as board"));
    }

    /** Shows the open file as its view, or its panes (text and reading view). */
    private void showView(boolean asView) {
        showLayer(asView, "fth-database", chrome.text().apply("fileview.view_text", "View as text"),
                chrome.text().apply("fileview.view_drawn", "View as base"));
    }

    private void showLayer(boolean shownOver, String layerIcon, String backTip, String layerTip) {
        UiNodes.show(chrome.panes(), !shownOver);
        UiNodes.show(chrome.noteOnlyControls(), !shownOver);
        UiNodes.show(layer.get(), shownOver);
        if (!shownOver) {
            layer.get().getChildren().clear();
        }
        chrome.layerIcon().setIconLiteral(shownOver ? "fth-file-text" : layerIcon);
        chrome.layerTip().setText(shownOver ? backTip : layerTip);
    }

    /** Whether a plugin draws {@code note}'s kind of file. */
    static boolean isDrawn(Note note) {
        return note != null && note.getId() != null && FileViews.has(AttachmentType.extensionOf(note.getId()));
    }

    /**
     * Once a file is loaded: shows it as its view when a plugin draws it, unless it was switched
     * to its text.
     *
     * @return whether a plugin draws the file (shown as its view or as text)
     */
    boolean show(Note note) {
        shown = null;
        if (!isDrawn(note)) {
            return false;
        }
        if (asText.contains(note.getId())) {
            showView(false);
            return true;
        }
        shown = note;
        ensurePage();
        layer.get().getChildren().setAll(page.node());
        showView(true);
        view.refresh(darkTheme.getAsBoolean());
        return true;
    }

    /**
     * "View as text" and back: switches the open file and shows it again.
     *
     * @return {@code false} when the open file is not one a plugin draws
     */
    boolean toggle(Note note) {
        if (!isDrawn(note)) {
            return false;
        }
        if (asText.remove(note.getId())) {
            saveText.run();
        } else {
            asText.add(note.getId());
        }
        show(note);
        return true;
    }

    /** Draws the view again (the vault, the theme or the plugins changed). */
    void refresh() {
        if (shown != null && view != null) {
            view.refresh(darkTheme.getAsBoolean());
        }
    }

    /** The file left: nothing is shown as a view. */
    void clear() {
        shown = null;
    }

    void shutdown() {
        FileViews.removeListener(pluginsChanged);
        if (view != null) {
            view.shutdown();
        }
    }

    private void ensurePage() {
        if (page != null) {
            return;
        }
        page = new JavaFxHtmlView();
        page.setContextMenuEnabled(false);
        view = new EditorPreviewSupport(new ViewHost());
        view.ensureThemeClass();
        view.setActionRunner(runAction);
    }

    /** The file's page: the reading view of one embed, the file, drawn for the file itself. */
    private final class ViewHost implements EditorPreviewSupport.Host {
        @Override
        public HtmlView previewWebView() {
            return page;
        }

        @Override
        public boolean previewShown() {
            return shown != null;
        }

        @Override
        public Note currentNote() {
            return shown;
        }

        @Override
        public String liveContent() {
            return shown == null ? "" : "![[" + shown.getId() + "]]";
        }

        @Override
        public NoteService noteService() {
            return editor.noteService();
        }

        @Override
        public boolean readableLineLength() {
            return editor.readableLineLength();
        }

        @Override
        public double contentFontSize() {
            return editor.contentFontSize();
        }

        @Override
        public void openLink(String link, boolean newTab) {
            editor.openLink(link, newTab);
        }

        @Override
        public void openTag(String tag) {
            editor.openTag(tag);
        }
    }
}
