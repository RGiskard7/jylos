package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.EditorBlockRenderer;
import com.example.jylos.plugin.Plugin;
import com.example.jylos.plugin.McpToolHints;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.plugin.PluginI18n;
import com.example.jylos.service.NoteService;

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
    private BasesDialogs dialogs;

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
        return tr("plugin.description", "Views of your notes as tables, lists and cards, defined in base blocks and base files.");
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
                (file, view) -> context.actionLink("view", Map.of("file", file, "index", Integer.toString(view))),
                this::actionsOf));
        dialogs = new BasesDialogs(dialog -> context.showThemed(dialog));
        context.registerActionHandler("tool", parameters -> {
            try {
                runTool(parameters.get("file"), parameters.get("tool"), Integer.parseInt(parameters.get("view")));
            } catch (NumberFormatException e) {
                // A link not of this plugin's making.
            }
        });
        context.registerActionHandler("edit", parameters -> editCell(parameters.get("note"), parameters.get("property")));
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
        context.registerNewTabAction("new-base", tr("newTab.create", "New base"), "fth-database", this::createBase);
        BasesAgentTools agentTools = new BasesAgentTools(context.getNoteService(), index, context::publish);
        context.registerMcpTool("query_base",
                "Runs a base (a .base file of the vault, or a base's YAML) and returns the rows of one of its "
                        + "views: each row's file and the values of the view's columns, sorted, filtered and "
                        + "grouped as the base says. Private notes are never included.",
                BasesAgentTools.querySchema(), McpToolHints.READS, agentTools::query);
        context.registerMcpTool("create_base",
                "Creates a base file (.base) from its YAML. A base has filters (such as "
                        + "file.hasTag(\"book\"), file.inFolder(\"Reading\"), status != \"done\", combined with "
                        + "and/or/not), formulas (named expressions), properties (displayName) and views; each "
                        + "view has a type (table, list or cards), a name, filters, order (the columns, such as "
                        + "file.name or a property), sort (property and direction ASC/DESC), groupBy, limit and "
                        + "summaries. The YAML is checked before anything is written, and an existing file is "
                        + "never written over. The whole format: the resource " + BasesGuide.URI + ".",
                BasesAgentTools.createSchema(), McpToolHints.writes(false, false), agentTools::create);
        context.registerMcpResource(BasesGuide.URI, "Base format",
                "How a base (.base, or a base block of a note) is written: filters, formulas, properties, views "
                        + "(table, list, cards), sorting, grouping, summaries, and the functions of its formulas.",
                "text/markdown", () -> BasesGuide.TEXT);
        index.warm(); // the first base drawn does not wait for the vault to be read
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
            context.unregisterNewTabActions();
            context.unregisterMcpTools();
            context.unregisterMcpResources();
            context.unregisterAllCommands();
        }
    }

    // ── Editing from a base's tab ───────────────────────────────────────────

    /** The links a base's own tab sends: its views' bars and its cells' edit marks. */
    private BasesRenderer.Actions actionsOf(String file) {
        return new BasesRenderer.Actions() {
            @Override
            public String tool(String tool, int view) {
                return context.actionLink("tool", Map.of("file", file, "tool", tool, "view", Integer.toString(view)));
            }

            @Override
            public String edit(BasesFile row, String property) {
                return context.actionLink("edit", Map.of("note", row.id(), "property", property));
            }
        };
    }

    /** A view's bar: asks what to change and writes it into the base, the rest of its text as it was. */
    private void runTool(String file, String tool, int at) {
        Optional<Note> base = file == null ? Optional.empty() : context.getNoteService().getNoteById(file);
        if (base.isEmpty() || base.get().getContent() == null) {
            return;
        }
        String content = base.get().getContent();
        BaseSpec spec;
        try {
            spec = BaseSpec.parse(content);
        } catch (BasesException e) {
            context.showError(tr("title", "Bases"), e.getMessage());
            return;
        }
        if (at < 0 || at >= spec.views().size()) {
            return;
        }
        BaseSpec.View view = spec.views().get(at);
        BasesFile thisFile = this.index.fileFor(base.get());
        Optional<String> updated;
        try {
            updated = switch (tool == null ? "" : tool) {
                case "sort" -> dialogs.sort(BasesEdits.candidates(spec, view, this.index, thisFile), view)
                        .map(choice -> BaseYamlEdit.setViewKey(content, at, "sort", choice.property() == null ? null
                                : BasesEdits.sorted(view, choice.property(), choice.descending())));
                case "filter" -> {
                    List<String> lines = BasesEdits.filterLines(view);
                    if (lines == null) {
                        inform(tr("info.filterAsText", "This view's filter uses or or not: edit it as text."));
                        yield Optional.empty();
                    }
                    yield dialogs.filter(lines).map(chosen -> BaseYamlEdit.setViewKey(content, at, "filters",
                            BasesEdits.filterValue(chosen)));
                }
                case "properties" -> dialogs.properties(BasesEdits.candidates(spec, view, this.index, thisFile),
                        view.order()).map(chosen -> BaseYamlEdit.setViewKey(content, at, "order",
                                chosen.isEmpty() ? null : chosen));
                case "view" -> dialogs.newView().map(choice -> {
                    selection.choose(file, spec.views().size());
                    return BaseYamlEdit.addView(content, BasesEdits.newView(choice.name(), choice.type()));
                });
                default -> Optional.empty();
            };
        } catch (BasesException e) {
            context.showError(tr("title", "Bases"), e.getMessage());
            return;
        }
        // Accepted as it was: the file is left as it is written, not rewritten in another form.
        if (updated.isPresent() && BasesEdits.worthWriting(content, spec, updated.get())) {
            Note note = base.get();
            note.setContent(updated.get());
            save(note);
        }
    }

    /** A cell's edit mark: asks the property's new value and writes it into the note's properties. */
    private void editCell(String id, String property) {
        Optional<Note> found = id == null || property == null ? Optional.empty()
                : context.getNoteService().getNoteById(id);
        if (found.isEmpty()) {
            return;
        }
        Note note = found.get();
        if (note.isPrivate()) {
            inform(tr("info.private", "A private note is edited in the note itself."));
            return;
        }
        String key = textKey(note, context.getNoteService().properties(note), property);
        if (key == null) {
            inform(tr("info.notText", "{0} is not plain text: edit it in the note.").replace("{0}", property));
            return;
        }
        String current = note.getCustomProperties() == null ? ""
                : note.getCustomProperties().getOrDefault(key, "");
        dialogs.value(note.getTitle(), key, current).ifPresent(value -> {
            if (value.equals(current)) {
                return;
            }
            try {
                setProperty(context.getNoteService(), note, key, value);
            } catch (RuntimeException e) {
                context.showError(tr("title", "Bases"), e.getMessage());
                return;
            }
            announce(note);
            index.invalidate(id);
            context.refreshFileViews();
        });
    }

    /**
     * The key a cell edits {@code property} under: as the note spells it, its case aside, or
     * {@code property} itself for a new one; {@code null} when the note has it with a value that
     * is not plain text (a list of maps, say), which is edited in the note.
     *
     * @param properties all the note's properties ({@code NoteService.properties})
     */
    static String textKey(Note note, Map<String, Object> properties, String property) {
        Map<String, String> custom = note.getCustomProperties() == null ? Map.of() : note.getCustomProperties();
        String key = keyOf(custom.keySet(), property);
        if (key != null) {
            return key;
        }
        return keyOf(properties.keySet(), property) != null ? null : property;
    }

    /**
     * Writes {@code value} as the note's property {@code key}, as the properties panel does: the
     * rest of its file as it was written. Text that reads as a number, a yes/no or a list
     * ({@code [a, b]}) is written as one.
     */
    static void setProperty(NoteService notes, Note note, String key, String value) {
        Map<String, String> custom = note.getCustomProperties() == null ? new LinkedHashMap<>()
                : new LinkedHashMap<>(note.getCustomProperties());
        custom.put(key, value);
        note.setCustomProperties(custom);
        notes.updateNote(note);
    }

    /** {@code property} as the note writes it, its case aside; {@code null} when it has none. */
    private static String keyOf(Set<String> keys, String property) {
        for (String key : keys) {
            if (key.equalsIgnoreCase(property)) {
                return key;
            }
        }
        return null;
    }

    /** Writes a base, and tells the app, which shows the change where it is open. */
    private void save(Note note) {
        try {
            context.getNoteService().updateNote(note);
        } catch (RuntimeException e) {
            context.showError(tr("title", "Bases"), e.getMessage());
            return;
        }
        announce(note);
    }

    /** Tells the app a note was written from here, so it shows the change where the note is open. */
    private void announce(Note note) {
        context.publish(new NoteEvents.ExternalNoteChangesEvent(Set.of(), Set.of(note.getId()), Set.of(), false,
                Map.of()));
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
        subscriptions.add(context.subscribe(NoteEvents.NotesRefreshRequestedEvent.class, event -> {
            index.clear();
            index.warm();
        }));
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
