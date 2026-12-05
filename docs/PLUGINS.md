# Plugins

Español: [es/PLUGINS.md](es/PLUGINS.md)

## Model

Plugins are JAR files loaded at startup; the core app does not import concrete plugin classes.
There are two kinds:

- **Core plugins** are Jylos's own (`plugins-source/`, plus Mermaid compiled into the app; the
  list is `CorePlugins`). They come with the installation, next to the app (jpackage
  `--app-content`: `Jylos.app/Contents/plugins/` on macOS, `/opt/jylos/lib/plugins/` on Linux,
  `<install>\plugins\` on Windows) and are updated with it. They can be turned on or off, not
  removed. In a new install MCP Server (it opens a local port), Publish and Auto Backup (they
  write files outside the vault) start off; the rest on.
- **Community plugins** are installed by the user in their plugins folder
  (`<appData>/plugins`, `PluginLoader.getPluginsDirectoryFile()`). A copy of a core plugin there
  is not used: the one in the installation wins.

Whether each plugin is on is kept as `plugin.enabled.<id>` in the plugin manager's preferences
(`PluginStates`); older versions only stored `plugin.disabled.<id>`, still read. Updating keeps
what each plugin had.

### Restricted mode

Community plugins are other people's code with full access to the computer, so none is loaded
until the user allows them in the plugin manager, which asks for confirmation. A new install
starts in restricted mode; an update where the user already had plugins of their own does not.

### The plugin's card (`MANIFEST.MF`)

Besides `Plugin-Class`, a plugin JAR says in its manifest:

| Attribute | Meaning |
|-----------|---------|
| `Plugin-Id` | The plugin's id, the same as `getId()` |
| `Plugin-Min-Jylos` | The earliest Jylos version it works with, e.g. `2.6.0` |

A community plugin whose `Plugin-Min-Jylos` is later than the installed Jylos is not loaded,
and the plugin manager says which version it needs. Without it, the plugin is loaded and the
log notes it. `scripts/build-plugins.sh` writes both for the core plugins.

## Installing plugins

In **Tools → Manage plugins**, with community plugins allowed: **Install plugin...** copies a
`.jar` into the user's plugins folder and loads it. Or **Open plugins folder**, copy the JAR
there and press **Reload plugins**; no restart needed.

## Removing plugins

**Remove** on a community plugin's card shuts it down, removes its UI contributions, closes its
classloader, deletes the JAR and forgets its state. Core plugins are turned off, not removed.

## Plugins Jylos no longer has

`RetiredPlugins` lists them (the AI assistant, `ai-assistant`). They are never loaded; at
startup their settings are removed, and the copies older versions of Jylos made in the user's
plugins folder (marked by `.bundled-plugins-copied`) are deleted. Those versions copied every
core plugin there on first run; Jylos no longer does, and deletes those copies too.

## Build sample plugins

From repository root:

```bash
./scripts/build-plugins.sh
```

```powershell
.\scripts\build-plugins.ps1
```

Compiles sources under `plugins-source/` with **`javac --release 21`** and writes JARs to **`jylos/plugins/`** (created if missing). JARs built for a newer Java release than the app runtime will not load (`UnsupportedClassVersionError`).

### Single-file and multi-file plugins

By default **one source file is one plugin**, compiled into its own JAR.

A plugin too large for a single file declares itself as a **bundle**: put a
`plugin.properties` descriptor in its directory and every `.java` below that directory is
compiled together into one JAR.

```properties
plugin.class=com.example.jylos.plugin.builtin.dataview.DataviewPlugin
plugin.jar=DataviewPlugin
```

`plugin.class` is required — with several classes implementing `Plugin` in one bundle,
auto-detection would pick an arbitrary one. `plugin.jar` is optional and defaults to the
directory name.

### Third-party dependencies

A bundle may need libraries the core does not provide. Declare them in a standalone
`pom.xml` inside the bundle — a real Maven POM, resolved with
`mvn -f pom.xml dependency:build-classpath` (checksum-verified downloads into the normal
local `~/.m2` cache), the same dependency-resolution mechanism the rest of the project
already uses. It is **not** part of the main reactor — `jylos/pom.xml` never references
it — so these dependencies never leak into the app's own uber-jar; they only exist for
compiling this one bundle:

```
plugins-source/com/example/jylos/plugin/builtin/mcp/
├── plugin.properties
├── pom.xml
├── McpServerPlugin.java
└── ...
```

List only the artifacts the bundle imports directly; Maven resolves the rest of the
dependency tree transitively, same as it does for `jylos/pom.xml` itself. Nothing is
vendored into the repository — every JAR is downloaded from Maven Central (or whatever
repository your `~/.m2/settings.xml` points at) at build time.

The resolved JARs are added to the bundle's compile classpath and **packed into the
plugin JAR itself**. This is deliberate: a plugin is installed and removed as a single
file — the manager's file chooser accepts one `*.jar`, and `PluginLoader.deletePluginJar`
removes one file — so dependencies that only existed on the local Maven classpath could
never travel with an installed plugin otherwise. Packing keeps a plugin a self-contained,
installable artifact and needs no change to how `PluginLoader` builds its classloader.

The build handles the parts of merging that silently break otherwise:

- **Signature files** (`*.SF`, `*.DSA`, `*.RSA`, `*.EC`) are dropped. A signed dependency's
  digests no longer match once its classes live in another archive, and the JVM would
  reject the whole plugin JAR with `Invalid signature file digest` at load time.
- **`META-INF/services/*`** entries are appended, not overwritten, so `ServiceLoader` still
  finds every provider when two dependencies register for the same service.
- **`module-info.class`** from dependencies is dropped: meaningless on the classpath, and
  two dependencies would collide on it.
- **License and notice files** (`LICENSE*`, `NOTICE*`, `*-LICENSE`, `COPYING*`, `about.html`)
  go to `META-INF/third-party/<dependency>/`, one folder per JAR. They share names, so merged
  at the root only the last one would survive, and the others' licenses, which must travel
  with their code, would be lost.

A core plugin that packs dependencies also lists them, with their versions and licenses, in
[`THIRD-PARTY-NOTICES.md`](../THIRD-PARTY-NOTICES.md), adding the text of any new license to
`licenses/`.

Two caveats worth knowing:

- **The app's own classes win.** A plugin's classloader has the app's as its parent and
  Java delegates to the parent first, so bundling a *different version* of something the
  core already ships (Gson, SnakeYAML, …) does not override it — the core's version is
  what loads. Bundle libraries the core does not already have.
- **No sharing between plugins.** Two plugins bundling the same library each carry their
  own copy, in their own classloader. That is the price of self-contained installs.

## Test plugins

```bash
./scripts/test-plugins.sh
```

Plugin sources are compiled against the app like any third-party plugin, so `mvn test` does
not see them. This script builds the plugin JARs first (`build-plugins.sh`), then compiles
`plugins-source/` together with `plugins-test/` and runs the `main()` of every `*Test`
class found there, failing on a non-zero exit.

A bundle that declares its own third-party dependencies (via `pom.xml`) is excluded from that flat compile and
tested only through its built JAR, loaded via its own `URLClassLoader` — the same
isolation `PluginLoader` gives it at runtime. Compiling such a bundle's sources flat
alongside the test would put its bundled libraries on the same classpath as everything
else, which can mask classloading bugs a real install would actually hit (see
[MCP.md](MCP.md#tests) for a concrete one this caught).

## Authoring

- Extend `AbstractPlugin` in `com.example.jylos.plugin`.
- Register stable command ids via `PluginIds` when exposing palette commands.

### Where a first-party plugin lives

`plugins-source/com/example/jylos/plugin/builtin/` holds every first-party plugin that
ships as an external JAR — one plugin, one subtree, regardless of whether it is a single
file (`WordCountPlugin.java`) or a multi-file bundle (`dataview/`). Size is not the
criterion: everything here goes through the same `PluginLoader`/`URLClassLoader` path as a
third-party plugin, and depends on `scripts/build-plugins.sh` having produced its JAR.

**Mermaid is the one deliberate exception.** It lives in
`jylos/src/main/java/com/example/jylos/plugin/mermaid/`, compiled straight into the core
app (`PluginLifecycle.registerCoreAndExternalPlugins` instantiates it directly — no JAR,
no classloader). Its renderer needs no separate build step, and diagrams are expected
everywhere, so it is compiled in rather than built from `plugins-source/`. (Packaging now
fails when the other core plugins do not build, so an installer never ships without them.) Do not move other
first-party plugins here on the same reasoning without weighing that trade-off: it opts a
plugin out of the JAR mechanism (no independent enable/disable-by-file, no
`isPluginRemovable`) in exchange for unconditional availability.

## Extension points (PluginContext)

| API | What it gives you |
|-----|-------------------|
| `registerCommand(...)` | Command-palette entries (optional shortcut) |
| `registerMenuItem(...)` / `addMenuSeparator(...)` | Entries in the dynamic plugin menu |
| `registerSidePanel(panelId, title, content, icon)` | A view of the right panel: a tab with `icon` (a Feather literal like `fth-calendar`, an emoji, or none for a generic one) and `title` as its tooltip, showing `content` with its own scroll; the view chosen last is chosen again when the plugin comes back. `setPluginPanelsVisible(false)` takes every plugin's tab out of the row (and `true` brings them back) |
| `registerPreviewEnhancer(...)` | CSS/JS injected into the Markdown preview, plus per-note HTML post-processing (below) |
| `registerToolbarButton(buttonId, tooltip, iconLiteral, action)` | A button in the main toolbar (Feather icon literal like `fth-clock`, or text); removed automatically on disable |
| `registerStatusBarItem(itemId, content)` | A node in the status bar: keep the node to update it (e.g. a `Label` you `setText` on); the same `itemId` again replaces it; removed automatically on disable (`removeStatusBarItem(itemId)` / `removeStatusBarItems()` to take it out earlier) |
| `registerEditorHook(EditorHook)` | Editor lifecycle hooks (below) |
| `registerEditorBlockRenderer(language, renderer)` | Renders a fenced block inline in the editor's Live Preview |
| `registerEditorInlineRenderer(prefix, renderer)` | Renders inline code that starts with `prefix` (such as `` `= expression` ``) in the editor's Live Preview |
| `renderMarkdown(markdown, source, darkTheme)` | The HTML the reading view draws for a piece of Markdown written in `source` (below) |
| `getNoteService().properties(note)` | Every property of a note, by key and in the order they are written: those Jylos keeps in its own fields (tags, status…) and the rest. It reads no file, and gives the same with either storage |
| `registerFileView(extension, renderer)` / `refreshFileViews()` / `unregisterFileViews()` | Draws a kind of vault file that is not a note (today, `.base`) in its own tab and where a note embeds it (below) |
| `registerNewTabAction(actionId, label, iconLiteral, action)` / `unregisterNewTabActions()` | A tile in an empty tab (a new tab, or no note open), after the app's own: such as Bases' *New base*. Feather icon literal like `fth-database`, or none; the same `actionId` again replaces it; removed automatically on disable. The tiles go in even rows (five: five across, three and two, two a row or one) |
| `registerMcpTool(name, description, inputSchema, hints, handler)` / `unregisterMcpTools()` | A tool agents can call through the MCP server, served next to its own (below, and [MCP.md](MCP.md)) |
| `registerMcpResource(uri, name, description, mimeType, content)` / `unregisterMcpResources()` | A resource agents can read through the MCP server, such as a guide to a format (`jylos://guides/bases`): the address starts with `jylos://`; the text is asked for each time it is read, on the server's thread; the same address again replaces it, one another plugin has is refused (`false`); removed automatically on disable |
| `getOpenNote()` / `insertText(text)` | The note open in the editor, and writing at its cursor (`false` when none is open for editing) |
| `registerActionHandler(action, handler)` / `actionLink(action, parameters)` | Makes an element of your output clickable, such as a checkbox or a button, in the reading view and in Live Preview (below) |
| `requestOpenNote(note)` | Ask the shell owner to open a note directly in the editor UI |
| `requestRefreshNotes()` | Ask the shell to fan out a notes refresh event |
| `publish(new NoteEvents.ExternalNoteChangesEvent(created, changed, deleted, foldersChanged, renamed))` | Tell the app which notes your plugin created, changed, moved (old id to new id) or deleted through the services. Writes made that way go through the app's own storage, so the folder watcher takes them for the app's own and nothing in the window follows them until a refresh: this event makes the explorer, lists, tags, graph and the note open in the editor follow them, as with a change made outside the app (reloaded, followed to its new name, or kept with a warning if it has unsaved edits). A run of them is shown once, when it pauses. Publish it once the write is done, and only if it succeeded. The MCP server plugin does it for every tool that writes |
| `subscribe(...)` / `publish(...)` | Typed `EventBus` access; subscriptions are cancelled automatically on disable |
| `showInfo(title, header, content)` / `showError(title, message)` | A themed, read-only info/error `Alert` — the content renders as plain text, not selectable |
| `showCopyableInfo(title, header, content)` | Same as `showInfo`, but the content is a real, selectable/copyable text area (plus a "Copy" button) — use this instead of `showInfo` for anything meant to be pasted elsewhere (a template snippet, a URL) |
| `applyTheme(DialogPane \| Dialog<?> \| Scene)` | Applies the app's current theme to a dialog/window **you** build yourself. A plugin that needs more than `showInfo`/`showCopyableInfo`/`showError` offer (a custom form, its own `Alert` subtype, a borderless `Stage`) still needs this — it is what those three helpers call internally, and the only supported way to theme custom plugin UI. Reaching for `com.example.jylos.ui.UiDialogs` directly instead is refused at load time (see [Classloader boundary](#classloader-boundary) below) — it is an internal class, not part of this API, and every built-in plugin that used to do exactly that has since been migrated to `applyTheme` |
| `showThemed(Dialog<T>)` | `applyTheme(dialog)` followed by `dialog.showAndWait()`, for the common case where nothing else needs to happen in between |
| `runWithProgress(title, header, Task<T>, onSuccess, onFailure)` | Runs a `Task` on a background thread behind a themed, indeterminate-turned-determinate progress dialog — the ceremony a plugin doing real I/O (exporting a vault, a backup) needs: build the dialog, bind the progress bar, start a daemon thread, close the dialog, then hand off to `onSuccess`/`onFailure` (each already deferred past the nested-modal-goes-blank JavaFX quirk, so it is safe to open another dialog from either). See `PublishPlugin` for a real example |
| `getPluginPreferences()` | This plugin's own, namespaced `java.util.prefs.Preferences` node — for settings that must survive a restart (an API key, a "last folder used"). Use this instead of `Preferences.userNodeForPackage(YourOwnClass.class)`: the node returned here is keyed by your plugin id under the host's own preferences subtree, guaranteed not to collide with another plugin's (or, worse, with the host's own bookkeeping keys for enabling/disabling plugins) |

### Preview enhancers

`PreviewEnhancer` has three default methods:

- `String getHeadInjections()` / `String getBodyInjections()` — static assets (CSS, JS)
  added to every preview document.
- `String transformHtml(PreviewContext context, String html)` — post-processes the
  **rendered note body**, and unlike the injection hooks it knows *which* note is being
  rendered (`context.note()`, `context.darkTheme()`). This is what lets a plugin replace
  content per note — for example turning a fenced <code>```dataview</code> block into a
  generated table.

Rules: transforms chain in registration order (each sees the previous output), run on the
preview's background render thread (not the FX thread), and a transform that throws or
returns `null` leaves the HTML untouched rather than blanking the note. They run *before*
the pipeline decides whether to ship syntax-highlighting assets, so a plugin that removes
the note's only code block does not leave highlight.js behind. Example: `DataviewPlugin`
(see [DATAVIEW.md](DATAVIEW.md)).

The preview runs under a nonce-based Content-Security-Policy. Every `<script>` tag in
`getHeadInjections()` / `getBodyInjections()` gets the page's nonce automatically, so
injected scripts keep working; what does **not** run is script that lacks the nonce: inline
event handlers (`onclick="…"`, `onload="…"`) and any `<script>` produced by
`transformHtml`, whose output is treated like note content. Attach behaviour with
`addEventListener` from an injected script instead. The page also cannot open network
connections (`connect-src 'none'`), frames or forms.

### Editor block renderers

`registerEditorBlockRenderer(String language, EditorBlockRenderer renderer)` displays a
fenced <code>```language</code> block as generated HTML **inside the editor**, reverting to
its source while the cursor is in it. Together with a `PreviewEnhancer`, a plugin can make
the same block render identically in reading mode and while editing.

Results are **pushed, not pulled**: the host extracts claimed blocks, calls the renderer on
a background thread and hands the finished markup to the editor as a lookup table. JavaScript
in a `WebView` runs on the JavaFX Application Thread, so letting the editor call back into
Java while building decorations would put plugin work — and any I/O it does — on the UI
thread during scrolling. Renders are coalesced while typing and recomputed when the note or
any other note changes, since a block may summarise the whole vault.

The returned HTML is inserted as-is, so a renderer must escape anything derived from note
content. Returning `null` leaves the block showing its source. Renderers are removed
automatically when the plugin is disabled.

A renderer whose markup depends on the theme overrides
`render(note, source, darkTheme)`; the two-argument `render` is what the others implement.

`registerEditorInlineRenderer(String prefix, EditorInlineRenderer renderer)` does the same
for inline code: `` `= this.file.name` `` (prefix `=`) shows the returned HTML while the
cursor is elsewhere on the line, and its code while the cursor is in it. The renderer gets
the code between the backticks, trimmed and with its prefix; it is removed with the plugin's
block renderers.

### Actions in your output

`registerActionHandler(String action, PluginActionHandler handler)` registers what runs when
the reader clicks an element of your output marked with
`data-jylos-action="<link>"`, where the link comes from
`actionLink(action, Map.of("key", "value"))` (`jylos://plugin/<your id>/<action>?…`, escaped as
an HTML attribute). It works in the reading view and in the editor's Live Preview, where such
a click does not put the cursor into the block.

The handler runs on the JavaFX thread with the link's parameters, and is removed with your
block renderers. The click keeps its own effect, so a checkbox still ticks. Dataview's task
checkboxes work this way.

A block whose controls work on their own, with no handler (radio buttons and labels that
switch what shows, as Dataview's calendar does in plain HTML and CSS), marks its outer
element `data-jylos-interactive`. In Live Preview, a click on a label, input or button inside
it is then left to it, and the cursor does not go into the block.

To change a note from a handler, save it through `getNoteService()` and then publish
`NoteEvents.ExternalNoteChangesEvent`, as for any change made outside the editor. A note open
with unsaved edits is then kept with a warning, not overwritten. To know which notes another
plugin or a client changed, read the event's `getCreated()`, `getChanged()`, `getDeleted()`
and `getRenamed()`.

### Drawing Markdown (`renderMarkdown`)

`renderMarkdown(String markdown, Note source, boolean darkTheme)` returns the body HTML the
reading view draws for `markdown` written in the note `source`:
- formatting and `#tags`;
- links to the vault's notes, resolved from `source`;
- embedded notes and images found from it, inlined so the HTML works anywhere (the reading
  view, the editor's Live Preview).

Use it for Markdown inside your own output, such as a table cell or a card, so it looks like
the page around it. Dataview draws embeds and images in its results with it.

What other plugins add to the reading view (query blocks, diagrams) is not run on the result,
so a result can never contain itself. Embedded notes go a few levels deep, and an embed that
leads back to a note already shown becomes a short notice.

Raw HTML in the Markdown passes through, as in the reading view, whose
Content-Security-Policy keeps script from running. Escape `<` in text that must stay text
before handing it over. `darkTheme` sets the colour of emoji.

### File views (`registerFileView`)

`registerFileView(String extension, FileViewRenderer renderer)` makes the plugin draw the vault's
files with that extension. It only applies to the kinds of file the vault lists: today, besides
notes, images, PDFs and canvases, bases (`base`). The renderer gets a `FileViewRequest`:

| Field | What it is |
| --- | --- |
| `file()` | The file as the link names it; in its own tab, its path from the root |
| `content()` | Its text, as saved |
| `subpath()` | What follows `#` in the embed (`![[Books.base#View]]`), or `null` |
| `source()` | The note showing it: the one embedding it, or the file itself in its own tab |
| `darkTheme()` | Whether the page is dark |

It returns the HTML to show, or `null` for a notice that it could not be drawn. It is used:
- in the file's own tab, over its text; a header button switches between the view and the text,
  which is edited and saved as a note is;
- where a note embeds it, in the reading view, in Live Preview and in what `renderMarkdown`
  draws.

It is called off the JavaFX thread, each time the file is drawn again. The HTML goes in as it
is, with no styles of the plugin around it: include its `<style>` and escape what comes from the
vault. Script does not run; controls without script (radio buttons and CSS) work, and
`actionLink` reaches the plugin. If it throws, a notice with the message is shown and the rest of
the page stays. A file drawn inside another stops at two levels.

`refreshFileViews()` draws again the files open in their tabs when something of the plugin's that
is not the vault changes (the view chosen, say); changes to the vault already redraw them. The
views go when the plugin is turned off.

### MCP tools (`registerMcpTool`)

`registerMcpTool(String name, String description, Map<String, Object> inputSchema,
McpToolHints hints, McpToolHandler handler)` offers agents a tool that the MCP server plugin, when
it is on, lists and serves next to its own; Bases' `query_base` and `create_base` are served this
way. The plugins do not see each other's code: the registry is in the app.

- **Name:** lower case letters, digits and `_`, starting with a letter, at most 64. The same
  name again replaces the tool; a name another plugin has is refused (`false`), and a name of
  one of the server's own tools is not served.
- **Arguments:** `inputSchema` is a JSON Schema object (`{"type": "object", "properties": …}`);
  the handler gets them as a `Map` (numbers as `Number`, lists as `List`, objects as `Map`).
- **Hints:** `McpToolHints.READS` for a tool that only reads, `McpToolHints.writes(destructive,
  idempotent)` for one that writes: `destructive` when it removes or overwrites what was there,
  `idempotent` when calling it again with the same arguments changes nothing more. The client
  is told them before a call (a client can ask the user before a destructive one). No hints are
  taken as a tool that may remove content.
- **Result:** an `McpToolResult`: `of(text)`, `of(text, data)` (the same as an object the agent
  reads field by field) or `error(message)`. An exception the handler throws reaches the agent
  as an error with its message.

What the server's own tools do for themselves, a plugin's tool has to do:

- **Private notes:** never return, search or change one (`Note.isPrivate()`), even while it is
  unlocked in the app.
- **The vault:** never read or write outside it. A path an agent gives can be absolute or climb
  out with `..`: refuse it before using it.
- **Tell the app what changed:** publish a `NoteEvents.ExternalNoteChangesEvent` with what was
  created, changed or deleted, once it is done and only if it was; the app then updates the
  explorer, the lists and the open note as for a change made outside it, and shows a run of
  them once (`VaultWatchSupport` batches them, whoever publishes them).
- **Threads:** the handler runs on the server's thread, not the JavaFX Application Thread: it
  must not touch the interface, and what it shares with the rest of the plugin has to be safe
  to use from two threads.
- **Turned off:** the tools go when the plugin is turned off; `unregisterMcpTools()` takes them
  out earlier.

### Theme colours

The editor and the reading view both give the theme's colours as CSS variables, so a plugin's
HTML can follow the light, dark or external theme with one stylesheet:

| Variable | Colour |
|----------|--------|
| `--jylos-accent` | Links and what can be clicked |
| `--jylos-muted` | Secondary text |
| `--jylos-border` | Borders and dividers |
| `--jylos-panel` | Headers and raised surfaces (table headers, cards) |

Give a fallback, as in `var(--jylos-border, #c6c9ce)`. The colours of the built-in themes are in
[BRAND.md](BRAND.md). Example: `DataviewRenderer.styles`.

### Editor hooks

`EditorHook` has three default methods — override what you need:

- `String onBeforeTextInsert(Note note, String text)` — fires for **programmatic
  snippet insertions** (link/image dialogs, `[[` autocompletion and the to-do
  template), *not* per keystroke or paste. Return the transformed snippet;
  `null` keeps the original value.
- `String onBeforeSave(Note note, String content)` — transform the content right
  before it is persisted (the editor view is kept in sync).
- `void onAfterSave(Note note, String content)` — observation after a successful save.

Rules: hooks chain in registration order (each receives the previous output), run on
the JavaFX Application Thread (keep them fast), a throwing hook is logged and
skipped, and all of a plugin's hooks are removed when it is disabled. Example: see
`WordCountPlugin` (toolbar button) in `plugins-source/`.

`requestOpenNote(Note)` is intentionally **not** an ad-hoc UI event path anymore: it
delegates to a typed callback owned by `MainController`, keeping plugin note-open
requests explicit while preserving the public plugin API.

## Lifecycle

1. Discover JARs in plugin directories.
2. Load with a dedicated, boundary-enforcing `URLClassLoader` per plugin
   (below), then check `Plugin.getHostApiVersion()` against what this build
   supports — an incompatible plugin is rejected with a message naming the
   mismatch, not a generic failure.
3. Register metadata, menu entries, preview enhancers, side panels; initialize enabled plugins.
4. Disable: unregister UI hooks, commands and event subscriptions; shut down classloaders on app exit.

### Classloader boundary

Each plugin gets its own `PluginClassLoader` (a `URLClassLoader`), so plugin
dependency JARs don't collide with each other — but unlike a plain
`URLClassLoader`, a request for a `com.example.jylos.*` class outside
[`PluginApiSurface`](https://github.com/RGiskard7/jylos/blob/develop/jylos/src/main/java/com/example/jylos/plugin/PluginApiSurface.java)
never reaches the app's own classloader (its parent) at all, even though that
parent could resolve it — it fails immediately with a `ClassNotFoundException`
naming the exact class and pointing back at this table, instead of loading and
breaking in some later release once that internal class moves or changes
shape. `PluginApiSurface` is the single source of truth for the allowed list:
the same one `PluginClassLoader` enforces at load time is what
`PluginContractGuardTest` scans every built-in plugin's source against at
build time, so the two cannot silently drift apart.

This is a compiler/loader-enforced **contract boundary**, not a security
**sandbox** — the distinction still matters, and is still honest to draw: a
plugin is not confined to a restricted set of *operations* (file I/O, network,
reflection into the JDK itself, …), only to a restricted set of *app-internal
classes* it may reach by name. Once loaded, a plugin still runs with the full
privileges of the JVM process — nothing here stops a determined plugin from
reaching an unlisted class via more exotic reflection than a plain
`Class.forName`. What this buys is honest, not absolute: an ordinary plugin
(built-in or third-party, written against the documented API) fails fast and
clearly the moment it drifts outside that API, rather than silently working
today and breaking without warning on some future internal refactor.

**Considered and rejected: a checksum sidecar per JAR** (recording a hash at
install time, refusing to load a JAR whose bytes later changed). Dropped
after actually building and testing it: this plugin system's own first,
literal capability is *"add or remove a plugin by placing or deleting a JAR
file"* — a developer (or a user testing their own build) routinely recompiles
and drops in an updated JAR at the same filename, which is exactly indistinguishable,
byte-checksum-wise, from tampering. A hash recorded once has no way to tell
those apart, and there is no signature or trust model here to fall back on
that would (see the classloader boundary above for what integrity guarantee
*is* worth keeping instead — narrowing *what a plugin can reach*, which does
not conflict with rebuilding one).

Teardown does not depend on the plugin cooperating. `PluginManager` calls the plugin's
`shutdown()`, then removes every contribution it registered — menu entries, side panels,
preview enhancers, editor hooks, toolbar buttons, block renderers, commands and event
subscriptions — even if that `shutdown()` threw. Cancelling your own subscriptions in
`shutdown()` is still good practice and costs nothing (`cancel()` is idempotent), but a
plugin that fails halfway through teardown no longer leaves live handlers behind — which
also kept its classloader from ever being collected.

## Notes

- A failing or incompatible JAR should log a warning and be skipped — it must not prevent other plugins or app startup (`PluginLoader` catches `Throwable` on load). A plugin declaring `Plugin.getHostApiVersion()` (default `"1"`) that doesn't match the host's supported version is rejected the same way, with a message naming the mismatch instead of a generic failure.
- Plugins disabled in the manager are persisted as disabled and are not initialized on the next startup; this prevents disabled plugins from registering UI contributions before the manager applies their state.
- Shut down plugins and close classloaders on exit to avoid leaks.
- Re-enable after disable re-runs initialization (see plugin manager UI).
