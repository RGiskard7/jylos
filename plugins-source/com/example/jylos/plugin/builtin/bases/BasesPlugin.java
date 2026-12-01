package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.EditorBlockRenderer;
import com.example.jylos.plugin.Plugin;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.plugin.PluginI18n;

/**
 * Bases for Jylos: views of the notes of the vault, defined in YAML in a
 * <code>```base</code> block, drawn as tables and lists in the reading view and in Live
 * Preview.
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
        return tr("plugin.description", "Views of your notes as tables and lists, defined in base blocks.");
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
        subscribe(context);

        context.registerCommand("Bases: Insert base",
                tr("command.insert.description", "Shows a base block to copy into a note"),
                () -> context.showCopyableInfo(tr("title", "Bases"), tr("template.header", "Copy this to your note:"),
                        TEMPLATE));
        context.registerMenuItem("Bases", tr("menu.insertTemplate", "Insert base template"),
                () -> context.showCopyableInfo(tr("title", "Bases"), tr("template.header", "Copy this to your note:"),
                        TEMPLATE));
        context.log("Bases plugin initialized");
    }

    /** A base in Live Preview: its styles travel with it, as the editor does not know them. */
    private static String draw(BasesEnhancer.Drawer drawer, String source, Note note, boolean dark) {
        return BasesRenderer.styles(dark) + drawer.draw(source, note, dark);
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
            context.unregisterAllCommands();
        }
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

    private static final String TEMPLATE = """
            ```base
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
            ```""";
}
