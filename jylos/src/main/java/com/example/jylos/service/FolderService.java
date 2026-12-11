package com.example.jylos.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.dao.FolderColorStore;
import com.example.jylos.data.dao.VaultSettingsStore;
import com.example.jylos.data.dao.interfaces.FolderDAO;
import com.example.jylos.data.dao.interfaces.NoteDAO;
import com.example.jylos.data.models.Folder;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.interfaces.Component;
import com.example.jylos.exceptions.DataAccessException;

/**
 * Service layer for folder-related business logic.
 * Provides a clean API for folder operations, including hierarchical
 * management.
 * 
 * <p>
 * This service handles:
 * </p>
 * <ul>
 * <li>CRUD operations for folders</li>
 * <li>Folder hierarchy management (parent-child relationships)</li>
 * <li>Note assignment to folders</li>
 * <li>Folder tree traversal</li>
 * </ul>
 * 
 * @author Edu Díaz (RGiskard7)
 * @since 1.1.0
 */
public class FolderService {

    private static final Logger logger = LoggerConfig.getLogger(FolderService.class);

    private final FolderDAO folderDAO;
    private final NoteDAO noteDAO;
    /** The folders' colours; {@code null} where colours are not kept. */
    private final FolderColorStore colors;
    /** The vault's settings, which name folders by path; {@code null} where they are not kept. */
    private final VaultSettingsStore settings;
    /** Hear where a folder renamed or moved was and is. */
    private final List<BiConsumer<String, String>> folderMoved = new CopyOnWriteArrayList<>();

    /**
     * Creates a new FolderService with the required DAOs.
     * 
     * @param folderDAO Data access object for folders
     * @param noteDAO   Data access object for notes
     */
    public FolderService(FolderDAO folderDAO, NoteDAO noteDAO) {
        this(folderDAO, noteDAO, null);
    }

    /**
     * As {@link #FolderService(FolderDAO, NoteDAO)}, keeping the folders' colours in
     * {@code colors} ({@code null} for none): a folder's colour follows it when it is renamed
     * or moved, and goes with it when it is deleted.
     */
    public FolderService(FolderDAO folderDAO, NoteDAO noteDAO, FolderColorStore colors) {
        this(folderDAO, noteDAO, colors, null);
    }

    /**
     * As {@link #FolderService(FolderDAO, NoteDAO, FolderColorStore)}, and the vault's
     * {@code settings} ({@code null} for none) follow a folder they name when it is renamed or
     * moved.
     */
    public FolderService(FolderDAO folderDAO, NoteDAO noteDAO, FolderColorStore colors, VaultSettingsStore settings) {
        this.folderDAO = folderDAO;
        this.noteDAO = noteDAO;
        this.colors = colors;
        this.settings = settings;
        logger.info("FolderService initialized");
    }

    /** {@code folder}'s colour ({@code #rrggbb}), or {@code null} if it has none. */
    public String folderColor(Folder folder) {
        return colors != null && folder != null ? colors.colorOf(folder.getId()) : null;
    }

    /** Gives {@code folder} the colour {@code hex} ({@code #rrggbb}), or none for {@code null}. */
    public void setFolderColor(Folder folder, String hex) {
        if (colors != null && folder != null) {
            colors.setColor(folder.getId(), hex);
        }
    }

    // ── CRUD Operations ─────────────────────────────────────────────────────
    /**
     * Creates a new folder in the root.
     * 
     * @param title The folder title
     * @return The created folder with its generated ID
     */
    public Folder createFolder(String title) {
        Folder folder = new Folder(title);
        String folderId = folderDAO.createFolder(folder);
        if (folderId == null || folderId.isEmpty()) {
            throw new DataAccessException("Failed to create folder: " + title, null);
        }
        folder.setId(folderId);
        logger.info("Created folder: " + title + " (ID: " + folderId + ")");
        return folder;
    }

    /**
     * Creates a new subfolder under a parent folder.
     * 
     * @param title        The subfolder title
     * @param parentFolder The parent folder
     * @return The created subfolder
     */
    public Folder createSubfolder(String title, Folder parentFolder) {
        // Created in its parent directly: created at the root and then moved, it took a "(1)"
        // whenever the root had a folder with the same name.
        Folder subfolder = new Folder(title);
        if (parentFolder != null && parentFolder.getId() != null) {
            subfolder.setParent(parentFolder);
        }
        String folderId = folderDAO.createFolder(subfolder);
        if (folderId == null || folderId.isEmpty()) {
            throw new DataAccessException("Failed to create folder: " + title, null);
        }
        subfolder.setId(folderId);
        if (parentFolder != null && parentFolder.getId() != null) {
            folderDAO.addSubFolder(parentFolder, subfolder);
            logger.info("Added subfolder '" + title + "' to parent: " + parentFolder.getTitle());
        }
        return subfolder;
    }

    /**
     * Retrieves a folder by its ID.
     * 
     * @param id The folder ID
     * @return Optional containing the folder if found
     */
    public Optional<Folder> getFolderById(String id) {
        Folder folder = folderDAO.getFolderById(id);
        return Optional.ofNullable(folder);
    }

    /**
     * Updates an existing folder.
     * 
     * @param folder The folder with updated data
     */
    public void updateFolder(Folder folder) {
        if (folder == null || folder.getId() == null) {
            throw new IllegalArgumentException("Folder or folder ID cannot be null");
        }
        folderDAO.updateFolder(folder);
        logger.info("Updated folder: " + folder.getTitle());
    }

    /**
     * Renames a folder.
     * 
     * @param folder  The folder to rename
     * @param newName The new name
     */
    public Folder renameFolder(Folder folder, String newName) {
        if (folder == null || newName == null || newName.trim().isEmpty()) {
            throw new IllegalArgumentException("Folder and new name cannot be null or empty");
        }
        String previousId = folderDAO.currentId(folder.getId());
        String previousPath = pathOf(previousId);
        folder.setTitle(newName.trim());
        updateFolder(folder);
        if (colors != null) {
            colors.move(previousId, folder.getId());
        }
        // The notes inside changed path too: listed where they were, they would be lost.
        noteDAO.refreshCache();
        settingsFollow(previousPath, folder.getId());
        return folder;
    }

    /**
     * Deletes a folder by its ID.
     * Notes in the folder will be moved to root (no parent).
     * 
     * @param folderId The ID of the folder to delete
     */
    public void deleteFolder(String folderId) {
        String currentId = folderDAO.currentId(folderId);
        folderDAO.deleteFolder(folderId);
        if (colors != null) {
            colors.remove(currentId);
        }
        folderDAO.refreshCache();
        noteDAO.refreshCache();
        logger.info("Deleted folder ID: " + folderId);
    }

    /**
     * Permanently deletes a folder.
     * 
     * @param folderId The ID of the folder to delete
     */
    public void permanentlyDeleteFolder(String folderId) {
        folderDAO.permanentlyDeleteFolder(folderId);
        if (colors != null) {
            colors.remove(folderId);
        }
        folderDAO.refreshCache();
        noteDAO.refreshCache();
        logger.info("Permanently deleted folder ID: " + folderId);
    }

    /**
     * Restores a deleted folder from the trash.
     * 
     * @param folderId The ID of the folder to restore
     */
    public void restoreFolder(String folderId) {
        folderDAO.restoreFolder(folderId);
        folderDAO.refreshCache();
        noteDAO.refreshCache();
        logger.info("Restored folder ID: " + folderId);
    }

    // ── Retrieval Methods ───────────────────────────────────────────────────
    /**
     * Fetches all folders as a flat list.
     * 
     * @return List of all folders
     */
    public List<Folder> getAllFolders() {
        return folderDAO.fetchAllFoldersAsList();
    }

    /**
     * Fetches only root folders (top-level: not nested inside another folder).
     *
     * <p>"Has no parent" cannot be expressed as {@code getParentFolder() == null} alone,
     * because the two backends disagree on what a top-level folder's parent is. SQLite
     * stores no parent row and returns {@code null}. The filesystem backend resolves the
     * parent by walking the path up, so a top-level folder's parent comes back as the
     * synthetic {@code ROOT} folder standing for the vault directory itself — never null.
     * The old {@code parent == null} filter therefore returned EVERY root folder on
     * SQLite and NONE of them on a filesystem vault: measured against a real 922-folder
     * vault it returned 0, which silently flattened everything downstream of it (the
     * publish dialog's folder tree, and the exported site's folder mirroring, which both
     * seed their walk here).</p>
     *
     * <p>Asking whether the parent is itself a real folder covers both: a synthetic root
     * is not in {@link #getAllFolders()} (the filesystem backend excludes it explicitly),
     * and neither is {@code null}, so top-level folders qualify either way, while a
     * genuinely nested folder's parent is in that set and is correctly excluded.</p>
     *
     * @return List of root folders
     */
    public List<Folder> getRootFolders() {
        List<Folder> allFolders = getAllFolders();
        Set<String> realFolderIds = allFolders.stream()
                .map(Folder::getId)
                .collect(Collectors.toSet());
        return allFolders.stream()
                .filter(folder -> {
                    Folder parent = folderDAO.getParentFolder(folder.getId());
                    return parent == null || !realFolderIds.contains(parent.getId());
                })
                .collect(Collectors.toList());
    }

    /**
     * Fetches all deleted folders (the trash root).
     * 
     * @return The root folder of the trash containing deleted subfolders
     */
    public Folder getTrashFolders() {
        return folderDAO.fetchTrashFolders();
    }

    /**
     * Fetches subfolders of a parent folder.
     * 
     * @param parentFolder The parent folder
     * @return List of subfolders
     */
    public List<Folder> getSubfolders(Folder parentFolder) {
        if (parentFolder == null || parentFolder.getId() == null) {
            return new ArrayList<>();
        }

        // One level: callers that want deeper folders ask for them in turn.
        return new ArrayList<>(folderDAO.fetchDirectSubfolders(parentFolder));
    }

    /**
     * Loads subfolders of a parent folder recursively up to a certain depth.
     * 
     * @param parentFolder The parent folder
     * @param depth        The depth to load
     */
    public void loadSubfolders(Folder parentFolder, int depth) {
        if (parentFolder != null && parentFolder.getId() != null) {
            folderDAO.loadSubFolders(parentFolder, depth);
        }
    }

    /**
     * Gets the parent folder of a folder.
     * 
     * @param folder The folder
     * @return Optional containing the parent folder if it exists
     */
    public Optional<Folder> getParentFolder(Folder folder) {
        if (folder == null || folder.getId() == null) {
            return Optional.empty();
        }
        Folder parent = folderDAO.getParentFolder(folder.getId());
        return Optional.ofNullable(parent);
    }

    /**
     * Loads the complete folder hierarchy starting from root.
     * 
     * @return List of root folders with loaded subfolders
     */
    public List<Folder> loadFolderHierarchy() {
        List<Folder> rootFolders = getRootFolders();
        for (Folder root : rootFolders) {
            loadSubfoldersRecursively(root);
        }
        return rootFolders;
    }

    /**
     * Recursively loads subfolders.
     * 
     * @param folder The folder to load subfolders for
     */
    private void loadSubfoldersRecursively(Folder folder) {
        folderDAO.loadSubFolders(folder);
        for (Component child : folder.getChildren()) {
            if (child instanceof Folder) {
                loadSubfoldersRecursively((Folder) child);
            }
        }
    }

    // ── Note Management ─────────────────────────────────────────────────────
    /**
     * Gets all notes in a folder.
     * 
     * @param folder The folder
     * @return List of notes in the folder
     */
    public List<Note> getNotesInFolder(Folder folder) {
        if (folder == null || folder.getId() == null) {
            return new ArrayList<>();
        }
        return noteDAO.fetchNotesByFolderId(folder.getId());
    }

    /**
     * Adds a note to a folder.
     * 
     * @param folder The target folder
     * @param note   The note to add
     */
    public void addNoteToFolder(Folder folder, Note note) {
        if (folder == null || note == null) {
            throw new IllegalArgumentException("Folder and note cannot be null");
        }
        folderDAO.addNote(folder, note);
        logger.info("Added note '" + note.getTitle() + "' to folder: " + folder.getTitle());
    }

    /**
     * Moves a note to a different folder.
     * 
     * @param note      The note to move
     * @param newFolder The target folder (null for root)
     */
    public void moveNoteToFolder(Note note, Folder newFolder) {
        if (note == null) {
            throw new IllegalArgumentException("Note cannot be null");
        }
        String previousNoteId = note.getId();
        if (newFolder != null) {
            folderDAO.addNote(newFolder, note);
            logger.info("Moved note '" + note.getTitle() + "' to folder: " + newFolder.getTitle());
        } else {
            folderDAO.moveNoteToRoot(note);
            logger.info("Moved note '" + note.getTitle() + "' to root");
        }
        noteDAO.reindexMovedNote(previousNoteId, note);
    }

    /**
     * Moves a folder under a new parent folder.
     *
     * @param folder      Folder to move
     * @param targetParent Destination parent folder (null for root)
     */
    public void moveFolderToFolder(Folder folder, Folder targetParent) {
        if (folder == null || folder.getId() == null) {
            throw new IllegalArgumentException("Folder cannot be null");
        }
        if (!canMoveFolder(folder, targetParent)) {
            throw new IllegalArgumentException("Invalid folder move");
        }
        String previousId = folderDAO.currentId(folder.getId());
        String previousPath = pathOf(previousId);
        if (targetParent == null || "ROOT".equals(targetParent.getId())) {
            folderDAO.moveFolderToRoot(folder);
            logger.info("Moved folder '" + folder.getTitle() + "' to root");
        } else {
            folderDAO.addSubFolder(targetParent, folder);
            logger.info("Moved folder '" + folder.getTitle() + "' to folder: " + targetParent.getTitle());
        }
        if (colors != null) {
            colors.move(previousId, folder.getId());
        }
        folderDAO.refreshCache();
        noteDAO.refreshCache();
        settingsFollow(previousPath, folder.getId());
    }

    /**
     * Tells {@code listener} where each folder renamed or moved here was and where it is now,
     * by its path in the vault ({@code Notas}, {@code Archivo/Notas}), until the returned
     * action is run.
     */
    public Runnable addFolderMovedListener(BiConsumer<String, String> listener) {
        if (listener == null) {
            return () -> { };
        }
        folderMoved.add(listener);
        return () -> folderMoved.remove(listener);
    }

    /** The path of the folder {@code folderId} in the vault, when someone follows folders. */
    private String pathOf(String folderId) {
        return settings != null || !folderMoved.isEmpty()
                ? FolderPaths.of(folderDAO, noteDAO.storageRoot().isPresent(), folderId) : "";
    }

    /**
     * The settings naming the folder that was at {@code previousPath} follow it to where
     * {@code folderId} is now, and the listener hears of it.
     */
    private void settingsFollow(String previousPath, String folderId) {
        if (previousPath.isEmpty()) {
            return;
        }
        String now = pathOf(folderDAO.currentId(folderId));
        if (now.isEmpty() || now.equals(previousPath)) {
            return;
        }
        if (settings != null) {
            settings.movePath(previousPath, now);
        }
        for (BiConsumer<String, String> listener : folderMoved) {
            listener.accept(previousPath, now);
        }
    }

    /**
     * Validates whether a folder can be moved under a target parent.
     */
    public boolean canMoveFolder(Folder folder, Folder targetParent) {
        if (folder == null || folder.getId() == null || "ROOT".equals(folder.getId())) {
            return false;
        }
        if (targetParent == null) {
            return true;
        }
        if (targetParent.getId() == null) {
            return false;
        }
        String folderId = folder.getId();
        String targetId = targetParent.getId();
        if (folderId.equals(targetId)) {
            return false;
        }
        Folder cursor = targetParent;
        int safety = 0;
        while (cursor != null && cursor.getId() != null && safety++ < 512) {
            if (folderId.equals(cursor.getId())) {
                return false;
            }
            cursor = folderDAO.getParentFolder(cursor.getId());
        }
        return true;
    }

    // ── Path Methods ────────────────────────────────────────────────────────
    /**
     * Gets the full path of a folder (e.g., "/Parent/Child/Current").
     * 
     * @param folder The folder
     * @return The folder path
     */
    public String getFolderPath(Folder folder) {
        if (folder == null) {
            return "/";
        }
        return folder.getPath();
    }

    public Optional<String> getStoragePath(Folder folder) {
        if (folder == null || folder.getId() == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(folderDAO.getPathFolder(folder.getId()));
    }

    /**
     * Gets the breadcrumb path as a list of folders from root to current.
     * 
     * @param folder The folder
     * @return List of folders in the path
     */
    public List<Folder> getBreadcrumbPath(Folder folder) {
        List<Folder> path = new ArrayList<>();
        Folder current = folder;

        while (current != null) {
            path.add(0, current);
            current = folderDAO.getParentFolder(current.getId());
        }

        return path;
    }

    // ── Utility Methods ─────────────────────────────────────────────────────
    /**
     * Checks if a folder name already exists at root level.
     * 
     * @param name The folder name to check
     * @return true if a folder with this name exists at root
     */
    public boolean folderExistsAtRoot(String name) {
        return getRootFolders().stream()
                .anyMatch(f -> f.getTitle().equalsIgnoreCase(name));
    }

    /**
     * Checks if a subfolder name already exists under a parent.
     * 
     * @param name   The subfolder name to check
     * @param parent The parent folder
     * @return true if a subfolder with this name exists
     */
    public boolean subfolderExists(String name, Folder parent) {
        return getSubfolders(parent).stream()
                .anyMatch(f -> f.getTitle().equalsIgnoreCase(name));
    }

    /**
     * Gets the total count of folders.
     * 
     * @return Total folder count
     */
    public int getFolderCount() {
        return getAllFolders().size();
    }

    /**
     * Gets the count of notes in a folder.
     * 
     * @param folder The folder
     * @return Note count in the folder
     */
    public int getNoteCount(Folder folder) {
        return getNotesInFolder(folder).size();
    }
}
