package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.EditorBlockRenderer;
import com.example.jylos.plugin.Plugin;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.plugin.PluginI18n;

import javafx.scene.control.ChoiceDialog;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/**
 * Bases for Jylos: views of the notes of the vault, defined in YAML in a
 * <code>```base</code> block or in a base file ({@code .base}), drawn as tables and lists in
 * the reading view, in Live Preview, in the base's own tab and where a note embeds it
 * ({@code ![[Books.base]]}, {@code ![[Books.base#View]]}).
 *
 * <pre>
 * ```base
 * filters:
 *   and:
 *     - file.hasTag("book")
 * formulas:
 *   pages_per_day: "(pages / days).round(1)"
 * views:
 *   - type: table
 *     name: Books
 *     order: [file.name, author, formula.pages_per_day]
 *     sort:
 *       - property: author
 *         direction: ASC
 * ```
 * </pre>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public class BasesPlugin implements Plugin {

    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();

    private PluginContext context;
    private BasesIndex index;
    private final BasesSelection selection = new BasesSelection();

    private static ResourceBundle bundle;

    static String tr(String key, String fallback) {
        if (bundle == null) {
            bundle = PluginI18n.bundle(BasesPlugin.class);
        }
        return PluginI18n.tr(bundle, key, fallback);
    }

    @Override
    public String getId() {
        return "bases";
    }

    @Override
    public String getName() {
        return "Bases";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getDescription() {
        return tr("plugin.description", "Views of your notes as tables and lists, defined in base blocks and base files.");
    }

    @Override
    public String getAuthor() {
        return "Edu Díaz";
    }

    @Override
    public void initialize(PluginContext context) {
        this.context = context;
        this.index = new BasesIndex(context.getNoteService());

        BasesEnhancer.Drawer drawer = (yaml, note, dark) -> BasesRunner.render(yaml, index, index.fileFor(note),
                markdown -> context.renderMarkdown(markdown, note, dark));
        context.registerPreviewEnhancer(new BasesEnhancer(drawer));
        context.registerEditorBlockRenderer("base", new EditorBlockRenderer() {
            @Override
            public String render(Note note, String source) {
                return render(note, source, false);
            }

            @Override
            public String render(Note note, String source, boolean dark) {
                return draw(drawer, source, note, dark);
            }
        });
        context.registerFileView("base", new BasesFileView(index, index::fileFor,
                (source, dark) -> markdown -> context.renderMarkdown(markdown, source, dark), selection,
                (file, view) -> context.actionLink("view", Map.of("file", file, "index", Integer.toString(view)))));
        context.registerActionHandler("view", parameters -> {
            try {
                selection.choose(parameters.get("file"), Integer.parseInt(parameters.getOrDefault("index", "0")));
            } catch (NumberFormatException e) {
                // A link not of this plugin's making: nothing to remember.
            }
        });
        subscribe(context);

        command("Bases: Create base", "command.create.description",
                "Creates a base file in the open note's folder and opens it", "menu.create", "Create base",
                this::createBase);
        command("Bases: Insert base", "command.insert.description", "Writes a base block at the cursor",
                "menu.insertTemplate", "Insert base", this::insertBlock);
        command("Bases: Embed base", "command.embed.description",
                "Writes at the cursor an embed of one of the vault's bases", "menu.embed", "Embed base",
                this::embedBase);
        command("Bases: Copy table", "command.copy.description",
                "Copies the open base's view as a table, to paste into a spreadsheet", "menu.copy", "Copy table",
                this::copyTable);
        command("Bases: Change view", "command.view.description", "Chooses the view the open base shows",
                "menu.view", "Change view", this::changeView);
        context.log("Bases plugin initialized");
    }

    /** A base in Live Preview: its styles travel with it, as the editor does not know them. */
    private static String draw(BasesEnhancer.Drawer drawer, String source, Note note, boolean dark) {
        return BasesRenderer.styles(dark) + drawer.draw(source, note, dark);
    }

    private void command(String name, String descriptionKey, String description, String menuKey, String menu,
            Runnable action) {
        context.registerCommand(name, tr(descriptionKey, description), action);
        context.registerMenuItem("Bases", tr(menuKey, menu), action);
    }

    @Override
    public void shutdown() {
        subscriptions.forEach(EventBus.Subscription::cancel);
        subscriptions.clear();
        if (index != null) {
            index.clear();
        }
        if (context != null) {
            context.unregisterPreviewEnhancer();
            context.unregisterEditorBlockRenderers();
            context.unregisterFileViews();
            context.unregisterAllCommands();
        }
    }

    // ── Commands ────────────────────────────────────────────────────────────

    /** A new base in the open note's folder, opened in its tab. */
    private void createBase() {
        if (context.getNoteService().getStorageRoot().isEmpty()) {
            inform(tr("info.noFiles", "Base files are kept in a vault of folders. Here, write a base in a base block."));
            return;
        }
        Note created = context.getNoteService().createNote(
                newBase(context.getOpenNote().orElse(null), tr("new.name", "Untitled base")));
        context.publish(new NoteEvents.NoteCreatedEvent(created));
        context.requestRefreshNotes();
        context.requestOpenNote(created);
    }

    /** A base block at the cursor; shown to copy when no note is open for editing. */
    private void insertBlock() {
        if (!context.insertText(TEMPLATE + "\n")) {
            context.showCopyableInfo(tr("title", "Bases"), tr("template.header", "Copy this to your note:"),
                    TEMPLATE);
        }
    }

    /** An embed of one of the vault's bases, chosen from them, at the cursor. */
    private void embedBase() {
        List<String> bases = new ArrayList<>();
        for (Note note : context.getNoteService().getAllNotes()) {
            if (isBase(note) && !note.isDeleted()) {
                bases.add(note.getId());
            }
        }
        if (bases.isEmpty()) {
            inform(tr("info.noBases", "The vault has no base files yet."));
            return;
        }
        bases.sort(String.CASE_INSENSITIVE_ORDER);
        ChoiceDialog<String> dialog = new ChoiceDialog<>(bases.get(0), bases);
        dialog.setTitle(tr("title", "Bases"));
        dialog.setHeaderText(tr("embed.header", "The base to embed:"));
        context.showThemed(dialog).ifPresent(base -> {
            if (!context.insertText("![[" + base + "]]")) {
                inform(tr("info.noNote", "Open a note to write in first."));
            }
        });
    }

    /** The open base's view, as text with tabs between the cells, on the clipboard. */
    private void copyTable() {
        Optional<Note> base = openBase();
        if (base.isEmpty()) {
            return;
        }
        String id = base.get().getId();
        String text;
        try {
            text = BasesTable.tsv(base.get().getContent(), index, index.fileFor(base.get()), selection.of(id));
        } catch (BasesException e) {
            context.showError(tr("title", "Bases"), e.getMessage());
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
        int rows = (int) text.chars().filter(c -> c == '\n').count() - 1;
        inform(tr("info.copied", "Copied {0} rows.").replace("{0}", Integer.toString(Math.max(rows, 0))));
    }

    /** Chooses the view the open base shows in its tab, and the one Copy table copies. */
    private void changeView() {
        Optional<Note> base = openBase();
        if (base.isEmpty()) {
            return;
        }
        String id = base.get().getId();
        List<String> names = BasesTable.viewNames(base.get().getContent());
        if (names.size() < 2) {
            inform(tr("info.oneView", "This base has only one view."));
            return;
        }
        List<String> choices = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            choices.add((i + 1) + ". " + names.get(i));
        }
        int current = selection.of(id) < choices.size() ? selection.of(id) : 0;
        ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.get(current), choices);
        dialog.setTitle(tr("title", "Bases"));
        dialog.setHeaderText(tr("view.header", "The view to show:"));
        context.showThemed(dialog).ifPresent(choice -> {
            selection.choose(id, choices.indexOf(choice));
            context.refreshFileViews();
        });
    }

    /** The base open in the editor, read as saved; empty (and said) when the open file is not one. */
    private Optional<Note> openBase() {
        Optional<Note> open = context.getOpenNote().filter(BasesPlugin::isBase);
        if (open.isEmpty()) {
            inform(tr("info.noBase", "Open a base file first."));
            return Optional.empty();
        }
        Optional<Note> saved = context.getNoteService().getNoteById(open.get().getId());
        if (saved.isEmpty() || saved.get().getContent() == null) {
            inform(tr("info.noBase", "Open a base file first."));
            return Optional.empty();
        }
        return saved;
    }

    private void inform(String message) {
        context.showInfo(tr("title", "Bases"), null, message);
    }

    /**
     * A new base named {@code name}, to create: in the folder of {@code open} (the note open), at
     * the vault's root without one, with a view to start from.
     */
    static Note newBase(Note open, String name) {
        Note base = new Note(name + ".base", FILE_TEMPLATE);
        String id = open == null ? null : open.getId();
        int slash = id == null ? -1 : id.lastIndexOf('/');
        if (slash > 0) {
            base.setId(id.substring(0, slash) + "/");
        }
        return base;
    }

    /** Whether {@code note} is a base file. */
    static boolean isBase(Note note) {
        return note != null && note.getId() != null && note.getId().toLowerCase(Locale.ROOT).endsWith(".base");
    }

    /** Keeps the index current: a changed note is read again, not the whole vault. */
    private void subscribe(PluginContext context) {
        subscriptions.add(context.subscribe(NoteEvents.NoteSavedEvent.class, event -> invalidate(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteCreatedEvent.class, event -> invalidate(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteUpdatedEvent.class, event -> invalidate(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteDeletedEvent.class,
                event -> index.invalidate(event.getNoteId())));
        subscriptions.add(context.subscribe(NoteEvents.NotesRefreshRequestedEvent.class, event -> index.clear()));
        subscriptions.add(context.subscribe(NoteEvents.ExternalNoteChangesEvent.class, event -> {
            event.getCreated().forEach(index::invalidate);
            event.getChanged().forEach(index::invalidate);
            event.getDeleted().forEach(index::invalidate);
            event.getRenamed().forEach((from, to) -> {
                index.invalidate(from);
                index.invalidate(to);
                selection.moved(from, to);
            });
        }));
    }

    private void invalidate(Note note) {
        if (note != null) {
            index.invalidate(note.getId());
        } else {
            index.clear();
        }
    }

    /** A base to start from: the notes with a tag, last changed first. */
    private static final String FILE_TEMPLATE = """
            filters:
              and:
                - file.hasTag("tag")
            views:
              - type: table
                name: Table
                order:
                  - file.name
                  - file.mtime
                sort:
                  - property: file.mtime
                    direction: DESC
                limit: 20
            """;

    private static final String TEMPLATE = "```base\n" + FILE_TEMPLATE + "```";
}
