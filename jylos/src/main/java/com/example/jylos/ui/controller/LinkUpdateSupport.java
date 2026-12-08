package com.example.jylos.ui.controller;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.dao.VaultSettingsStore;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.VaultSettings;
import com.example.jylos.data.models.VaultSettings.LinkUpdate;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.LinkUpdateService;
import com.example.jylos.service.NoteService;
import com.example.jylos.ui.UiDialogs;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

/**
 * Keeps links pointing where they did when a file or a folder is renamed or moved in the app:
 * collects the moves of a moment, finds the notes and canvases that linked to what moved
 * ({@link LinkUpdateService}) and, as the vault's setting says ({@link LinkUpdate}), asks
 * whether to update them (remembering the answer when asked to), updates them, or leaves them.
 * The notes written are announced, and the status bar says how many. Looking and writing run
 * off the interface thread; asking and announcing on it.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
final class LinkUpdateSupport {

    private static final Logger logger = LoggerConfig.getLogger(LinkUpdateSupport.class);

    /** What the user answered: whether to update, and whether to do the same from now on. */
    record Answer(boolean update, boolean remember) {
    }

    /** Asks whether to update the links to {@code what} (names) in {@code files} files. */
    interface Asker {
        Answer ask(String what, int files);
    }

    private final LinkUpdateService service;
    private final NoteService notes;
    private final Supplier<VaultSettings> settings;
    private final Consumer<VaultSettings> saveSettings;
    private final Asker asker;
    private final Consumer<Set<String>> written;
    private final Consumer<String> status;
    private final Function<String, String> i18n;
    private final Executor background;
    private final Executor fx;
    private final Consumer<Runnable> schedule;

    /** Files moved since the last flush, old path to new path. */
    private final Map<String, String> pending = new LinkedHashMap<>();
    /** Folders moved since the last flush, old path to new path. */
    private final Map<String, String> pendingFolders = new LinkedHashMap<>();
    /** The names of what moved, to ask about. */
    private final Set<String> names = new LinkedHashSet<>();

    /**
     * @param written    told of the notes written again, by path (on the interface thread)
     * @param background runs the looking and the writing
     * @param fx         runs the asking and the announcing
     * @param schedule   runs {@link #flush} once the moves of a moment are in (it may wait)
     */
    LinkUpdateSupport(LinkUpdateService service, NoteService notes, Supplier<VaultSettings> settings,
            Consumer<VaultSettings> saveSettings, Asker asker, Consumer<Set<String>> written,
            Consumer<String> status, Function<String, String> i18n, Executor background, Executor fx,
            Consumer<Runnable> schedule) {
        this.service = service;
        this.notes = notes;
        this.settings = settings;
        this.saveSettings = saveSettings;
        this.asker = asker;
        this.written = written;
        this.status = status;
        this.i18n = i18n;
        this.background = background;
        this.fx = fx;
        this.schedule = schedule;
    }

    /** What {@link #start} set going, to undo in {@link #stop}. */
    private Runnable stopping = () -> { };

    /**
     * Keeps the links of the folder vault of {@code notes} following the files and folders
     * renamed or moved in the app, as the vault's settings in {@code store} say; asks in a
     * window over {@code owner}. {@code null} for a storage without files.
     */
    static LinkUpdateSupport start(NoteService notes, FolderService folders, VaultSettingsStore store, EventBus bus,
            Function<String, String> i18n, Consumer<String> status, Supplier<Window> owner) {
        if (notes == null || store == null || bus == null || notes.getStorageRoot().isEmpty()) {
            return null;
        }
        ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "link-updates");
            thread.setDaemon(true);
            return thread;
        });
        PauseTransition quiet = new PauseTransition(Duration.millis(400));
        LinkUpdateSupport support = new LinkUpdateSupport(new LinkUpdateService(notes), notes, store::get, store::set,
                (what, files) -> ask(owner.get(), i18n, what, files),
                written -> bus.publish(new NoteEvents.ExternalNoteChangesEvent(Set.of(), written, Set.of(), false,
                        Map.of())),
                status, i18n, worker, Platform::runLater, flush -> Platform.runLater(() -> {
                    quiet.setOnFinished(e -> flush.run());
                    quiet.playFromStart();
                }));
        EventBus.Subscription saved = bus.subscribe(NoteEvents.NoteSavedEvent.class, event -> {
            Note note = event.getNote();
            if (note != null && event.getPreviousNoteId() != null) {
                support.noteMoved(event.getPreviousNoteId(), note.getId());
            }
        });
        if (folders != null) {
            folders.setFolderMovedListener(support::folderMoved);
        }
        support.stopping = () -> {
            saved.cancel();
            if (folders != null) {
                folders.setFolderMovedListener(null);
            }
            worker.shutdownNow();
        };
        return support;
    }

    /** Stops what {@link #start} set going ({@code support} may be {@code null}). */
    static void stop(LinkUpdateSupport support) {
        if (support != null) {
            support.stopping.run();
        }
    }

    /** The window that asks whether to update the links to {@code what} in {@code files} files. */
    private static Answer ask(Window owner, Function<String, String> i18n, String what, int files) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.setTitle(i18n.apply("links.update_title"));
        alert.setHeaderText(null);
        ButtonType update = new ButtonType(i18n.apply("links.update_accept"), ButtonBar.ButtonData.OK_DONE);
        ButtonType keep = new ButtonType(i18n.apply("links.update_decline"), ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(update, keep);
        Label question = new Label(MessageFormat.format(i18n.apply("links.update_question"), what, files));
        question.setWrapText(true);
        CheckBox remember = new CheckBox(i18n.apply("links.update_remember"));
        alert.getDialogPane().setContent(new VBox(12, question, remember));
        Optional<ButtonType> chosen = UiDialogs.show(alert);
        return new Answer(chosen.filter(update::equals).isPresent(), chosen.isPresent() && remember.isSelected());
    }

    /** The file at {@code from} (a vault path) is now at {@code to}. */
    synchronized void noteMoved(String from, String to) {
        if (from == null || to == null || from.equals(to)) {
            return;
        }
        // Moved again before the links followed: it is one move, from where it was first.
        String first = pending.entrySet().stream().filter(e -> e.getValue().equals(from))
                .map(Map.Entry::getKey).findFirst().orElse(from);
        pending.remove(first);
        pending.put(first, to);
        names.add(nameOf(to));
        schedule.accept(this::flush);
    }

    /** The folder at {@code from} (a vault path) is now at {@code to}, with all it holds. */
    synchronized void folderMoved(String from, String to) {
        if (from == null || to == null || from.isEmpty() || from.equals(to)) {
            return;
        }
        pendingFolders.put(from, to);
        names.add(nameOf(to));
        schedule.accept(this::flush);
    }

    /** Looks for the links the moves so far left behind and deals with them as the setting says. */
    void flush() {
        Map<String, String> files;
        Map<String, String> folders;
        String what;
        synchronized (this) {
            files = new LinkedHashMap<>(pending);
            folders = new LinkedHashMap<>(pendingFolders);
            what = String.join(", ", names);
            pending.clear();
            pendingFolders.clear();
            names.clear();
        }
        LinkUpdate mode = settings.get().linkUpdate();
        if (files.isEmpty() && folders.isEmpty() || mode == LinkUpdate.NEVER) {
            return;
        }
        background.execute(() -> {
            try {
                Map<String, String> moves = withFolders(files, folders);
                int count = service.affected(moves).size();
                if (count > 0) {
                    fx.execute(() -> decide(mode, what, count, moves));
                }
            } catch (RuntimeException e) {
                logger.warning("Could not look for the links to update: " + e.getMessage());
            }
        });
    }

    private void decide(LinkUpdate mode, String what, int count, Map<String, String> moves) {
        boolean update = mode == LinkUpdate.ALWAYS;
        if (mode == LinkUpdate.ASK) {
            Answer answer = asker.ask(what, count);
            update = answer.update();
            if (answer.remember()) {
                saveSettings.accept(settings.get().withLinkUpdate(update ? LinkUpdate.ALWAYS : LinkUpdate.NEVER));
            }
        }
        if (!update) {
            return;
        }
        background.execute(() -> {
            try {
                List<String> done = service.update(moves);
                if (!done.isEmpty()) {
                    fx.execute(() -> {
                        written.accept(Set.copyOf(done));
                        status.accept(MessageFormat.format(i18n.apply("links.updated"), done.size()));
                    });
                }
            } catch (RuntimeException e) {
                logger.warning("Could not update the links: " + e.getMessage());
            }
        });
    }

    /** The files that moved, with every file now under a folder that moved. */
    private Map<String, String> withFolders(Map<String, String> files, Map<String, String> folders) {
        Map<String, String> moves = new LinkedHashMap<>(files);
        if (folders.isEmpty()) {
            return moves;
        }
        List<String> ids = new ArrayList<>();
        for (Note note : notes.getAllNotes()) {
            if (note != null && note.getId() != null) {
                ids.add(note.getId());
            }
        }
        folders.forEach((from, to) -> {
            for (String id : ids) {
                if (id.startsWith(to + "/")) {
                    moves.putIfAbsent(from + id.substring(to.length()), id);
                }
            }
        });
        return moves;
    }

    /** What a path is called: its last part, without {@code .md}. */
    private static String nameOf(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.toLowerCase(Locale.ROOT).endsWith(".md") ? name.substring(0, name.length() - 3) : name;
    }
}
