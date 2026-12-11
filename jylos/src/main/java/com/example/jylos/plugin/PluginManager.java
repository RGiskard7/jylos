package com.example.jylos.plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import com.example.jylos.config.LoggerConfig;
import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.NoteService;
import com.example.jylos.service.TagService;
import com.example.jylos.ui.components.CommandPalette;

/**
 * Manages the lifecycle and state of all plugins.
 * 
 * <p>
 * Responsibilities:
 * </p>
 * <ul>
 * <li>Register and unregister plugins</li>
 * <li>Initialize and shutdown plugins</li>
 * <li>Enable and disable plugins</li>
 * <li>Track plugin states</li>
 * <li>Resolve plugin dependencies</li>
 * </ul>
 * 
 * @author Edu Díaz (RGiskard7)
 * @since 1.2.0
 */
public class PluginManager {

    private static final Logger logger = LoggerConfig.getLogger(PluginManager.class);

    /**
     * Plugin states.
     */
    public enum PluginState {
        REGISTERED, // Plugin is registered but not initialized
        INITIALIZED, // Plugin is initialized and ready
        ENABLED, // Plugin is enabled and active
        DISABLED, // Plugin is disabled
        ERROR // Plugin encountered an error
    }

    private final NoteService noteService;
    private final FolderService folderService;
    private final TagService tagService;
    private final EventBus eventBus;
    private final CommandPalette commandPalette;
    private final PluginMenuRegistry menuRegistry;
    private final PluginNoteContextMenuRegistry noteContextMenuRegistry;
    private final SidePanelRegistry sidePanelRegistry;
    private final PreviewEnhancerRegistry previewEnhancerRegistry;
    private final EditorHookRegistry editorHookRegistry;
    private final ToolbarRegistry toolbarRegistry;
    private final StatusBarRegistry statusBarRegistry;
    private final EditorBlockRendererRegistry editorBlockRendererRegistry;
    private final Consumer<Note> noteOpenAction;
    /** The note open in the editor, told to the plugins that start (see {@link #setOpenNote}). */
    private Supplier<Note> openNote = () -> null;
    private Predicate<String> textInserter = text -> false;
    private final BiConsumer<Integer, String> editorNavigateAction;

    // Plugin storage
    private final Map<String, Plugin> plugins = new HashMap<>();
    private final Map<String, PluginState> pluginStates = new HashMap<>();
    private final Map<String, PluginContext> pluginContexts = new HashMap<>();
    private final Map<String, PluginOrigin> origins = new HashMap<>();
    private PluginStates states = new PluginStates(Preferences.userNodeForPackage(PluginManager.class));

    /**
     * Creates a new PluginManager.
     *
     * @param noteService        The note service
     * @param folderService      The folder service
     * @param tagService         The tag service
     * @param eventBus           The event bus
     * @param commandPalette     The command palette
     * @param menuRegistry       The menu registry
     * @param sidePanelRegistry  The side panel registry
     * @param previewEnhancerRegistry The preview enhancer registry
     * @param editorHookRegistry The editor hook registry (nullable)
     * @param toolbarRegistry    The toolbar button registry (nullable)
     * @param editorBlockRendererRegistry The editor fenced-block renderer registry (nullable)
     * @param noteOpenAction     Owner callback for plugin note-open requests
     * @param editorNavigateAction Owner callback for plugin heading-navigation requests (nullable)
     * @param noteContextMenuRegistry The note context menu registry (nullable)
     * @param statusBarRegistry  The status bar item registry (nullable)
     */
    public PluginManager(
            NoteService noteService,
            FolderService folderService,
            TagService tagService,
            EventBus eventBus,
            CommandPalette commandPalette,
            PluginMenuRegistry menuRegistry,
            SidePanelRegistry sidePanelRegistry,
            PreviewEnhancerRegistry previewEnhancerRegistry,
            EditorHookRegistry editorHookRegistry,
            ToolbarRegistry toolbarRegistry,
            EditorBlockRendererRegistry editorBlockRendererRegistry,
            Consumer<Note> noteOpenAction,
            BiConsumer<Integer, String> editorNavigateAction,
            PluginNoteContextMenuRegistry noteContextMenuRegistry,
            StatusBarRegistry statusBarRegistry) {
        this.noteService = noteService;
        this.folderService = folderService;
        this.tagService = tagService;
        this.eventBus = eventBus;
        this.commandPalette = commandPalette;
        this.menuRegistry = menuRegistry;
        this.sidePanelRegistry = sidePanelRegistry;
        this.previewEnhancerRegistry = previewEnhancerRegistry;
        this.editorHookRegistry = editorHookRegistry;
        this.toolbarRegistry = toolbarRegistry;
        this.statusBarRegistry = statusBarRegistry;
        this.editorBlockRendererRegistry = editorBlockRendererRegistry;
        this.noteOpenAction = noteOpenAction;
        this.editorNavigateAction = editorNavigateAction;
        this.noteContextMenuRegistry = noteContextMenuRegistry;
    }

    /**
     * Registers a community plugin.
     * 
     * @param plugin The plugin to register
     * @return true if registered successfully, false otherwise
     */
    public boolean registerPlugin(Plugin plugin) {
        return registerPlugin(plugin, PluginOrigin.COMMUNITY);
    }

    /**
     * Registers a plugin, Jylos's own or the community's.
     *
     * @param plugin The plugin to register
     * @param origin where it comes from
     * @return true if registered successfully, false otherwise
     */
    public boolean registerPlugin(Plugin plugin, PluginOrigin origin) {
        if (plugin == null) {
            logger.warning("Attempted to register null plugin");
            return false;
        }

        String pluginId = plugin.getId();
        if (pluginId == null || pluginId.isEmpty()) {
            logger.warning("Plugin has invalid ID");
            return false;
        }

        if (plugins.containsKey(pluginId)) {
            logger.warning("Plugin already registered: " + pluginId);
            return false;
        }

        plugins.put(pluginId, plugin);
        pluginStates.put(pluginId, PluginState.REGISTERED);
        origins.put(pluginId, origin != null ? origin : PluginOrigin.COMMUNITY);
        logger.info("Registered plugin: " + plugin.getName() + " (" + pluginId + ")");

        return true;
    }

    /**
     * Unregisters a plugin.
     * 
     * @param pluginId The plugin ID
     * @return true if unregistered successfully, false otherwise
     */
    public boolean unregisterPlugin(String pluginId) {
        if (pluginId == null || !plugins.containsKey(pluginId)) {
            return false;
        }

        // Shutdown plugin first
        shutdownPlugin(pluginId);

        // Remove plugin
        plugins.remove(pluginId);
        pluginStates.remove(pluginId);
        origins.remove(pluginId);
        pluginContexts.remove(pluginId);

        // Remove UI components
        if (menuRegistry != null) {
            menuRegistry.removePluginMenuItems(pluginId);
        }
        if (noteContextMenuRegistry != null) {
            noteContextMenuRegistry.removePluginNoteContextMenuItems(pluginId);
        }
        if (sidePanelRegistry != null) {
            sidePanelRegistry.removeAllSidePanels(pluginId);
        }

        logger.info("Unregistered plugin: " + pluginId);
        return true;
    }

    /**
     * Initializes a plugin.
     * 
     * @param pluginId The plugin ID
     * @return true if initialized successfully, false otherwise
     */
    public boolean initializePlugin(String pluginId) {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            logger.warning("Plugin not found: " + pluginId);
            return false;
        }

        if (!states.isEnabled(pluginId, originOf(pluginId))) {
            pluginStates.put(pluginId, PluginState.DISABLED);
            logger.info("Plugin disabled by preferences, skipping initialization: " + pluginId);
            return true;
        }

        PluginState currentState = pluginStates.get(pluginId);
        if (currentState == PluginState.INITIALIZED || currentState == PluginState.ENABLED) {
            logger.fine("Plugin already initialized: " + pluginId);
            return true;
        }

        // Check dependencies
        String[] dependencies = plugin.getDependencies();
        for (String depId : dependencies) {
            if (!plugins.containsKey(depId)) {
                logger.warning("Plugin " + pluginId + " depends on missing plugin: " + depId);
                pluginStates.put(pluginId, PluginState.ERROR);
                return false;
            }
            if (!isPluginEnabled(depId)) {
                logger.warning("Plugin " + pluginId + " depends on disabled plugin: " + depId);
                pluginStates.put(pluginId, PluginState.ERROR);
                return false;
            }
        }

        try {
            // Create context
            PluginContext context = new PluginContext(
                    pluginId,
                    noteService,
                    folderService,
                    tagService,
                    eventBus,
                    commandPalette,
                    menuRegistry,
                    sidePanelRegistry,
                    previewEnhancerRegistry,
                    editorHookRegistry,
                    toolbarRegistry,
                    editorBlockRendererRegistry,
                    noteOpenAction,
                    editorNavigateAction,
                    noteContextMenuRegistry,
                    statusBarRegistry);
            // Read when asked, so a window wired after the plugins start is seen.
            context.useEditor(() -> openNote.get(), text -> textInserter.test(text));
            pluginContexts.put(pluginId, context);

            // Initialize plugin
            plugin.initialize(context);

            pluginStates.put(pluginId, PluginState.INITIALIZED);
            logger.info("Initialized plugin: " + plugin.getName() + " (" + pluginId + ")");

            if (plugin.isEnabled() && states.isEnabled(pluginId, originOf(pluginId))) {
                enablePlugin(pluginId);
            } else {
                pluginStates.put(pluginId, PluginState.DISABLED);
            }

            return true;
        } catch (Throwable t) {
            cleanupPluginRuntime(pluginId);
            pluginContexts.remove(pluginId);
            logger.log(Level.SEVERE, "Failed to initialize plugin " + pluginId, t);
            pluginStates.put(pluginId, PluginState.ERROR);
            return false;
        }
    }

    /**
     * Initializes all registered plugins in priority order.
     */
    public void initializeAll() {
        List<Plugin> sortedPlugins = sortPluginsForInitialization();
        for (Plugin plugin : sortedPlugins) {
            initializePlugin(plugin.getId());
        }
        logger.info("Initialized " + plugins.size() + " plugin(s)");
        announceOpenNote();
    }

    /**
     * The note open in the editor. The plugins that start (all of them at startup, or one
     * enabled later) are told it as a {@link NoteEvents.NoteSelectedEvent}, as when a note is
     * opened: the tabs come back before the plugins start, and a plugin that follows the open
     * note (an outline, a word count) would otherwise show nothing until another note opens.
     */
    public void setOpenNote(Supplier<Note> openNote) {
        this.openNote = openNote != null ? openNote : () -> null;
    }

    /**
     * Writes text at the cursor of the note open for editing, for {@link PluginContext#insertText}:
     * {@code false} when no note is open for editing.
     *
     * @since 2.9.0
     */
    public void setTextInserter(Predicate<String> inserter) {
        this.textInserter = inserter != null ? inserter : text -> false;
    }

    private void announceOpenNote() {
        Note note = openNote.get();
        if (eventBus != null && note != null) {
            eventBus.publish(new NoteEvents.NoteSelectedEvent(note));
        }
    }

    private List<Plugin> sortPluginsForInitialization() {
        Map<String, Plugin> byId = new LinkedHashMap<>();
        for (Plugin plugin : plugins.values()) {
            byId.put(plugin.getId(), plugin);
        }
        List<Plugin> sorted = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        List<Plugin> roots = new ArrayList<>(byId.values());
        roots.sort((a, b) -> Integer.compare(a.getPriority(), b.getPriority()));
        for (Plugin plugin : roots) {
            visitPluginForInit(plugin, byId, sorted, visiting, visited);
        }
        return sorted;
    }

    private void visitPluginForInit(
            Plugin plugin,
            Map<String, Plugin> byId,
            List<Plugin> sorted,
            Set<String> visiting,
            Set<String> visited) {
        if (plugin == null || visited.contains(plugin.getId())) {
            return;
        }
        if (!visiting.add(plugin.getId())) {
            logger.warning("Circular plugin dependency detected at: " + plugin.getId());
            return;
        }
        for (String dependencyId : plugin.getDependencies()) {
            Plugin dependency = byId.get(dependencyId);
            if (dependency != null) {
                visitPluginForInit(dependency, byId, sorted, visiting, visited);
            } else {
                logger.warning("Plugin '" + plugin.getId() + "' depends on missing plugin '" + dependencyId + "'");
            }
        }
        visiting.remove(plugin.getId());
        visited.add(plugin.getId());
        sorted.add(plugin);
    }

    /**
     * Shuts down a plugin.
     * 
     * @param pluginId The plugin ID
     */
    public void shutdownPlugin(String pluginId) {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            return;
        }

        PluginState state = pluginStates.get(pluginId);
        PluginContext context = pluginContexts.get(pluginId);
        if (context == null
                && state != PluginState.INITIALIZED
                && state != PluginState.ENABLED) {
            return;
        }

        try {
            plugin.shutdown();
            pluginStates.put(pluginId, PluginState.DISABLED);
            logger.info("Shut down plugin: " + pluginId);
        } catch (Throwable t) {
            logger.log(Level.WARNING, "Error shutting down plugin " + pluginId, t);
        } finally {
            cleanupPluginRuntime(pluginId);
        }
    }

    /**
     * Shuts down all plugins.
     */
    public void shutdownAll() {
        for (String pluginId : new ArrayList<>(plugins.keySet())) {
            shutdownPlugin(pluginId);
        }
        logger.info("Shut down all plugins");
    }

    /**
     * Enables a plugin.
     * 
     * @param pluginId The plugin ID
     * @return true if enabled successfully, false otherwise
     */
    public boolean enablePlugin(String pluginId) {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            return false;
        }

        PluginState currentState = pluginStates.get(pluginId);
        if (currentState == PluginState.ENABLED) {
            return true;
        }

        states.setEnabled(pluginId, true);
        boolean started = false;
        if (currentState == PluginState.REGISTERED || currentState == PluginState.DISABLED) {
            if (!initializePlugin(pluginId)) {
                return false;
            }
            started = true;
        }

        pluginStates.put(pluginId, PluginState.ENABLED);
        logger.info("Enabled plugin: " + pluginId);
        if (started) {
            announceOpenNote();
        }
        return true;
    }

    /**
     * Disables a plugin.
     * 
     * @param pluginId The plugin ID
     * @return true if disabled successfully, false otherwise
     */
    public boolean disablePlugin(String pluginId) {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            return false;
        }

        try {
            plugin.shutdown();
        } catch (Throwable t) {
            logger.log(Level.WARNING, "Error while disabling plugin " + pluginId, t);
        }

        pluginStates.put(pluginId, PluginState.DISABLED);
        cleanupPluginRuntime(pluginId);
        states.setEnabled(pluginId, false);

        logger.info("Disabled plugin: " + pluginId);
        return true;
    }

    /**
     * Installs a plugin JAR into the user plugins directory and activates it.
     *
     * @param sourceJar JAR selected by the user
     * @return installed plugin
     * @throws IOException if the JAR cannot be copied or loaded
     */
    public Plugin installPluginJar(Path sourceJar) throws IOException {
        if (!communityPluginsAllowed()) {
            throw new IOException("Community plugins are turned off (restricted mode)");
        }
        Path installedJar = PluginLoader.installPluginJar(sourceJar);
        Plugin plugin = PluginLoader.loadCommunityJar(installedJar);
        String needed = PluginLoader.incompatibleCommunityJars().get(installedJar.getFileName().toString());
        if (plugin == null && needed != null) {
            deleteInstalledCopyIfNeeded(sourceJar, installedJar);
            throw new IOException("This plugin needs Jylos " + needed + " or later");
        }
        if (plugin == null) {
            deleteInstalledCopyIfNeeded(sourceJar, installedJar);
            throw new IOException("The selected JAR does not contain a valid Jylos plugin");
        }
        if (plugins.containsKey(plugin.getId())) {
            PluginLoader.releasePluginJar(installedJar);
            deleteInstalledCopyIfNeeded(sourceJar, installedJar);
            throw new IOException("Plugin already installed: " + plugin.getId());
        }
        states.setEnabled(plugin.getId(), true);
        if (!registerPlugin(plugin, PluginOrigin.COMMUNITY) || !initializePlugin(plugin.getId())) {
            plugins.remove(plugin.getId());
            pluginStates.remove(plugin.getId());
            origins.remove(plugin.getId());
            pluginContexts.remove(plugin.getId());
            PluginLoader.releasePluginJar(installedJar);
            deleteInstalledCopyIfNeeded(sourceJar, installedJar);
            throw new IOException("Could not initialize plugin: " + plugin.getId());
        }
        return plugin;
    }

    /**
     * Uninstalls a plugin by shutting it down and deleting its JAR from the user
     * plugins directory.
     *
     * <p>Only plugins backed by a JAR in the primary user plugin directory are
     * removable. Bundled application files and unknown locations are deliberately
     * protected.</p>
     *
     * @param pluginId plugin identifier
     * @return removed plugin
     * @throws IOException if the plugin cannot be removed from disk
     */
    public Plugin uninstallPlugin(String pluginId) throws IOException {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            throw new IOException("Plugin not found: " + pluginId);
        }
        if (!PluginLoader.isPluginRemovable(pluginId)) {
            throw new IOException("Plugin cannot be removed from the user plugins directory: " + pluginId);
        }

        shutdownPlugin(pluginId);
        PluginLoader.deletePluginJar(pluginId);

        plugins.remove(pluginId);
        pluginStates.remove(pluginId);
        origins.remove(pluginId);
        pluginContexts.remove(pluginId);
        states.forget(pluginId);

        logger.info("Uninstalled plugin: " + pluginId);
        return plugin;
    }

    /**
     * Checks whether a plugin can be removed by the plugin manager.
     *
     * @param pluginId plugin identifier
     * @return {@code true} when its JAR is in the user plugins directory
     */
    public boolean isPluginRemovable(String pluginId) {
        // Jylos's own plugins come with the installation, even when the portable build keeps
        // them in the user's folder.
        return originOf(pluginId) == PluginOrigin.COMMUNITY && PluginLoader.isPluginRemovable(pluginId);
    }

    /**
     * Loads the plugins the user has copied into their plugins folder since they were last read,
     * as community plugins, without restarting. A JAR whose plugin id is already loaded is left out.
     *
     * @return the plugins added
     */
    public List<Plugin> reloadCommunityPlugins() {
        List<Plugin> added = new ArrayList<>();
        if (!communityPluginsAllowed()) {
            return added;
        }
        for (Path jar : PluginLoader.unloadedCommunityJars()) {
            Plugin plugin = PluginLoader.loadCommunityJar(jar);
            if (plugin == null) {
                continue;
            }
            if (plugins.containsKey(plugin.getId())) {
                logger.info("Not loading " + jar + ": plugin '" + plugin.getId() + "' is already loaded");
                PluginLoader.releasePluginJar(jar);
                continue;
            }
            if (registerPlugin(plugin, PluginOrigin.COMMUNITY) && initializePlugin(plugin.getId())) {
                added.add(plugin);
            }
        }
        return added;
    }

    /** Whether community plugins are loaded (restricted mode off). */
    public boolean communityPluginsAllowed() {
        return states.communityAllowed(PluginLoader.getPluginsDirectoryFile().toPath());
    }

    /**
     * Turns restricted mode off ({@code allowed}) or on. On, the community plugins are stopped
     * and unloaded, keeping whether each one was on; off, they are loaded again as they were.
     */
    public void setCommunityPluginsAllowed(boolean allowed) {
        states.setCommunityAllowed(allowed);
        if (allowed) {
            reloadCommunityPlugins();
            return;
        }
        for (String id : new ArrayList<>(plugins.keySet())) {
            if (originOf(id) != PluginOrigin.COMMUNITY) {
                continue;
            }
            shutdownPlugin(id);
            Path jar = PluginLoader.jarOf(id);
            plugins.remove(id);
            pluginStates.remove(id);
            pluginContexts.remove(id);
            origins.remove(id);
            PluginLoader.releasePluginJar(jar);
            logger.info("Restricted mode: unloaded community plugin " + id);
        }
    }

    /** Whether the plugin is Jylos's own or the community's ({@code COMMUNITY} if unknown). */
    public PluginOrigin originOf(String pluginId) {
        return origins.getOrDefault(pluginId, PluginOrigin.COMMUNITY);
    }

    private void deleteInstalledCopyIfNeeded(Path sourceJar, Path installedJar) throws IOException {
        if (sourceJar == null || installedJar == null) {
            return;
        }
        Path source = sourceJar.toAbsolutePath().normalize();
        Path installed = installedJar.toAbsolutePath().normalize();
        if (!source.equals(installed)) {
            Files.deleteIfExists(installed);
        }
    }

    private void cleanupPluginRuntime(String pluginId) {
        if (menuRegistry != null) {
            menuRegistry.removePluginMenuItems(pluginId);
        }
        if (noteContextMenuRegistry != null) {
            noteContextMenuRegistry.removePluginNoteContextMenuItems(pluginId);
        }
        if (sidePanelRegistry != null) {
            sidePanelRegistry.removeAllSidePanels(pluginId);
        }
        if (previewEnhancerRegistry != null) {
            previewEnhancerRegistry.unregisterPreviewEnhancer(pluginId);
        }
        if (editorHookRegistry != null) {
            editorHookRegistry.unregisterEditorHooks(pluginId);
        }
        if (toolbarRegistry != null) {
            toolbarRegistry.removeToolbarButtons(pluginId);
        }
        if (statusBarRegistry != null) {
            statusBarRegistry.removeStatusBarItems(pluginId);
        }
        if (editorBlockRendererRegistry != null) {
            editorBlockRendererRegistry.unregisterEditorBlockRenderers(pluginId);
        }
        FileViews.unregisterAll(pluginId);
        NewTabActions.unregisterAll(pluginId);
        McpTools.unregisterAll(pluginId);
        McpResources.unregisterAll(pluginId);
        PluginContext context = pluginContexts.get(pluginId);
        if (context != null) {
            context.unregisterAllCommands();
            context.unsubscribeAll();
        }
    }

    /**
     * Keeps the plugins' states (on or off, restricted mode) in {@code node} instead of the
     * user's preferences; for tests, which must not depend on or change the user's.
     */
    public void usePreferences(Preferences node) {
        this.states = new PluginStates(node);
    }

    /**
     * Checks if a plugin is enabled.
     * 
     * @param pluginId The plugin ID
     * @return true if enabled, false otherwise
     */
    public boolean isPluginEnabled(String pluginId) {
        PluginState state = pluginStates.get(pluginId);
        return state == PluginState.ENABLED || state == PluginState.INITIALIZED;
    }

    /**
     * Gets the state of a plugin.
     * 
     * @param pluginId The plugin ID
     * @return The plugin state, or null if plugin not found
     */
    public PluginState getPluginState(String pluginId) {
        return pluginStates.get(pluginId);
    }

    /**
     * Gets a plugin by ID.
     * 
     * @param pluginId The plugin ID
     * @return The plugin, or empty if not found
     */
    public Optional<Plugin> getPlugin(String pluginId) {
        return Optional.ofNullable(plugins.get(pluginId));
    }

    /**
     * Gets all registered plugins.
     * 
     * @return List of all plugins
     */
    public List<Plugin> getAllPlugins() {
        return new ArrayList<>(plugins.values());
    }

    /**
     * Gets all enabled plugins.
     * 
     * @return List of enabled plugins
     */
    public List<Plugin> getEnabledPlugins() {
        return plugins.values().stream()
                .filter(p -> isPluginEnabled(p.getId()))
                .collect(Collectors.toList());
    }

    /**
     * Gets all disabled plugins.
     * 
     * @return List of disabled plugins
     */
    public List<Plugin> getDisabledPlugins() {
        return plugins.values().stream()
                .filter(p -> !isPluginEnabled(p.getId()))
                .collect(Collectors.toList());
    }

    /**
     * Gets the number of registered plugins.
     * 
     * @return The plugin count
     */
    public int getPluginCount() {
        return plugins.size();
    }

    /**
     * Gets plugin information as a string.
     * 
     * @param pluginId The plugin ID
     * @return Plugin information string
     */
    public String getPluginInfo(String pluginId) {
        Plugin plugin = plugins.get(pluginId);
        if (plugin == null) {
            return "Plugin not found: " + pluginId;
        }

        PluginState state = pluginStates.get(pluginId);
        StringBuilder info = new StringBuilder();
        info.append("Name: ").append(plugin.getName()).append("\n");
        info.append("ID: ").append(plugin.getId()).append("\n");
        info.append("Version: ").append(plugin.getVersion()).append("\n");
        info.append("State: ").append(state).append("\n");
        if (!plugin.getAuthor().isEmpty()) {
            info.append("Author: ").append(plugin.getAuthor()).append("\n");
        }
        if (!plugin.getDescription().isEmpty()) {
            info.append("Description: ").append(plugin.getDescription()).append("\n");
        }

        return info.toString();
    }
}
