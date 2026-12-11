package com.example.jylos.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.dao.ExternalChanges;
import com.example.jylos.data.dao.filesystem.FrontmatterHandler;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.dao.interfaces.FolderDAO;
import com.example.jylos.data.dao.interfaces.NoteDAO;
import com.example.jylos.data.models.Folder;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;
import com.example.jylos.exceptions.NoteException;
import com.example.jylos.util.AttachmentType;
import com.example.jylos.util.NoteAnchors;
import com.example.jylos.util.PathContainment;

/**
 * Service layer for note-related business logic.
 * Provides a clean API for note operations, separating business logic from UI
 * controllers.
 * 
 * <p>
 * This service handles:
 * </p>
 * <ul>
 * <li>CRUD operations for notes</li>
 * <li>Search and filtering</li>
 * <li>Sorting and ordering</li>
 * <li>Favorites management</li>
 * </ul>
 * 
 * @author Edu Díaz (RGiskard7)
 * @since 1.1.0
 */
public class NoteService {

    private static final Logger logger = LoggerConfig.getLogger(NoteService.class);

    private final NoteDAO noteDAO;
    private final FolderDAO folderDAO;
    private NoteTitleIndex noteTitleIndex;

    /**
     * Sorting options for notes list.
     */
    public enum SortOption {
        TITLE_ASC("Title (A-Z)"),
        TITLE_DESC("Title (Z-A)"),
        CREATED_NEWEST("Created (Newest)"),
        CREATED_OLDEST("Created (Oldest)"),
        MODIFIED_NEWEST("Modified (Newest)"),
        MODIFIED_OLDEST("Modified (Oldest)");

        private final String displayName;

        SortOption(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static SortOption fromDisplayName(String name) {
            for (SortOption option : values()) {
                if (option.displayName.equals(name)) {
                    return option;
                }
            }
            return MODIFIED_NEWEST; // Default
        }
    }

    /**
     * Creates a new NoteService with the required DAOs.
     *
     * @param noteDAO   Data access object for notes
     * @param folderDAO Data access object for folders
     */
    public NoteService(NoteDAO noteDAO, FolderDAO folderDAO) {
        this.noteDAO = noteDAO;
        this.folderDAO = folderDAO;

        logger.info("NoteService initialized");
    }

    public void setNoteTitleIndex(NoteTitleIndex noteTitleIndex) {
        this.noteTitleIndex = noteTitleIndex;
    }

    // ── CRUD Operations ─────────────────────────────────────────────────────
    /**
     * Creates a new note with the given title and content.
     *
     * @param title   The note title
     * @param content The note content (Markdown)
     * @return The created note with its generated ID
     */
    public Note createNote(String title, String content) {
        Note note = new Note(title, content);
        return createNote(note);
    }

    /**
     * Creates a new note from an existing Note object.
     * Useful when pre-setting the ID for specific DAOs (like FileSystem).
     * 
     * @param note The note to create
     * @return The created note with its generated ID
     */
    public Note createNote(Note note) {
        String plain = note.getContent();
        boolean encrypted = encryptForWrite(note);
        String noteId;
        try {
            noteId = noteDAO.createNote(note);
        } finally {
            if (encrypted) {
                note.setContent(plain); // keep the in-memory note as plaintext
            }
        }
        if (noteId == null || noteId.isEmpty()) {
            throw new NoteException("Failed to create note: " + note.getTitle());
        }
        note.setId(noteId);
        logger.info("Created note: " + note.getTitle() + " (ID: " + noteId + ")");
        return note;
    }

    /**
     * Copies a note next to the original, named as Obsidian does: "Name 1", "Name 2", ... (the
     * first one free in that folder). Content, properties and tags are copied; a canvas stays a
     * canvas. Binary attachments (images, PDF) are not notes and are not duplicated here.
     *
     * @return the copy, with its id
     */
    public Note duplicateNote(String id) {
        Note source = getNoteById(id).orElseThrow(() -> new NoteException("Note not found: " + id));
        String title = source.getTitle() != null ? source.getTitle() : "";
        String extension = "";
        int dot = title.lastIndexOf('.');
        if (AttachmentType.isAttachment(title) && dot > 0) {
            extension = title.substring(dot);
            title = title.substring(0, dot);
        }
        Optional<Path> file = getNoteFilePath(id);
        Path dir = file.map(Path::getParent).orElse(null);
        Folder folder = file.isEmpty() ? noteDAO.getFolderOfNote(id) : null;
        Set<String> siblingTitles = new HashSet<>();
        if (dir == null) {
            List<Note> siblings = folder != null ? getNotesByFolder(folder)
                    : getAllNotes().stream().filter(n -> n.getParent() == null).toList();
            siblings.forEach(n -> siblingTitles.add(n.getTitle()));
        }
        String fileExtension = extension.isEmpty() ? ".md" : extension;
        String copyTitle;
        int number = 1;
        while (true) {
            copyTitle = title + " " + number++;
            boolean taken = dir != null
                    ? Files.exists(dir.resolve(copyTitle + fileExtension))
                    : siblingTitles.contains(copyTitle + extension);
            if (!taken) {
                break;
            }
        }
        Note copy = new Note(copyTitle + extension, source.getContent());
        copy.setTags(source.getTags() != null ? new ArrayList<>(source.getTags()) : new ArrayList<>());
        if (source.getCustomProperties() != null) {
            copy.setCustomProperties(new LinkedHashMap<>(source.getCustomProperties()));
        }
        if (source.getStructuredFrontmatterProperties() != null) {
            copy.setStructuredFrontmatterProperties(new LinkedHashMap<>(source.getStructuredFrontmatterProperties()));
        }
        if (source.getDisplayableFrontmatterPropertyKeys() != null) {
            copy.setDisplayableFrontmatterPropertyKeys(new LinkedHashSet<>(source.getDisplayableFrontmatterPropertyKeys()));
        }
        copy.setAuthor(source.getAuthor());
        copy.setSource(source.getSource());
        copy.setSourceUrl(source.getSourceUrl());
        copy.setSourceApplication(source.getSourceApplication());
        copy.setStatus(source.getStatus());
        copy.setLatitude(source.getLatitude());
        copy.setLongitude(source.getLongitude());
        copy.setPrivate(source.isPrivate());
        Path root = getStorageRoot().orElse(null);
        if (dir != null && root != null && !root.toAbsolutePath().normalize().equals(dir.toAbsolutePath().normalize())) {
            // File storage takes the folder from the id it is given (see NoteDAOFileSystem.createNote).
            String folderPath = root.toAbsolutePath().normalize().relativize(dir.toAbsolutePath().normalize())
                    .toString().replace('\\', '/');
            copy.setId(folderPath + "/" + copyTitle + fileExtension);
        }
        Note created = createNote(copy);
        if (folder != null && folderDAO != null) {
            folderDAO.addNote(folder, created);
        }
        return created;
    }

    /**
     * Creates a new note in a specific folder.
     * 
     * @param title   The note title
     * @param content The note content
     * @param folder  The parent folder (can be null for root)
     * @return The created note
     */
    public Note createNoteInFolder(String title, String content, Folder folder) {
        Note note = createNote(title, content);
        if (folder != null && folder.getId() != null) {
            folderDAO.addNote(folder, note);
            logger.info("Added note to folder: " + folder.getTitle());
        }
        return note;
    }

    /**
     * Retrieves a note by its ID.
     * 
     * @param id The note ID
     * @return Optional containing the note if found
     */
    /**
     * Waits, at most {@code timeoutMs}, for the storage to finish loading its notes in the
     * background, so a caller that needs every note (the graph) takes them from the load instead
     * of reading every file itself.
     *
     * @return true when the notes are loaded
     */
    public boolean awaitContentLoaded(long timeoutMs) {
        try {
            return noteDAO.awaitContentLoaded(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * A value {@code fromText} works out from the text of {@code note} (without its
     * properties), as a plugin's index needs it: kept by the storage with what it knows of the
     * note, so it is worked out again only when the note's file changes. Otherwise (SQLite, a
     * private note: what it says is never kept) it is worked out from the note read whole.
     *
     * @param key names the value and the rules it was worked out with, e.g. {@code "dataview@1"}
     * @return the value; empty when the note cannot be read
     */
    public Optional<String> derived(Note note, String key, Function<String, String> fromText) {
        if (note == null || note.getId() == null) {
            return Optional.empty();
        }
        if (!note.isPrivate()) {
            Optional<String> kept = noteDAO.derived(note.getId(), key, fromText);
            if (kept.isPresent()) {
                return kept;
            }
        }
        return getNoteById(note.getId()).map(full -> fromText.apply(full.getContent() != null ? full.getContent() : ""));
    }

    public Optional<Note> getNoteById(String id) {
        Note note = noteDAO.getNoteById(id);
        if (note != null) {
            decryptForRead(note);
        }
        return Optional.ofNullable(note);
    }

    /**
     * Resolves the on-disk file backing a note (file-based storage only).
     *
     * @param id note id
     * @return the note's file path, or empty when storage has no files (SQLite)
     */
    /**
     * Every property of {@code note}, by key and in the order they would be written: those
     * Jylos keeps in its own fields (tags, status…) and the rest. Works from what the note
     * carries, so it reads no file and is the same with either storage.
     *
     * @return the properties; empty for a note without any, or for {@code null}
     */
    public Map<String, Object> properties(Note note) {
        if (note == null) {
            return new LinkedHashMap<>();
        }
        return FrontmatterHandler.propertiesOf(note);
    }

    /**
     * The text of the note's properties block as written in its file (file storage only; ""
     * otherwise), to show where a link in the properties is.
     */
    public String propertiesText(String id) {
        Optional<Path> file = getNoteFilePath(id);
        if (file.isEmpty()) {
            return "";
        }
        try {
            return FrontmatterHandler.frontmatterText(
                    Files.readString(file.get(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            logger.fine("Could not read the properties of " + id + ": " + e.getMessage());
            return "";
        }
    }

    public Optional<Path> getNoteFilePath(String id) {
        return noteDAO.resolveFilePath(id);
    }

    /**
     * Fingerprint of the file backing note {@code id}, used to detect changes made outside
     * Jylos between opening and saving; empty in SQLite mode or when there is no file.
     */
    public Optional<FileFingerprint> fingerprint(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return noteDAO.resolveFilePath(id).flatMap(FileFingerprint::of);
    }

    /** Vault root for file-backed storage; empty in SQLite mode. */
    /**
     * The notes of a folder vault whose properties an older Jylos wrote (see
     * {@link NoteDAOFileSystem#notesWithJylosFields}); none in SQLite.
     */
    public List<String> notesWithJylosFields() {
        return noteDAO instanceof NoteDAOFileSystem vault ? vault.notesWithJylosFields() : List.of();
    }

    /** Cleans those notes, copying each to {@code backupDir} first; how many were cleaned. */
    public int cleanJylosFields(List<String> ids, Path backupDir) {
        return noteDAO instanceof NoteDAOFileSystem vault ? vault.cleanJylosFields(ids, backupDir) : 0;
    }

    /**
     * The file a folder vault holds for {@code note}: its properties and its text, as the vault
     * writes them. For storages without files (SQLite), to export a note as Markdown.
     */
    public String asMarkdownFile(Note note) {
        return FrontmatterHandler.generate(note);
    }

    public Optional<Path> getStorageRoot() {
        return noteDAO.storageRoot();
    }

    /**
     * Updates an existing note.
     * 
     * @param note The note with updated data
     */
    public void updateNote(Note note) {
        updateNote(note, null);
    }

    /**
     * Updates an existing note, optionally using a caller-provided snapshot of the
     * previously persisted content for history capture.
     *
     * @param note The note with updated data
     * @param previousStoredContent the previous persisted body, or {@code null}
     */
    public void updateNote(Note note, String previousStoredContent) {
        persistNote(note, previousStoredContent, true);
    }

    private void persistNote(Note note, String previousStoredContent, boolean snapshotHistory) {
        if (note == null || note.getId() == null) {
            throw new IllegalArgumentException("Note or note ID cannot be null");
        }
        // Never overwrite an encrypted private note with plaintext when we hold no key
        // (it could not be re-encrypted, so saving would expose/lose the content).
        if (note.isPrivate() && !EncryptionService.isEncrypted(note.getContent())
                && !EncryptionService.getInstance().hasKey()) {
            logger.warning("Skipping save of private note while locked: " + note.getTitle());
            return;
        }
        // The lock placeholder is a display value, never a body. A note taken from a list
        // carries it instead of its real content (see scrubEncryptedForList), and saving
        // that note — favouriting it from the notes list is enough — would write the
        // placeholder over the body. With the session unlocked the guard above does not
        // catch it, because the placeholder does get encrypted, so the real text is simply
        // lost. Restore the stored body and let the caller's metadata change go through.
        // Narrowed to private notes: the placeholder only ever stands in for an encrypted
        // body, so a public note whose text happens to be just that emoji still saves as
        // the user typed it.
        if (note.isPrivate() && LOCKED_PLACEHOLDER.equals(note.getContent()) && !restoreStoredBody(note)) {
            logger.warning("Skipping save: could not recover the stored body of " + note.getId());
            return;
        }
        // Version history: capture the previously *stored* content (raw from the DAO,
        // i.e. ciphertext for private notes — history must never leak plaintext).
        if (snapshotHistory && historyService != null && shouldSnapshotHistory(note)) {
            try {
                if (previousStoredContent != null) {
                    historyService.snapshot(note.getId(), previousStoredContent);
                } else if (canResolveStoredHistoryFromDao(note)) {
                    Note stored = noteDAO.getNoteById(note.getId());
                    if (stored != null && stored.getContent() != null) {
                        historyService.snapshot(note.getId(), stored.getContent());
                    }
                }
            } catch (Exception e) {
                logger.fine("History snapshot skipped: " + e.getMessage());
            }
        }
        String plain = note.getContent();
        boolean encrypted = encryptForWrite(note);
        try {
            noteDAO.updateNote(note);
        } finally {
            if (encrypted) {
                note.setContent(plain);
            }
        }
        logger.info("Updated note: " + note.getTitle());
    }

    /**
     * Puts the persisted body back on a note that is carrying the lock placeholder, so a
     * metadata-only change (favourite, pinned, folder) can be saved without touching the
     * content.
     *
     * @return {@code false} when the stored body cannot be read, in which case the caller
     *         must not save at all rather than risk writing the placeholder
     */
    private boolean restoreStoredBody(Note note) {
        try {
            Note stored = noteDAO.getNoteById(note.getId());
            if (stored == null || stored.getContent() == null) {
                return false;
            }
            note.setContent(stored.getContent());
            return true;
        } catch (RuntimeException e) {
            logger.warning("Could not reload the stored body of " + note.getId() + ": " + e.getMessage());
            return false;
        }
    }

    private boolean shouldSnapshotHistory(Note note) {
        if (note == null) {
            return false;
        }
        String name = note.getId() != null && !note.getId().isBlank() ? note.getId() : note.getTitle();
        AttachmentType type = AttachmentType.fromName(name);
        return type == AttachmentType.MARKDOWN || type == AttachmentType.CANVAS;
    }

    private boolean canResolveStoredHistoryFromDao(Note note) {
        if (note == null) {
            return false;
        }
        String name = note.getId() != null && !note.getId().isBlank() ? note.getId() : note.getTitle();
        return AttachmentType.fromName(name) == AttachmentType.MARKDOWN;
    }

    /** Optional local version-history recorder (see {@link NoteHistoryService}). */
    private NoteHistoryService historyService;

    public void setHistoryService(NoteHistoryService historyService) {
        this.historyService = historyService;
    }

    public NoteHistoryService getHistoryService() {
        return historyService;
    }

    // ── Encryption hooks (private notes) — see EncryptionService ─────────────

    /**
     * Encrypts the note body in place when it is private, the session is unlocked, and
     * the body isn't already encrypted. Returns {@code true} if the content was changed
     * (so the caller can restore the plaintext on the in-memory note afterwards).
     */
    private boolean encryptForWrite(Note note) {
        if (note == null || !note.isPrivate()) {
            return false;
        }
        String content = note.getContent();
        if (EncryptionService.isEncrypted(content)) {
            return false; // already ciphertext
        }
        EncryptionService enc = EncryptionService.getInstance();
        if (!enc.hasKey()) {
            return false; // can't encrypt without the key (write blocked upstream)
        }
        note.setContent(enc.encrypt(content));
        return true;
    }

    /**
     * Decrypts an encrypted body when unlocked; otherwise replaces it with a locked
     * placeholder so the UI can show 🔒 without exposing (or losing) the ciphertext.
     */
    private void decryptForRead(Note note) {
        String content = note != null ? note.getContent() : null;
        if (!EncryptionService.isEncrypted(content)) {
            return;
        }
        EncryptionService enc = EncryptionService.getInstance();
        if (enc.canRead(note.getId())) {
            try {
                note.setContent(enc.decrypt(content));
                return;
            } catch (Exception e) {
                logger.warning("Could not decrypt note " + note.getId() + ": " + e.getMessage());
            }
        }
        note.setContent(LOCKED_PLACEHOLDER);
    }

    /** Shown in place of a private note's body while the session is locked. */
    public static final String LOCKED_PLACEHOLDER = "🔒";

    /**
     * Moves a note to the trash (soft delete).
     * 
     * @param noteId The ID of the note to move to trash
     */
    public void moveToTrash(String noteId) {
        noteDAO.deleteNote(noteId);
        logger.fine("Moved note to trash, ID: " + noteId);
    }

    /**
     * Deletes a note permanently from the database.
     * 
     * @param noteId The ID of the note to delete permanently
     */
    public void permanentlyDeleteNote(String noteId) {
        noteDAO.permanentlyDeleteNote(noteId);
        logger.fine("Permanently deleted note ID: " + noteId);
    }

    /**
     * Restores a note from the trash.
     * 
     * @param noteId The ID of the note to restore
     */
    public void restoreNote(String noteId) {
        noteDAO.restoreNote(noteId);
        noteDAO.refreshCache();
        if (folderDAO != null) {
            folderDAO.refreshCache();
        }
        logger.fine("Restored note from trash, ID: " + noteId);
    }

    /**
     * Reloads storage-backed caches after an explicit user refresh. In filesystem
     * mode this picks up out-of-process edits made by tools such as Obsidian.
     */
    /**
     * Applies what a watcher saw change in a folder vault outside the app (see
     * {@link NoteDAO#applyExternalChanges}). When a folder may have come or gone, the folder list
     * is read again (folders only, no notes) and the result says whether it changed.
     */
    public ExternalChanges applyExternalChanges(Collection<Path> paths) {
        ExternalChanges changes = noteDAO.applyExternalChanges(paths);
        if (!changes.foldersMayHaveChanged() || folderDAO == null) {
            return changes;
        }
        Set<String> before = folderIds();
        folderDAO.refreshCache();
        return changes.withFolders(!before.equals(folderIds()));
    }

    private Set<String> folderIds() {
        Set<String> ids = new HashSet<>();
        for (Folder folder : folderDAO.fetchAllFoldersAsList()) {
            ids.add(folder.getId());
        }
        return ids;
    }

    public void refreshStorageCache() {
        noteDAO.refreshCache();
        if (folderDAO != null) {
            folderDAO.refreshCache();
        }
    }

    /**
     * Fetches all notes currently in the trash.
     * 
     * @return List of notes in trash
     */
    public List<Note> getTrashNotes() {
        return noteDAO.fetchTrashNotes();
    }

    /**
     * Empties the trash by permanently deleting all notes in it.
     */
    public void emptyTrash() {
        List<Note> trash = getTrashNotes();
        for (Note note : trash) {
            permanentlyDeleteNote(note.getId());
        }
        logger.info("Trash emptied: " + trash.size() + " notes deleted permanently");
    }

    // ── Retrieval Methods ───────────────────────────────────────────────────
    /**
     * Fetches all notes from the database.
     * 
     * @return List of all notes
     */
    public List<Note> getAllNotes() {
        return scrubEncryptedForList(noteDAO.fetchAllNotes());
    }

    /**
     * Replaces encrypted bodies with the lock placeholder for any list of notes, so list
     * previews (all-notes, folder, tag, search) never expose ciphertext.
     *
     * <p><b>This mutates the notes, not copies of them.</b> The list is a fresh list, but
     * a filesystem vault hands out its own cached {@link Note} instances, so the
     * placeholder lands in the DAO cache and every later reader sees it. That is harmless
     * for display and is in fact what we want — nothing should be showing ciphertext — but
     * it means a note taken from a list is not safe to save as-is. {@code persistNote}
     * is where that is enforced: it refuses to write the placeholder and reloads the
     * stored body first.</p>
     */
    private List<Note> scrubEncryptedForList(List<Note> notes) {
        if (notes == null) {
            return new ArrayList<>();
        }
        EncryptionService encryption = EncryptionService.getInstance();
        for (Note n : notes) {
            if (n == null) {
                continue;
            }
            // A vault's list cache shares the object a save just wrote, which holds the
            // plaintext again once the save returns. A private note the session can no
            // longer read is hidden like a still-encrypted one, so locking really hides it.
            boolean unreadable = n.isPrivate() && (n.getId() == null || !encryption.canRead(n.getId()));
            if (EncryptionService.isEncrypted(n.getContent()) || unreadable) {
                n.setContent(LOCKED_PLACEHOLDER);
            }
        }
        return notes;
    }

    /**
     * Fetches notes for a specific folder.
     * 
     * @param folder The folder to get notes from
     * @return List of notes in the folder
     */
    public List<Note> getNotesByFolder(Folder folder) {
        if (folder == null || folder.getId() == null) {
            return getAllNotes();
        }
        return scrubEncryptedForList(noteDAO.fetchNotesByFolderId(folder.getId()));
    }

    /**
     * Fetches notes that have a specific tag.
     * 
     * @param tag The tag to filter by
     * @return List of notes with the tag
     */
    public List<Note> getNotesByTag(Tag tag) {
        if (tag == null || tag.getId() == null) {
            return new ArrayList<>();
        }
        return scrubEncryptedForList(noteDAO.fetchNotesByTagId(tag.getId()));
    }

    /**
     * Fetches all favorite notes.
     * 
     * @return List of favorite notes
     */
    public List<Note> getFavoriteNotes() {
        return getAllNotes().stream()
                .filter(Note::isFavorite)
                .collect(Collectors.toList());
    }

    /**
     * Fetches recent notes, sorted by modification date.
     * 
     * @param limit Maximum number of notes to return
     * @return List of recent notes
     */
    public List<Note> getRecentNotes(int limit) {
        List<Note> notes = getAllNotes();
        return sortNotes(notes, SortOption.MODIFIED_NEWEST).stream()
                .limit(limit)
                .collect(Collectors.toList());
    }

    // ── WikiLinks Support ───────────────────────────────────────────────────
    /**
     * Finds a note by its exact title (case-insensitive).
     * Used by WikiLinks resolution to navigate to linked notes.
     *
     * @param title The exact note title to search for
     * @return Optional containing the note if found
     */
    public Optional<Note> findNoteByTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            return Optional.empty();
        }
        String target = title.trim();
        if (noteTitleIndex != null) {
            Optional<String> indexedId = noteTitleIndex.findNoteIdByTitle(target);
            if (indexedId.isPresent()) {
                Optional<Note> indexed = getNoteById(indexedId.get());
                if (indexed.isPresent()) {
                    return indexed;
                }
                noteTitleIndex.invalidate();
            }
        }
        return getAllNotes().stream()
                .filter(n -> target.equalsIgnoreCase(n.getTitle()))
                .findFirst();
    }

    // ── Link resolution ─────────────────────────────────────────────────────
    /**
     * The note a link written in note {@code sourceNoteId} points to, resolved the way
     * Obsidian does: by path, preferring the source note's folder, then aliases (see
     * {@link LinkResolver}). A plain title the index does not know yet (a note created a
     * moment ago) falls back to the title lookup.
     *
     * @param rawLink      the link as written ({@code Carpeta/Nota}, {@code Nota#Sección})
     * @param sourceNoteId the note the link is written in, or null
     * @return the linked note, if any
     */
    public Optional<Note> resolveLink(String rawLink, String sourceNoteId) {
        if (rawLink == null || rawLink.isBlank()) {
            return Optional.empty();
        }
        Optional<String> id = linkIndex().resolveId(rawLink, sourceNoteId);
        if (id.isPresent()) {
            Optional<Note> note = getNoteById(id.get());
            if (note.isPresent()) {
                return note;
            }
        }
        String target = LinkResolver.stripTarget(rawLink);
        if (target.isEmpty() || target.contains("/")) {
            return Optional.empty();
        }
        if (target.toLowerCase(Locale.ROOT).endsWith(".md")) {
            target = target.substring(0, target.length() - 3);
        }
        return findNoteByTitle(target);
    }

    /**
     * The file of an attachment a note names ({@code foto.png}, {@code img/foto.png}), found as
     * Obsidian finds it: in the note's folder first, otherwise the one with the shortest path in
     * the vault. Empty for a note, a missing file, a path outside the vault or a vault that is
     * not a folder.
     */
    public Optional<Path> resolveAttachmentPath(String link, String sourceNoteId) {
        Optional<Path> root = getStorageRoot();
        if (link == null || link.isBlank() || root.isEmpty() || !AttachmentType.isAttachment(link.strip())) {
            return Optional.empty();
        }
        return linkIndex().resolveId(link.strip(), sourceNoteId)
                .filter(AttachmentType::isAttachment)
                .map(id -> root.get().resolve(id).normalize())
                .filter(file -> PathContainment.isInside(root.get(), file) && Files.isRegularFile(file));
    }

    /** The vault-wide link index: the warm one of the title index, or a fresh one. */
    public LinkIndex linkIndex() {
        if (noteTitleIndex != null) {
            return noteTitleIndex.linkIndex();
        }
        return buildLinkIndex(getAllNotes());
    }

    /**
     * The headings of the note {@code rawLink} names, written in {@code sourceNoteId}, in order
     * and outside code ({@code [[Nota#} lists them); none when it names no note.
     */
    public List<String> headingsOf(String rawLink, String sourceNoteId) {
        if (rawLink == null || rawLink.isBlank()) {
            return List.of();
        }
        return resolveLink(rawLink, sourceNoteId)
                .map(note -> NoteAnchors.headings(note.getContent()).stream().map(NoteAnchors.Heading::title).toList())
                .orElse(List.of());
    }

    /** Builds a link index for {@code notes}, giving each note its path in the vault. */
    public LinkIndex buildLinkIndex(List<Note> notes) {
        boolean fileVault = getStorageRoot().isPresent();
        Map<String, String> folderPaths = new HashMap<>();
        return LinkIndex.build(notes, note -> vaultPathOf(note, fileVault, folderPaths));
    }

    /**
     * The path of a note in the vault, as a link would write it: the file path in a folder
     * vault, the folder chain plus the title in SQLite ({@code Carpeta/Sub/Nota.md}).
     */
    private String vaultPathOf(Note note, boolean fileVault, Map<String, String> folderPaths) {
        if (fileVault) {
            return note.getId();
        }
        String title = note.getTitle();
        if (title == null || title.isBlank()) {
            return null;
        }
        String name = title.strip().replace('/', '-').replace('\\', '-') + ".md";
        String folderId = note.getParent() != null ? note.getParent().getId() : null;
        if (folderId == null || folderId.isBlank() || folderDAO == null) {
            return name;
        }
        String folder = folderPaths.computeIfAbsent(folderId, this::folderPathOf);
        return folder.isEmpty() ? name : folder + "/" + name;
    }

    /**
     * The path of the folder {@code folderId} in the vault ({@code Trabajo/Reuniones}): its id
     * in a folder vault, the chain of folder names with the database; empty when it has none.
     */
    public String folderPath(String folderId) {
        return FolderPaths.of(folderDAO, getStorageRoot().isPresent(), folderId);
    }

    private String folderPathOf(String folderId) {
        return FolderPaths.of(folderDAO, false, folderId);
    }

    /** The path of every folder of the vault ({@link #folderPath}), in no particular order. */
    public List<String> folderPaths() {
        if (folderDAO == null) {
            return List.of();
        }
        boolean fileVault = getStorageRoot().isPresent();
        List<String> paths = new ArrayList<>();
        for (Folder folder : folderDAO.fetchAllFoldersAsList()) {
            String path = folder != null ? FolderPaths.of(folderDAO, fileVault, folder.getId()) : "";
            if (!path.isEmpty()) {
                paths.add(path);
            }
        }
        return paths;
    }

    // ── Search Methods ──────────────────────────────────────────────────────
    /**
     * Searches notes by title and content.
     * 
     * @param query The search query
     * @return List of matching notes
     */
    public List<Note> searchNotes(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getAllNotes();
        }

        String searchLower = query.toLowerCase().trim();
        return getAllNotes().stream()
                .filter(note -> matchesSearch(note, searchLower))
                .collect(Collectors.toList());
    }

    /**
     * Searches notes within a specific folder.
     * 
     * @param query  The search query
     * @param folder The folder to search in (null for all notes)
     * @return List of matching notes
     */
    public List<Note> searchNotesInFolder(String query, Folder folder) {
        List<Note> notes = folder != null ? getNotesByFolder(folder) : getAllNotes();

        if (query == null || query.trim().isEmpty()) {
            return notes;
        }

        String searchLower = query.toLowerCase().trim();
        return notes.stream()
                .filter(note -> matchesSearch(note, searchLower))
                .collect(Collectors.toList());
    }

    /**
     * Checks if a note matches a search query.
     * 
     * @param note        The note to check
     * @param searchLower The lowercase search query
     * @return true if the note matches
     */
    private boolean matchesSearch(Note note, String searchLower) {
        String title = note.getTitle() != null ? note.getTitle().toLowerCase() : "";
        if (title.contains(searchLower)) {
            return true;
        }
        String content = note.getContent() != null ? note.getContent().toLowerCase() : "";
        if (content.contains(searchLower)) {
            return true;
        }
        // A filesystem vault's list entries only hold the head of each file; read the rest
        // before deciding it does not match. Private bodies are ciphertext — never searched.
        if (!note.isContentComplete() && !note.isPrivate() && note.getId() != null) {
            Note full = noteDAO.getNoteById(note.getId());
            String fullContent = full != null && full.getContent() != null ? full.getContent().toLowerCase() : "";
            return fullContent.contains(searchLower);
        }
        return false;
    }

    // ── Sorting Methods ─────────────────────────────────────────────────────
    /**
     * Sorts a list of notes according to the specified option.
     * 
     * @param notes  The notes to sort
     * @param option The sorting option
     * @return Sorted list of notes
     */
    public List<Note> sortNotes(List<Note> notes, SortOption option) {
        if (notes == null || notes.isEmpty()) {
            return new ArrayList<>();
        }

        List<Note> sorted = new ArrayList<>(notes);
        Comparator<Note> comparator = getComparator(option);
        sorted.sort(comparator);
        return sorted;
    }

    /**
     * Gets the comparator for a sort option.
     * 
     * @param option The sort option
     * @return The appropriate comparator
     */
    private Comparator<Note> getComparator(SortOption option) {
        switch (option) {
            case TITLE_ASC:
                return Comparator.comparing(
                        n -> n.getTitle() != null ? n.getTitle().toLowerCase() : "",
                        Comparator.nullsLast(String::compareTo));
            case TITLE_DESC:
                return Comparator.comparing(
                        (Note n) -> n.getTitle() != null ? n.getTitle().toLowerCase() : "",
                        Comparator.nullsLast(String::compareTo)).reversed();
            case CREATED_NEWEST:
                return Comparator.comparing(
                        (Note n) -> n.getCreatedDate() != null ? n.getCreatedDate() : "",
                        Comparator.nullsLast(String::compareTo)).reversed();
            case CREATED_OLDEST:
                return Comparator.comparing(
                        n -> n.getCreatedDate() != null ? n.getCreatedDate() : "",
                        Comparator.nullsLast(String::compareTo));
            case MODIFIED_NEWEST:
                return Comparator.comparing(
                        (Note n) -> getEffectiveModifiedDate(n),
                        Comparator.nullsLast(String::compareTo)).reversed();
            case MODIFIED_OLDEST:
                return Comparator.comparing(
                        n -> getEffectiveModifiedDate(n),
                        Comparator.nullsLast(String::compareTo));
            default:
                return Comparator.comparing(
                        (Note n) -> getEffectiveModifiedDate(n),
                        Comparator.nullsLast(String::compareTo)).reversed();
        }
    }

    /**
     * Gets the effective modified date (falls back to created date if null).
     * 
     * @param note The note
     * @return The effective date string
     */
    private String getEffectiveModifiedDate(Note note) {
        if (note.getModifiedDate() != null) {
            return note.getModifiedDate();
        }
        return note.getCreatedDate() != null ? note.getCreatedDate() : "";
    }

    // ── Favorites Management ────────────────────────────────────────────────
    /**
     * Toggles the favorite status of a note.
     * 
     * @param note The note
     * @return The new favorite status
     */
    public boolean toggleFavorite(Note note) {
        if (note == null) {
            throw new IllegalArgumentException("Note cannot be null");
        }

        boolean newStatus = !note.isFavorite();
        note.setFavorite(newStatus);
        persistNote(note, null, false);
        logger.info("Note '" + note.getTitle() + "' favorite status: " + newStatus);
        return newStatus;
    }

    /**
     * Toggles the pinned status of a note.
     *
     * @param note The note
     * @return The new pinned status
     */
    public boolean togglePinned(Note note) {
        if (note == null) {
            throw new IllegalArgumentException("Note cannot be null");
        }

        boolean newStatus = !note.isPinned();
        note.setPinned(newStatus);
        persistNote(note, null, false);
        logger.info("Note '" + note.getTitle() + "' pinned status: " + newStatus);
        return newStatus;
    }

    // ── Utility Methods ─────────────────────────────────────────────────────
    /**
     * Counts words in text content.
     * 
     * @param text The text to count
     * @return Word count
     */
    public int countWords(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    /**
     * Counts characters in text content.
     * 
     * @param text The text to count
     * @return Character count
     */
    public int countCharacters(String text) {
        return text != null ? text.length() : 0;
    }
}
