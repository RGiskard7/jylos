package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;

import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.Plugin;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.plugin.PluginI18n;

/**
 * Dataview for Jylos: query your notes' metadata from inside a note.
 *
 * <p>Write a fenced <code>```dataview</code> block and it is replaced, in the note
 * preview, by the result of running the query over the vault.</p>
 *
 * <pre>
 * ```dataview
 * TABLE rating AS "Score", file.mtime AS "Updated"
 * FROM #book AND -"archive"
 * WHERE rating &gt;= 4
 * SORT rating DESC
 * LIMIT 10
 * ```
 * </pre>
 *
 * <h2>Supported</h2>
 * <ul>
 *   <li>{@code TABLE} / {@code LIST} / {@code TASK}, with {@code WITHOUT ID}</li>
 *   <li>{@code FROM} over {@code #tags}, {@code "folders"}, {@code [[links]]} and
 *       {@code outgoing([[…]])}, combined with {@code and}/{@code or}/{@code -}</li>
 *   <li>{@code WHERE}, {@code SORT}, {@code GROUP BY}, {@code FLATTEN}, {@code LIMIT}</li>
 *   <li>Metadata from YAML frontmatter, inline {@code key:: value} fields, tags and
 *       the implicit {@code file.*} attributes</li>
 *   <li>Inline expressions written as {@code `= expression`}</li>
 * </ul>
 *
 * <h2>Not supported</h2>
 * <ul>
 *   <li><b>{@code dataviewjs}</b> — arbitrary JavaScript queries would need a scripting
 *       surface the host does not expose; such blocks render an explanatory notice.</li>
 * </ul>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.0
 */
public class DataviewPlugin implements Plugin {

    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();

    private PluginContext context;
    private DataviewIndex index;

    private static ResourceBundle bundle;

    private static String tr(String key, String fallback) {
        if (bundle == null) {
            bundle = PluginI18n.bundle(DataviewPlugin.class);
        }
        return PluginI18n.tr(bundle, key, fallback);
    }

    @Override
    public String getId() {
        return "dataview";
    }

    @Override
    public String getName() {
        return "Dataview";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getDescription() {
        return tr("plugin.description", "Query note metadata with TABLE/LIST/TASK blocks rendered in the preview.");
    }

    @Override
    public String getAuthor() {
        return "Edu Díaz";
    }

    @Override
    public void initialize(PluginContext context) {
        this.context = context;
        this.index = new DataviewIndex(context.getNoteService(), context.getFolderService());

        DataviewRunner runner = new DataviewRunner(index);
        // Markdown in results (an embedded note, an image, formatting) is drawn by the app,
        // as the page around the query draws it.
        DataviewRenderer.CellsFor cellsFor = (note, dark) -> markdown -> context.renderMarkdown(markdown, note, dark);
        context.registerPreviewEnhancer(new DataviewEnhancer(index, runner, cellsFor));
        context.registerEditorBlockRenderer("dataview", new DataviewBlockRenderer(runner, cellsFor));
        context.registerEditorInlineRenderer("=", (note, code, dark) ->
                runner.renderInline(code, runner.resolvePage(note), cellsFor.of(note, dark)));
        // A task's checkbox in a TASK result ticks the task in its note.
        runner.setToggles((page, task) -> context.actionLink("toggle",
                Map.of("note", page.id(), "line", Integer.toString(task.line()), "text", task.text())));
        context.registerActionHandler("toggle", this::toggleTask);
        subscribeToInvalidationEvents(context);

        context.registerCommand("Dataview: Rebuild index",
                tr("command.rebuild.description", "Re-reads every note so queries pick up external changes"),
                () -> {
                    index.clear();
                    context.showInfo(tr("title", "Dataview"), tr("indexCleared.header", "Index cleared"),
                            tr("indexCleared.body", "The next query re-reads the vault."));
                });

        context.registerCommand("Dataview: Query reference",
                tr("command.reference.description", "Shows the supported query syntax"),
                () -> context.showInfo(tr("title", "Dataview"), tr("reference.header", "Query syntax"), REFERENCE));

        context.registerMenuItem("Dataview", tr("menu.reference", "Query reference"),
                () -> context.showInfo(tr("title", "Dataview"), tr("reference.header", "Query syntax"), REFERENCE));

        context.registerMenuItem("Dataview", tr("menu.insertTemplate", "Insert Dataview Template"), () -> {
            context.showCopyableInfo(tr("template.title", "Dataview Template"), tr("template.header", "Copy this to your note:"),
                    "```dataview\n" +
                            "TABLE rating AS \"Score\", file.mtime AS \"Updated\"\n" +
                            "FROM #tag\n" +
                            "WHERE rating >= 4\n" +
                            "SORT rating DESC\n" +
                            "LIMIT 10\n" +
                            "```");
        });

        context.log("Dataview plugin initialized");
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

    /**
     * Keeps the index current. Only the affected note is dropped on a save, so editing
     * one note does not force a full vault re-read on the next preview render.
     */
    private void subscribeToInvalidationEvents(PluginContext context) {
        subscriptions.add(context.subscribe(NoteEvents.NoteSavedEvent.class,
                event -> invalidateNote(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteCreatedEvent.class,
                event -> invalidateNote(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteUpdatedEvent.class,
                event -> invalidateNote(event.getNote())));
        subscriptions.add(context.subscribe(NoteEvents.NoteDeletedEvent.class,
                event -> index.invalidate(event.getNoteId())));
        subscriptions.add(context.subscribe(NoteEvents.NotesRefreshRequestedEvent.class,
                event -> index.clear()));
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

    /**
     * Ticks or unticks the task a checkbox stands for, in its note: only if the line is still
     * that task, and then as a change made outside the editor, so a note open with unsaved
     * edits is kept and warned about rather than overwritten.
     */
    private void toggleTask(Map<String, String> parameters) {
        String id = parameters.get("note");
        int line;
        try {
            line = Integer.parseInt(parameters.getOrDefault("line", "-1"));
        } catch (NumberFormatException e) {
            return;
        }
        Optional<Note> found = id == null ? Optional.empty() : context.getNoteService().getNoteById(id);
        if (found.isEmpty() || found.get().isPrivate()) {
            return;
        }
        Note note = found.get();
        String updated = TaskToggle.toggle(note.getContent(), line, parameters.get("text"));
        if (updated == null) {
            index.invalidate(id);
            context.showInfo(tr("title", "Dataview"), tr("toggle.stale.header", "The task has changed"),
                    tr("toggle.stale.body", "The note changed since this result was drawn, so the task was not "
                            + "ticked. The result is drawn again with the note as it is now."));
            context.requestRefreshNotes();
            return;
        }
        note.setContent(updated);
        context.getNoteService().updateNote(note);
        index.invalidate(id);
        context.publish(new NoteEvents.ExternalNoteChangesEvent(Set.of(), Set.of(id), Set.of(), false, Map.of()));
    }

    private void invalidateNote(Note note) {
        if (note != null) {
            index.invalidate(note.getId());
        } else {
            index.invalidate();
        }
    }

    private static final String REFERENCE = """
            Write a query in a fenced block:

              ```dataview
              TABLE rating AS "Score", file.mtime AS "Updated"
              FROM #book AND -"archive"
              WHERE rating >= 4
              SORT rating DESC
              LIMIT 10
              ```

            QUERY TYPES
              TABLE col, col AS "Name"   LIST [expression]   TASK
              CALENDAR date   (a month with a dot on each note's date)
              Add WITHOUT ID to drop the implicit file link column.

            FROM
              #tag              pages with that tag (also matches #tag/child)
              "folder"          pages in that folder
              [[Note]]          pages that link to Note
              outgoing([[Note]]) pages Note links to
              csv("data/a.csv")  the rows of a CSV file in the vault
              Combine with AND / OR (& |), negate with - or NOT.
              AND and OR bind equally, left to right.

            CLAUSES
              WHERE expression      SORT expression [ASC|DESC]
              GROUP BY expression [AS name]
              FLATTEN list AS name  LIMIT n

            FIELDS
              Frontmatter keys, inline "key:: value" fields, and:
              file.name  file.path  file.folder  file.link  file.size
              file.ctime file.cday  file.mtime   file.mday
              file.tags  file.outlinks file.inlinks file.tasks
              file.starred file.pinned file.ext file.aliases file.day
              file.frontmatter
              Use "this" for the current note, e.g. this.file.name

            FUNCTIONS
              length contains icontains econtains containsword typeof
              meta display hash lower upper replace split join truncate
              startswith endswith substring padleft padright regextest
              regexmatch regexreplace number string round floor ceil abs
              min max sum product average currencyformat date dateformat
              localtime striptime dur durationformat default ldefault
              choice nonnull firstvalue extract link elink embed sort
              reverse unique flat slice first last any all none list
              array object
              map filter reduce minby maxby, which take a function:
                map(file.tasks, (t) => t.text)

            DATES
              date(2021-01-14) date(today) date(som) date(eoy) dur(1 week)
              .year .month .day .hour .minute .weekday
              date - date is a duration: (date(today) - file.cday).days
              A number next to a date counts days: date(today) - 7

            INLINE
              Write `= expression` in text to show a computed value,
              for example `= this.file.name`. It shows in the reading
              view and in Live Preview.

            MARKDOWN IN RESULTS
              A value with an image, an embed or formatting is drawn
              as in the note: cover:: ![[cover.jpg]], embed(file.link).

            WHERE RESULTS APPEAR
              Both the reading-mode preview and the editor's Live Preview.
              While the cursor is inside a block it shows its source.

            NOT SUPPORTED
              dataviewjs blocks (JavaScript queries).
            """;
}
