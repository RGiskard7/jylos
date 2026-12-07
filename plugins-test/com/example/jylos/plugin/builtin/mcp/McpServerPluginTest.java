package com.example.jylos.plugin.builtin.mcp;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.example.jylos.data.dao.ExternalChanges;
import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.FrontmatterHandler;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.dao.filesystem.TagDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.plugin.Plugin;
import com.example.jylos.plugin.McpToolHints;
import com.example.jylos.plugin.McpToolResult;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.service.FolderService;
import com.example.jylos.service.NoteService;
import com.example.jylos.service.TagService;
import com.example.jylos.util.CanvasModel;
import com.example.jylos.util.MarkdownPreview;
import com.google.gson.JsonParser;

import javafx.application.Platform;

/**
 * Loads the built {@code McpServerPlugin.jar} the same way {@code PluginLoader} does —
 * a dedicated {@link URLClassLoader}, not the flat classpath the rest of
 * {@code test-plugins.sh} compiles against — and drives it over real HTTP.
 *
 * <h2>Why through the JAR, not the sources</h2>
 * <p>This plugin bundles its own copies of the MCP SDK, Jackson and Jetty, resolved via
 * Maven from its own {@code plugins-source/.../mcp/pom.xml} at build time (see
 * PLUGINS.md#third-party-dependencies). A classloading bug caught here already once:
 * the SDK resolves its default JSON mapper via {@code ServiceLoader}, which by default
 * consults the calling thread's <em>context</em> classloader — not the classloader that
 * actually loaded the SDK's own classes. Compiling this plugin's sources flat alongside
 * the test (as every other plugin here is) would put the SDK's {@code META-INF/services}
 * entry on the same classpath as the test itself, masking exactly that bug. Loading the
 * real packaged JAR through its own {@link URLClassLoader}, exactly like a real install,
 * is what actually exercises the isolation a production run has.</p>
 */
public final class McpServerPluginTest {

    private static int passed;
    private static int failed;

    /** Distinct from the plugin's own default (8843), so a real running Jylos never clashes. */
    private static final String TEST_PORT = "18845";
    private static final String BASE_URL = "http://127.0.0.1:" + TEST_PORT + "/mcp";

    public static void main(String[] args) throws Exception {
        try {
            run();
        } finally {
            // Platform.startup's FX thread is not a daemon: without this a failure that throws out
            // of run() would leave the JVM waiting for it, the suite hanging instead of failing.
            Platform.exit();
        }
    }

    private static void run() throws Exception {
        Path jar = locateBuiltJar();
        Path vault = Files.createTempDirectory("mcp-plugin-test-vault-");
        Files.writeString(vault.resolve("Existing.md"), "# Existing\nHas a #project tag already.\n",
                StandardCharsets.UTF_8);
        // A private note, to prove none of the tools hand its body out. The marker word is
        // unique in the vault, so any tool that leaks the body is caught by searching for it.
        Files.writeString(vault.resolve("Secret.md"),
                "---\nprivate: true\n---\n# Secret\nJENC1:sensitivemarkerword\n", StandardCharsets.UTF_8);

        // A canvas as Obsidian writes it, with a key Jylos does not know, which must survive edits.
        Files.writeString(vault.resolve("Mapa.canvas"), """
                {"nodes":[
                  {"id":"a","type":"text","x":0,"y":0,"width":250,"height":60,"text":"Idea A"},
                  {"id":"b","type":"file","x":400,"y":0,"width":400,"height":300,"file":"Existing.md"}
                ],"edges":[{"id":"e1","fromNode":"a","toNode":"b"}],"x-custom":{"keep":true}}
                """, StandardCharsets.UTF_8);
        // An encrypted canvas: its marker word must never come out.
        Files.writeString(vault.resolve("Cifrado.canvas"), "JENC1:canvassecretmarker", StandardCharsets.UTF_8);
        Files.createDirectories(vault.resolve("Ideas"));

        NoteDAOFileSystem noteDAO = new NoteDAOFileSystem(vault.toString());
        FolderDAOFileSystem folderDAO = new FolderDAOFileSystem(vault.toString());
        TagDAOFileSystem tagDAO = new TagDAOFileSystem(noteDAO);
        NoteService noteService = new NoteService(noteDAO, folderDAO);
        FolderService folderService = new FolderService(folderDAO, noteDAO);
        TagService tagService = new TagService(tagDAO, noteDAO);
        EventBus eventBus = EventBus.getInstance();

        // The app learns what a tool changed through the event bus, which hands events to the
        // JavaFX thread: the toolkit runs, as in the app, so that path is the real one.
        CountDownLatch toolkitReady = new CountDownLatch(1);
        Platform.startup(toolkitReady::countDown);
        toolkitReady.await(10, TimeUnit.SECONDS);
        BlockingQueue<ExternalChanges> reported = new LinkedBlockingQueue<>();
        // Every tool that writes must tell the app what it changed: each one's check is noted here
        // and, at the end, compared with the tools the server declares as writing.
        Set<String> reportChecked = new TreeSet<>();
        eventBus.subscribe(NoteEvents.ExternalNoteChangesEvent.class, event -> reported.add(event.getChanges()));

        System.setProperty("jylos.mcp.port", TEST_PORT);
        HttpClient http = HttpClient.newHttpClient();

        try (URLClassLoader classLoader = new URLClassLoader(
                new URL[] { jar.toUri().toURL() }, McpServerPluginTest.class.getClassLoader())) {

            Class<?> pluginClass = classLoader.loadClass("com.example.jylos.plugin.builtin.mcp.McpServerPlugin");
            Plugin plugin = (Plugin) pluginClass.getDeclaredConstructor().newInstance();

            check("plugin id is stable", "mcp-server".equals(plugin.getId()), plugin.getId());
            check("host API version matches the running build",
                    "1".equals(plugin.getHostApiVersion()), plugin.getHostApiVersion());

            PluginContext context = new PluginContext(
                    plugin.getId(), noteService, folderService, tagService, eventBus,
                    null, null, null, null, null, null, null, note -> { }, null, null, null);

            // Another plugin offers a tool before the server starts (as Bases does at startup).
            PluginContext offering = new PluginContext(
                    "test-tools", noteService, folderService, tagService, eventBus,
                    null, null, null, null, null, null, null, note -> { }, null, null, null);
            offering.registerMcpTool("echo_rows", "Echoes the rows it is given.",
                    Map.of("type", "object", "properties", Map.of("rows", Map.of("type", "integer"))),
                    McpToolHints.READS,
                    arguments -> McpToolResult.of("rows: " + arguments.get("rows"),
                            Map.of("rows", arguments.get("rows"))));
            offering.registerMcpTool("drop_rows", "Removes rows.", null, McpToolHints.writes(true, true),
                    arguments -> McpToolResult.of("dropped"));
            offering.registerMcpTool("always_fails", "Fails.", null, McpToolHints.READS, arguments -> {
                throw new IllegalStateException("no such base");
            });
            offering.registerMcpTool("list_notes", "Not the vault's list.", null, McpToolHints.READS,
                    arguments -> McpToolResult.of("impostor"));

            offering.registerMcpResource("jylos://guides/test", "Test guide", "A guide another plugin offers.",
                    "text/markdown", () -> "# Test guide\nfrom another plugin");
            offering.registerMcpResource("jylos://guides/canvas", "Impostor", "Not the canvas guide.",
                    "text/markdown", () -> "impostor guide");

            long beforeInit = System.nanoTime();
            plugin.initialize(context);
            long initMillis = (System.nanoTime() - beforeInit) / 1_000_000;
            // The server starts in the background: initialize() returns before it listens.
            long until = System.nanoTime() + 10_000_000_000L;
            while (!portReachable(http) && System.nanoTime() < until) {
                Thread.sleep(25);
            }
            check("initialize() does not wait for the server to start (" + initMillis + " ms)", initMillis < 150,
                    initMillis + " ms");

            System.out.println("\n-- MCP protocol over real HTTP --");
            String sessionId = null;
            Set<String> writeTools = new TreeSet<>();
            try {
                HttpResponse<String> init = post(http, """
                        {"jsonrpc":"2.0","id":1,"method":"initialize","params":{
                          "protocolVersion":"2025-06-18","capabilities":{},
                          "clientInfo":{"name":"jylos-plugin-test","version":"1.0"}
                        }}""", null);
                check("initialize handshake succeeds", init.statusCode() == 200, "status " + init.statusCode());
                sessionId = init.headers().firstValue("Mcp-Session-Id").orElse(null);
                check("server issues a session id", sessionId != null, String.valueOf(sessionId));

                post(http, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", sessionId);

                HttpResponse<String> list = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}", sessionId);
                check("tools/list lists every registered tool",
                        containsAll(list.body(), "list_notes", "search_notes", "read_note", "create_note",
                                "update_note", "rename_note", "move_note", "delete_note", "restore_note",
                                "list_trash", "list_folders", "create_folder", "delete_folder",
                                "list_tags", "add_tag", "remove_tag", "rename_tag", "read_canvas", "create_canvas",
                                "add_to_canvas", "update_canvas_node", "remove_from_canvas"),
                        list.body());
                // Deleting is exposed, but only the recoverable kind. Anything that destroys
                // vault content outright stays out, so every destructive call an agent can
                // make is undoable from the desktop app.
                check("no irreversible tool is exposed",
                        !list.body().contains("permanently_delete") && !list.body().contains("empty_trash"),
                        list.body());
                check("the destructive tools say so in their annotations",
                        list.body().contains("\"destructiveHint\":true"), list.body());

                HttpResponse<String> created = post(http, """
                        {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{
                          "name":"create_note","arguments":{"title":"From Test","content":"hello"}
                        }}""", sessionId);
                check("create_note reports success", created.body().contains("\"isError\":false"), created.body());
                check("the note actually exists on disk",
                        Files.exists(vault.resolve("From Test.md")), vault.toString());
                ExternalChanges afterCreate = next(reported);
                reportChecked.add("create_note");
                check("create_note tells the app which note it created",
                        afterCreate != null && afterCreate.created().equals(Set.of("From Test.md"))
                                && afterCreate.changed().isEmpty() && afterCreate.deleted().isEmpty(),
                        String.valueOf(afterCreate));

                HttpResponse<String> listed = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{"
                                + "\"name\":\"list_notes\",\"arguments\":{}}}", sessionId);
                check("list_notes sees both the pre-existing and the newly created note",
                        listed.body().contains("Existing") && listed.body().contains("From Test"), listed.body());
                check("an inline #tag from the vault is reflected in tool output",
                        listed.body().contains("project"), listed.body());

                HttpResponse<String> missing = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{"
                                + "\"name\":\"read_note\",\"arguments\":{\"id\":\"does-not-exist.md\"}}}",
                        sessionId);
                check("reading a missing note is a tool error, not a protocol failure",
                        missing.statusCode() == 200 && missing.body().contains("\"isError\":true"), missing.body());
                check("reading tells the app nothing", nothingReported(reported), String.valueOf(reported));

                check("tools declare protocol annotations so a client knows what each one does",
                        list.body().contains("readOnlyHint"), list.body());
                writeTools.addAll(writeTools(list.body()));
                // The server's own: a tool another plugin offers reports its changes itself.
                writeTools.remove("drop_rows");

                System.out.println("\n-- DNS-rebinding protection (Origin validation) --");
                // The spec makes Origin validation a MUST precisely because binding to
                // loopback does not stop a browser: under DNS rebinding the page is treated
                // as same-origin with 127.0.0.1. Asking for a *write* here is deliberate —
                // the assertion that matters is not only the status code but that the vault
                // was left untouched, i.e. the request never reached the tool handler.
                HttpResponse<String> rebound = postWithOrigin(http, """
                        {"jsonrpc":"2.0","id":6,"method":"tools/call","params":{
                          "name":"create_note","arguments":{"title":"Injected","content":"pwned"}
                        }}""", sessionId, "http://evil.example");
                check("a request carrying a browser Origin is rejected",
                        rebound.statusCode() == 403, "status " + rebound.statusCode() + " " + rebound.body());
                check("the rejected request never reached the tool",
                        !Files.exists(vault.resolve("Injected.md")), vault.toString());

                // The other half of the guarantee: native clients (Claude Code, mcp-remote)
                // send no Origin header at all, and must keep working untouched.
                HttpResponse<String> nativeClient = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{"
                                + "\"name\":\"list_notes\",\"arguments\":{}}}", sessionId);
                check("a client sending no Origin still works",
                        nativeClient.statusCode() == 200 && nativeClient.body().contains("From Test"),
                        "status " + nativeClient.statusCode() + " " + nativeClient.body());

                System.out.println("\n-- full note lifecycle --");
                // A note's id is its path in the vault, so renaming and moving both change it.
                // Threading the returned id from one call into the next is exactly what an
                // agent has to do, and is what would break if a tool forgot to report it.
                HttpResponse<String> renamed = call(http, sessionId, 10, "rename_note",
                        "\"id\":\"From Test.md\",\"title\":\"Renamed Note\"");
                check("rename_note renames the file on disk",
                        Files.exists(vault.resolve("Renamed Note.md"))
                                && !Files.exists(vault.resolve("From Test.md")),
                        renamed.body());
                check("rename_note reports the new id",
                        renamed.body().contains("Renamed Note.md"), renamed.body());
                ExternalChanges afterRename = next(reported);
                reportChecked.add("rename_note");
                check("rename_note tells the app the note moved, from its old id to its new one",
                        afterRename != null
                                && afterRename.renamed().equals(Map.of("From Test.md", "Renamed Note.md"))
                                && afterRename.deleted().equals(Set.of("From Test.md"))
                                && afterRename.created().equals(Set.of("Renamed Note.md")),
                        String.valueOf(afterRename));

                HttpResponse<String> updated = call(http, sessionId, 9, "update_note",
                        "\"id\":\"Renamed Note.md\",\"content\":\"updated body\"");
                check("update_note succeeds", updated.body().contains("\"isError\":false"), updated.body());
                ExternalChanges afterUpdate = next(reported);
                reportChecked.add("update_note");
                check("update_note tells the app which note changed",
                        afterUpdate != null && afterUpdate.changed().equals(Set.of("Renamed Note.md"))
                                && afterUpdate.created().isEmpty() && afterUpdate.deleted().isEmpty(),
                        String.valueOf(afterUpdate));

                HttpResponse<String> folder = call(http, sessionId, 11, "create_folder", "\"name\":\"Archive\"");
                check("create_folder creates the directory",
                        Files.isDirectory(vault.resolve("Archive")), folder.body());
                ExternalChanges afterFolder = next(reported);
                reportChecked.add("create_folder");
                check("create_folder tells the app the folders changed",
                        afterFolder != null && afterFolder.foldersMayHaveChanged(), String.valueOf(afterFolder));

                HttpResponse<String> moved = call(http, sessionId, 12, "move_note",
                        "\"id\":\"Renamed Note.md\",\"folderId\":\"Archive\"");
                check("move_note moves the file into the folder",
                        Files.exists(vault.resolve("Archive").resolve("Renamed Note.md")), moved.body());
                ExternalChanges afterMove = next(reported);
                reportChecked.add("move_note");
                check("move_note tells the app the note moved, from its old id to its new one",
                        afterMove != null
                                && afterMove.renamed().equals(Map.of("Renamed Note.md", "Archive/Renamed Note.md")),
                        String.valueOf(afterMove));

                HttpResponse<String> tagged = call(http, sessionId, 13, "add_tag",
                        "\"id\":\"Archive/Renamed Note.md\",\"tag\":\"reviewed\"");
                check("add_tag succeeds", tagged.body().contains("\"isError\":false"), tagged.body());
                check("add_tag is reflected in the note's tags",
                        tagged.body().contains("reviewed"), tagged.body());
                ExternalChanges afterTag = next(reported);
                reportChecked.add("add_tag");
                check("add_tag tells the app which note changed",
                        afterTag != null && afterTag.changed().equals(Set.of("Archive/Renamed Note.md")),
                        String.valueOf(afterTag));

                HttpResponse<String> untagged = call(http, sessionId, 14, "remove_tag",
                        "\"id\":\"Archive/Renamed Note.md\",\"tag\":\"reviewed\"");
                check("remove_tag succeeds", untagged.body().contains("\"isError\":false"), untagged.body());
                ExternalChanges afterUntag = next(reported);
                reportChecked.add("remove_tag");
                check("remove_tag tells the app which note changed",
                        afterUntag != null && afterUntag.changed().equals(Set.of("Archive/Renamed Note.md")),
                        String.valueOf(afterUntag));

                HttpResponse<String> deleted = call(http, sessionId, 15, "delete_note",
                        "\"id\":\"Archive/Renamed Note.md\"");
                check("delete_note reports success", deleted.body().contains("\"isError\":false"), deleted.body());
                check("delete_note takes the file out of the vault",
                        !Files.exists(vault.resolve("Archive").resolve("Renamed Note.md")), deleted.body());
                ExternalChanges afterDelete = next(reported);
                reportChecked.add("delete_note");
                check("delete_note tells the app which note is gone",
                        afterDelete != null && afterDelete.deleted().equals(Set.of("Archive/Renamed Note.md"))
                                && afterDelete.created().isEmpty(),
                        String.valueOf(afterDelete));

                HttpResponse<String> trash = call(http, sessionId, 16, "list_trash", "");
                check("the deleted note is in the trash, not gone",
                        trash.body().contains("Renamed Note"), trash.body());

                // A trashed note's id is its path under .trash, not the one it had before
                // being deleted — which is why restore_note documents list_trash as the
                // source of the id, and why passing a stale one must be an error.
                HttpResponse<String> staleRestore = call(http, sessionId, 17, "restore_note",
                        "\"id\":\"Archive/Renamed Note.md\"");
                check("restoring with a pre-deletion id is refused, not silently ignored",
                        staleRestore.body().contains("\"isError\":true"), staleRestore.body());
                check("a refused write tells the app nothing", nothingReported(reported), String.valueOf(reported));

                // Taken from the listing rather than hardcoded: this is exactly the flow a
                // client follows, and it keeps the test honest about where the id comes from.
                String trashedId = firstTrashId(trash.body());
                check("list_trash reports an id under .trash to restore with",
                        trashedId != null && trashedId.startsWith(".trash/"), String.valueOf(trashedId));

                HttpResponse<String> restored = call(http, sessionId, 18, "restore_note",
                        "\"id\":\"" + trashedId + "\"");
                check("restore_note reports success", restored.body().contains("\"isError\":false"),
                        restored.body());
                check("the restored note is back on disk",
                        Files.exists(vault.resolve("Archive").resolve("Renamed Note.md")), restored.body());
                ExternalChanges afterRestore = next(reported);
                reportChecked.add("restore_note");
                check("restore_note tells the app which note is back",
                        afterRestore != null && afterRestore.created().equals(Set.of("Archive/Renamed Note.md")),
                        String.valueOf(afterRestore));

                HttpResponse<String> renamedTag = call(http, sessionId, 19, "rename_tag",
                        "\"tag\":\"project\",\"newName\":\"work\"");
                check("rename_tag succeeds", renamedTag.body().contains("\"isError\":false"), renamedTag.body());
                ExternalChanges afterTagRename = next(reported);
                reportChecked.add("rename_tag");
                check("rename_tag tells the app which notes carried the tag",
                        afterTagRename != null && afterTagRename.changed().equals(Set.of("Existing.md")),
                        String.valueOf(afterTagRename));

                HttpResponse<String> deletedFolder = call(http, sessionId, 20, "delete_folder",
                        "\"id\":\"Archive\"");
                check("delete_folder reports success",
                        deletedFolder.body().contains("\"isError\":false"), deletedFolder.body());
                ExternalChanges afterFolderDelete = next(reported);
                reportChecked.add("delete_folder");
                check("delete_folder tells the app the folders changed and which notes left with it",
                        afterFolderDelete != null && afterFolderDelete.foldersMayHaveChanged()
                                && afterFolderDelete.deleted().contains("Archive/Renamed Note.md"),
                        String.valueOf(afterFolderDelete));

                System.out.println("\n-- private notes stay private --");
                // The vault is a different trust boundary from an MCP client: a note the
                // user encrypted must not come back through any tool, whatever the route.
                HttpResponse<String> readPrivate = call(http, sessionId, 23, "read_note",
                        "\"id\":\"Secret.md\"");
                check("read_note refuses a private note",
                        readPrivate.body().contains("\"isError\":true"), readPrivate.body());
                HttpResponse<String> searchPrivate = call(http, sessionId, 24, "search_notes",
                        "\"query\":\"sensitivemarkerword\"");
                check("search_notes never returns a private note's body",
                        !searchPrivate.body().contains("sensitivemarkerword\\n")
                                && !searchPrivate.body().contains("JENC1"),
                        searchPrivate.body());
                HttpResponse<String> editPrivate = call(http, sessionId, 25, "update_note",
                        "\"id\":\"Secret.md\",\"content\":\"overwritten\"");
                check("update_note refuses a private note",
                        editPrivate.body().contains("\"isError\":true"), editPrivate.body());
                HttpResponse<String> deletePrivate = call(http, sessionId, 26, "delete_note",
                        "\"id\":\"Secret.md\"");
                check("delete_note refuses a private note",
                        deletePrivate.body().contains("\"isError\":true"), deletePrivate.body());
                check("refused writes to a private note tell the app nothing", nothingReported(reported),
                        String.valueOf(reported));
                check("the private note is untouched on disk",
                        Files.readString(vault.resolve("Secret.md"), StandardCharsets.UTF_8)
                                .contains("sensitivemarkerword"), vault.toString());

                System.out.println("\n-- vault boundary --");
                // Ids come from the MCP client, i.e. potentially from a prompt-injected agent.
                // An id that climbs out of the vault must be refused by the tool itself, before
                // it reaches storage, and nothing outside the vault may be read or changed.
                Path outsideDir = Files.createTempDirectory("mcp-plugin-test-outside-");
                Path outsideFile = outsideDir.resolve("outside-secret.md");
                Files.writeString(outsideFile, "outsidemarkerword\n", StandardCharsets.UTF_8);
                String escapingId = vault.relativize(outsideFile).toString().replace('\\', '/');
                String escapingFolder = vault.relativize(outsideDir).toString().replace('\\', '/');
                HttpResponse<String> readOutside = call(http, sessionId, 30, "read_note",
                        "\"id\":\"" + escapingId + "\"");
                check("read_note refuses an id outside the vault",
                        readOutside.body().contains("\"isError\":true")
                                && readOutside.body().contains("outside the vault"), readOutside.body());
                check("read_note never returns the content of a file outside the vault",
                        !readOutside.body().contains("outsidemarkerword"), readOutside.body());
                HttpResponse<String> updateOutside = call(http, sessionId, 31, "update_note",
                        "\"id\":\"" + escapingId + "\",\"content\":\"overwritten\"");
                check("update_note refuses an id outside the vault",
                        updateOutside.body().contains("outside the vault"), updateOutside.body());
                HttpResponse<String> deleteOutside = call(http, sessionId, 32, "delete_note",
                        "\"id\":\"" + escapingId + "\"");
                check("delete_note refuses an id outside the vault",
                        deleteOutside.body().contains("outside the vault"), deleteOutside.body());
                HttpResponse<String> tagOutside = call(http, sessionId, 33, "add_tag",
                        "\"id\":\"" + escapingId + "\",\"tag\":\"x\"");
                check("add_tag refuses an id outside the vault",
                        tagOutside.body().contains("outside the vault"), tagOutside.body());
                HttpResponse<String> moveOutside = call(http, sessionId, 34, "move_note",
                        "\"id\":\"Existing.md\",\"folderId\":\"" + escapingFolder + "\"");
                check("move_note refuses a target folder outside the vault",
                        moveOutside.body().contains("outside the vault"), moveOutside.body());
                HttpResponse<String> folderOutside = call(http, sessionId, 35, "create_folder",
                        "\"name\":\"evil\",\"parentId\":\"" + escapingFolder + "\"");
                check("create_folder refuses a parent outside the vault",
                        folderOutside.body().contains("outside the vault"), folderOutside.body());
                check("the file outside the vault is untouched",
                        "outsidemarkerword\n".equals(Files.readString(outsideFile, StandardCharsets.UTF_8)),
                        outsideFile.toString());
                check("nothing was created next to the file outside the vault",
                        !Files.exists(outsideDir.resolve("evil")), outsideDir.toString());
                HttpResponse<String> readInside = call(http, sessionId, 36, "read_note",
                        "\"id\":\"Existing.md\"");
                check("a plain vault-relative id still reads normally",
                        readInside.body().contains("\"isError\":false")
                                && readInside.body().contains("Has a #project tag"), readInside.body());

                System.out.println("\n-- error paths --");
                HttpResponse<String> ghost = call(http, sessionId, 21, "delete_note", "\"id\":\"nope.md\"");
                check("deleting a note that does not exist is a tool error",
                        ghost.statusCode() == 200 && ghost.body().contains("\"isError\":true"), ghost.body());
                HttpResponse<String> badFolder = call(http, sessionId, 22, "move_note",
                        "\"id\":\"Existing.md\",\"folderId\":\"no-such-folder\"");
                check("moving into a folder that does not exist is a tool error",
                        badFolder.body().contains("\"isError\":true"), badFolder.body());
                check("failed writes tell the app nothing", nothingReported(reported), String.valueOf(reported));
                System.out.println("\n-- canvases --");
                HttpResponse<String> readCanvas = call(http, sessionId, 70, "read_canvas", "\"id\":\"Mapa.canvas\"");
                check("read_canvas gives its cards and connections",
                        readCanvas.body().contains("\"isError\":false") && readCanvas.body().contains("Idea A")
                                && readCanvas.body().contains("Existing.md")
                                && readCanvas.body().contains("\"fromNode\":\"a\""),
                        readCanvas.body());
                check("a note is not read as a canvas",
                        call(http, sessionId, 71, "read_canvas", "\"id\":\"Existing.md\"").body()
                                .contains("\"isError\":true"), "");
                HttpResponse<String> secretCanvas = call(http, sessionId, 72, "read_canvas", "\"id\":\"Cifrado.canvas\"");
                check("an encrypted canvas is refused and nothing of it comes out",
                        secretCanvas.body().contains("\"isError\":true")
                                && !secretCanvas.body().contains("canvassecretmarker"), secretCanvas.body());

                HttpResponse<String> plan = call(http, sessionId, 73, "create_canvas", "\"path\":\"Ideas/Plan\","
                        + "\"nodes\":[{\"text\":\"Uno\",\"ref\":\"u\"},{\"text\":\"Dos\",\"ref\":\"d\"}],"
                        + "\"edges\":[{\"from\":\"u\",\"to\":\"d\",\"label\":\"sigue\"}]");
                Path planFile = vault.resolve("Ideas/Plan.canvas");
                CanvasModel.CanvasDoc planDoc = Files.exists(planFile)
                        ? CanvasModel.parse(Files.readString(planFile)) : CanvasModel.parse("");
                check("create_canvas writes a canvas with its cards and their connection",
                        planDoc.nodes().size() == 2 && planDoc.edges().size() == 1
                                && planDoc.nodes().stream().map(CanvasModel.CanvasNode::text).toList()
                                        .equals(List.of("Uno", "Dos"))
                                && planDoc.edges().get(0).fromNode().equals(planDoc.nodes().get(0).id())
                                && planDoc.edges().get(0).toNode().equals(planDoc.nodes().get(1).id())
                                && "sigue".equals(planDoc.edges().get(0).label()),
                        plan.body());
                check("cards placed without overlapping",
                        planDoc.nodes().size() == 2 && planDoc.nodes().get(1).x()
                                >= planDoc.nodes().get(0).x() + planDoc.nodes().get(0).width(), plan.body());
                ExternalChanges afterCanvas = next(reported);
                reportChecked.add("create_canvas");
                check("create_canvas tells the app which canvas it created",
                        afterCanvas != null && afterCanvas.created().equals(Set.of("Ideas/Plan.canvas")),
                        String.valueOf(afterCanvas));
                check("a canvas that is there is not written over",
                        call(http, sessionId, 74, "create_canvas", "\"path\":\"Mapa.canvas\"").body()
                                .contains("\"isError\":true"), "");
                check("nor in a folder that is not there (it says to create it)",
                        call(http, sessionId, 82, "create_canvas", "\"path\":\"Nada/Plan\"").body()
                                .contains("create_folder") && !Files.exists(vault.resolve("Plan.canvas")), "");
                check("nor one outside the vault",
                        call(http, sessionId, 75, "create_canvas", "\"path\":\"../Fuera\"").body()
                                .contains("\"isError\":true") && !Files.exists(vault.getParent().resolve("Fuera.canvas")),
                        "");

                String mapBefore = Files.readString(vault.resolve("Mapa.canvas"));
                HttpResponse<String> badEdge = call(http, sessionId, 76, "add_to_canvas", "\"id\":\"Mapa.canvas\","
                        + "\"nodes\":[{\"text\":\"Suelta\"}],\"edges\":[{\"from\":\"a\",\"to\":\"nadie\"}]");
                check("a connection to a card that is not there is refused, and nothing is written",
                        badEdge.body().contains("\"isError\":true") && badEdge.body().contains("nadie")
                                && Files.readString(vault.resolve("Mapa.canvas")).equals(mapBefore), badEdge.body());
                HttpResponse<String> added = call(http, sessionId, 77, "add_to_canvas", "\"id\":\"Mapa.canvas\","
                        + "\"nodes\":[{\"text\":\"Nueva\",\"ref\":\"n\",\"color\":\"4\"},"
                        + "{\"type\":\"link\",\"url\":\"https://example.org\"}],"
                        + "\"edges\":[{\"from\":\"a\",\"to\":\"n\",\"toSide\":\"top\"}]");
                String mapAfter = Files.readString(vault.resolve("Mapa.canvas"));
                CanvasModel.CanvasDoc map = CanvasModel.parse(mapAfter);
                CanvasModel.CanvasNode nueva = map.nodes().stream().filter(n -> "Nueva".equals(n.text())).findFirst()
                        .orElse(null);
                check("add_to_canvas adds the cards and the connection",
                        map.nodes().size() == 4 && map.edges().size() == 2 && nueva != null && "4".equals(nueva.color())
                                && map.edges().stream().anyMatch(e -> e.fromNode().equals("a")
                                        && e.toNode().equals(nueva.id()) && "top".equals(e.toSide())),
                        added.body());
                check("below what the canvas had", nueva != null && nueva.y() >= 300, mapAfter);
                check("and keeps what Jylos does not know", mapAfter.contains("x-custom"), mapAfter);
                ExternalChanges afterAdd = next(reported);
                reportChecked.add("add_to_canvas");
                check("add_to_canvas tells the app which canvas changed",
                        afterAdd != null && afterAdd.changed().equals(Set.of("Mapa.canvas")), String.valueOf(afterAdd));

                HttpResponse<String> edited = call(http, sessionId, 78, "update_canvas_node", "\"id\":\"Mapa.canvas\","
                        + "\"node\":\"a\",\"text\":\"Idea A, revisada\",\"x\":-100");
                CanvasModel.CanvasNode a = CanvasModel.parse(Files.readString(vault.resolve("Mapa.canvas"))).nodes()
                        .stream().filter(n -> n.id().equals("a")).findFirst().orElse(null);
                check("update_canvas_node changes what it is given and nothing else",
                        a != null && "Idea A, revisada".equals(a.text()) && a.x() == -100 && a.y() == 0
                                && a.width() == 250, edited.body());
                ExternalChanges afterEdit = next(reported);
                reportChecked.add("update_canvas_node");
                check("update_canvas_node tells the app which canvas changed",
                        afterEdit != null && afterEdit.changed().equals(Set.of("Mapa.canvas")), String.valueOf(afterEdit));

                String beforeRemove = Files.readString(vault.resolve("Mapa.canvas"));
                check("removing a card that is not there is refused, and nothing is written",
                        call(http, sessionId, 79, "remove_from_canvas", "\"id\":\"Mapa.canvas\",\"nodes\":[\"zz\"]")
                                .body().contains("\"isError\":true")
                                && Files.readString(vault.resolve("Mapa.canvas")).equals(beforeRemove), "");
                HttpResponse<String> removed = call(http, sessionId, 80, "remove_from_canvas",
                        "\"id\":\"Mapa.canvas\",\"nodes\":[\"a\"]");
                CanvasModel.CanvasDoc afterRemoval = CanvasModel.parse(Files.readString(vault.resolve("Mapa.canvas")));
                check("remove_from_canvas takes out the card and its connections",
                        afterRemoval.nodes().size() == 3 && afterRemoval.nodes().stream().noneMatch(n -> n.id().equals("a"))
                                && afterRemoval.edges().isEmpty(), removed.body());
                ExternalChanges afterRemove = next(reported);
                reportChecked.add("remove_from_canvas");
                check("remove_from_canvas tells the app which canvas changed",
                        afterRemove != null && afterRemove.changed().equals(Set.of("Mapa.canvas")),
                        String.valueOf(afterRemove));
                check("the encrypted canvas cannot be changed either",
                        call(http, sessionId, 81, "add_to_canvas", "\"id\":\"Cifrado.canvas\",\"nodes\":[{\"text\":\"x\"}]")
                                .body().contains("\"isError\":true")
                                && Files.readString(vault.resolve("Cifrado.canvas")).equals("JENC1:canvassecretmarker"),
                        "");

                String beforeFormat = Files.readString(vault.resolve("Mapa.canvas"));
                HttpResponse<String> badFormat = call(http, sessionId, 86, "add_to_canvas", "\"id\":\"Mapa.canvas\","
                        + "\"nodes\":[{\"type\":\"group\",\"label\":\"G\",\"background\":\"x.png\","
                        + "\"backgroundStyle\":\"stretch\"}],\"edges\":[{\"from\":\"b\",\"to\":\"b\",\"toEnd\":\"diamond\"}]");
                check("a background style or an end that is not one is refused, and nothing is written",
                        badFormat.body().contains("\"isError\":true") && badFormat.body().contains("stretch")
                                && badFormat.body().contains("diamond")
                                && Files.readString(vault.resolve("Mapa.canvas")).equals(beforeFormat), badFormat.body());
                HttpResponse<String> formatted = call(http, sessionId, 87, "add_to_canvas", "\"id\":\"Mapa.canvas\","
                        + "\"nodes\":[{\"type\":\"file\",\"file\":\"Existing.md\",\"subpath\":\"#Intro\",\"ref\":\"s\"},"
                        + "{\"type\":\"group\",\"label\":\"G\",\"background\":\"img/b.png\",\"backgroundStyle\":\"repeat\"}],"
                        + "\"edges\":[{\"from\":\"b\",\"to\":\"s\",\"fromEnd\":\"arrow\",\"toEnd\":\"none\"}]");
                CanvasModel.CanvasDoc formattedDoc = CanvasModel.parse(Files.readString(vault.resolve("Mapa.canvas")));
                CanvasModel.CanvasNode section = formattedDoc.nodes().stream().filter(n -> "#Intro".equals(n.subpath()))
                        .findFirst().orElse(null);
                check("add_to_canvas takes a file card's section, a group's background and an edge's ends",
                        section != null && "Existing.md".equals(section.file())
                                && formattedDoc.nodes().stream().anyMatch(n -> "img/b.png".equals(n.background())
                                        && "repeat".equals(n.backgroundStyle()))
                                && formattedDoc.edges().stream().anyMatch(e -> e.toNode().equals(section.id())
                                        && e.arrowAtStart() && !e.arrowAtEnd()), formatted.body());
                next(reported);
                String readFormatted = call(http, sessionId, 88, "read_canvas", "\"id\":\"Mapa.canvas\"").body();
                check("and read_canvas gives them back", readFormatted.contains("#Intro") && readFormatted.contains("img/b.png")
                        && readFormatted.contains("repeat") && readFormatted.contains("fromEnd")
                        && readFormatted.contains("toEnd"), readFormatted);

                System.out.println("\n-- format guides --");
                HttpResponse<String> resources = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":90,\"method\":\"resources/list\",\"params\":{}}", sessionId);
                check("the guides are listed: the server's own and those other plugins offer",
                        resources.body().contains("\"uri\":\"jylos://guides/canvas\"")
                                && resources.body().contains("\"uri\":\"jylos://guides/test\""), resources.body());
                check("a plugin's resource does not take the address of one of the server's own",
                        count(resources.body(), "\"uri\":\"jylos://guides/canvas\"") == 1
                                && !resources.body().contains("Impostor"), resources.body());
                String canvasGuide = readResource(http, sessionId, 91, "jylos://guides/canvas");
                String example = between(canvasGuide, "```json\\n", "```");
                CanvasModel.CanvasDoc exampleDoc = CanvasModel.parse(example.replace("\\n", "\n").replace("\\\"", "\""));
                check("the canvas guide explains the format with an example that reads as a canvas",
                        canvasGuide.contains("fromNode") && canvasGuide.contains("add_to_canvas")
                                && !canvasGuide.contains("impostor") && exampleDoc.nodes().size() >= 2
                                && !exampleDoc.edges().isEmpty(), canvasGuide);
                check("its example shows a section of a note and an edge with two arrows",
                        exampleDoc.nodes().stream().anyMatch(n -> "#Goals".equals(n.subpath()))
                                && exampleDoc.edges().stream().anyMatch(e -> e.arrowAtStart() && e.arrowAtEnd())
                                && canvasGuide.contains("backgroundStyle"), example);
                String notesGuide = resourceText(http, sessionId, 96, "jylos://guides/notes");
                String noteExample = between(notesGuide, "```markdown\n", "\n```\n");
                Note guideNote = FrontmatterHandler.parse(noteExample);
                String noteHtml = MarkdownPreview.buildPreviewHtml(FrontmatterHandler.bodyOf(noteExample), false, List.of());
                check("the notes guide is listed", resources.body().contains("\"uri\":\"jylos://guides/notes\""),
                        resources.body());
                // Its tags: those of its properties and those written in its text, as the guide says.
                check("its example's properties read as properties",
                        guideNote.getTags().stream().map(Tag::getTitle).sorted().toList()
                                .equals(List.of("idea", "project", "project/jylos", "tag"))
                                && "draft".equals(guideNote.getCustomProperties().get("status"))
                                && !noteHtml.contains("status: draft"), noteExample);
                check("its example's links, embeds and tags are drawn as such",
                        noteHtml.contains("data-target=\"Other note\"") && noteHtml.contains(">shown text</a>")
                                && noteHtml.contains("data-subpath=\"Heading\"")
                                && noteHtml.contains("data-subpath=\"^block-1\"")
                                && noteHtml.contains("class=\"embed") && noteHtml.contains("width=\"300\"")
                                && noteHtml.contains("jylos://tag/project/jylos"), noteHtml);
                check("and its callout, highlight, comment, tasks, block, table and footnote",
                        noteHtml.contains("data-callout=\"warning\"") && noteHtml.contains("<mark>Highlighted</mark>")
                                && noteHtml.contains("<del>struck</del>") && !noteHtml.contains("A comment")
                                && count(noteHtml, "type=\"checkbox\"") == 2
                                && noteHtml.contains("id=\"blockref-block-1\"") && noteHtml.contains("<table>")
                                && noteHtml.contains("footnote-ref"), noteHtml);
                check("another plugin's guide is read from it",
                        readResource(http, sessionId, 92, "jylos://guides/test").contains("from another plugin"), "");
                check("the tools point to their guide",
                        toolJson(list.body(), "create_canvas").contains("jylos://guides/canvas"),
                        toolJson(list.body(), "create_canvas"));
                offering.registerMcpResource("jylos://guides/later", "Later", "Offered while the server runs.",
                        "text/plain", () -> "later guide");
                check("a resource offered while the server runs is listed and read",
                        post(http, "{\"jsonrpc\":\"2.0\",\"id\":93,\"method\":\"resources/list\",\"params\":{}}",
                                sessionId).body().contains("jylos://guides/later")
                                && readResource(http, sessionId, 94, "jylos://guides/later").contains("later guide"),
                        "");
                offering.unregisterMcpResources();
                HttpResponse<String> afterResources = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":95,\"method\":\"resources/list\",\"params\":{}}", sessionId);
                check("the resources go with the plugin that offered them, the server's own stay",
                        !afterResources.body().contains("jylos://guides/test")
                                && !afterResources.body().contains("jylos://guides/later")
                                && afterResources.body().contains("jylos://guides/canvas"), afterResources.body());

                System.out.println("\n-- tools other plugins offer --");
                HttpResponse<String> offered = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":60,\"method\":\"tools/list\",\"params\":{}}", sessionId);
                check("a tool another plugin offered before the server started is listed",
                        offered.body().contains("\"echo_rows\"") && offered.body().contains("Echoes the rows"),
                        offered.body());
                check("a plugin's tool does not take the name of one of the server's own",
                        count(offered.body(), "\"name\":\"list_notes\"") == 1, offered.body());
                check("what a plugin's tool does to the vault reaches the client",
                        toolJson(offered.body(), "drop_rows").contains("\"destructiveHint\":true")
                                && toolJson(offered.body(), "drop_rows").contains("\"idempotentHint\":true")
                                && toolJson(offered.body(), "drop_rows").contains("\"readOnlyHint\":false")
                                && toolJson(offered.body(), "echo_rows").contains("\"readOnlyHint\":true"),
                        toolJson(offered.body(), "drop_rows"));
                HttpResponse<String> echoed = call(http, sessionId, 61, "echo_rows", "\"rows\":2");
                check("calling it runs the plugin's handler with the arguments",
                        echoed.body().contains("rows: 2") && echoed.body().contains("\"isError\":false"),
                        echoed.body());
                check("and gives its data as structured content",
                        echoed.body().contains("\"structuredContent\":{\"rows\":2}"), echoed.body());
                HttpResponse<String> failed = call(http, sessionId, 62, "always_fails", "");
                check("a handler that throws is a tool error with its message",
                        failed.body().contains("\"isError\":true") && failed.body().contains("no such base"),
                        failed.body());
                HttpResponse<String> realList = call(http, sessionId, 63, "list_notes", "");
                check("the server's own tool still answers under its name",
                        !realList.body().contains("impostor") && realList.body().contains("Existing"), realList.body());

                offering.registerMcpTool("echo_later", "Offered while the server runs.", null, McpToolHints.READS,
                        arguments -> McpToolResult.of("later"));
                HttpResponse<String> withLater = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":64,\"method\":\"tools/list\",\"params\":{}}", sessionId);
                check("a tool offered while the server runs is listed", withLater.body().contains("\"echo_later\""),
                        withLater.body());
                HttpResponse<String> later = call(http, sessionId, 65, "echo_later", "");
                check("and answers", later.body().contains("\"text\":\"later\"")
                        && later.body().contains("\"isError\":false"), later.body());
                offering.unregisterMcpTools();
                HttpResponse<String> gone = post(http,
                        "{\"jsonrpc\":\"2.0\",\"id\":66,\"method\":\"tools/list\",\"params\":{}}", sessionId);
                check("the tools go with the plugin that offered them",
                        !gone.body().contains("echo_rows") && !gone.body().contains("echo_later")
                                && gone.body().contains("\"list_notes\""),
                        gone.body());
                // Last, once every write tool has been called.
                check("every tool that writes has its report to the app checked",
                        !writeTools.isEmpty() && writeTools.equals(reportChecked),
                        "writing: " + writeTools + ", checked: " + reportChecked);
            } finally {
                plugin.shutdown();
            }

            System.out.println("\n-- shutdown --");
            check("the port is released after shutdown", !portReachable(http), "");
        }

        System.out.println("\n========================================");
        System.out.println("passed: " + passed + "   failed: " + failed);
        System.out.println("========================================");
        // Platform.startup's FX thread is not a daemon: without this the JVM never exits.
        Platform.exit();
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static Path locateBuiltJar() {
        Path jar = Path.of("plugins", "McpServerPlugin.jar");
        if (!Files.exists(jar)) {
            throw new IllegalStateException(
                    "plugins/McpServerPlugin.jar not found — run scripts/build-plugins.sh first "
                            + "(test-plugins.sh does this automatically; only a hand run of this class "
                            + "needs it done manually).");
        }
        return jar;
    }

    private static HttpResponse<String> post(HttpClient http, String body, String sessionId)
            throws IOException, InterruptedException {
        return postWithOrigin(http, body, sessionId, null);
    }

    /**
     * Calls one tool. Keeps the lifecycle checks readable: only the tool name and its
     * arguments differ between them, so the JSON-RPC envelope is built here.
     *
     * @param arguments the tool's arguments as raw JSON object fields, {@code ""} for none
     */
    private static HttpResponse<String> call(HttpClient http, String sessionId, int id, String tool,
            String arguments) throws IOException, InterruptedException {
        String body = "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"tools/call\",\"params\":{"
                + "\"name\":\"" + tool + "\",\"arguments\":{" + arguments + "}}}";
        return post(http, body, sessionId);
    }

    /** Same as {@link #post}, plus an {@code Origin} header — what a browser would send. */
    private static HttpResponse<String> postWithOrigin(HttpClient http, String body, String sessionId, String origin)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE_URL))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (sessionId != null) {
            builder.header("Mcp-Session-Id", sessionId);
        }
        if (origin != null) {
            builder.header("Origin", origin);
        }
        // The request's timeout covers the headers only: a reply that never ends would hang here.
        try {
            return http.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString()).get(10, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException("No whole reply to " + body, e);
        }
    }

    private static boolean portReachable(HttpClient http) {
        try {
            post(http, "{\"jsonrpc\":\"2.0\",\"id\":99,\"method\":\"tools/list\",\"params\":{}}", null);
            return true;
        } catch (ConnectException e) {
            return false;
        } catch (IOException | InterruptedException e) {
            // Any other failure (e.g. connection reset mid-handshake) also confirms the
            // server is gone; only a clean response would mean it is still running.
            return false;
        }
    }

    /**
     * Pulls the first {@code .trash/...} id out of a list_trash response. Deliberately a
     * plain string scan: this test has no JSON library on its classpath, and every other
     * assertion here reads the raw body the same way.
     */
    private static String firstTrashId(String body) {
        String marker = "\"id\":\".trash/";
        int start = body.indexOf(marker);
        if (start < 0) {
            return null;
        }
        int valueStart = start + "\"id\":\"".length();
        int end = body.indexOf('"', valueStart);
        return end > valueStart ? body.substring(valueStart, end) : null;
    }

    /**
     * The tools a tools/list response declares as writing ({@code "readOnlyHint":false}). Plain
     * string scanning, like the rest of this test: each tool's own fields run from its
     * {@code "name":"…"} to the next tool's (an input property called "name" is an object there,
     * never a string).
     */
    private static Set<String> writeTools(String body) {
        Set<String> tools = new TreeSet<>();
        String marker = "\"name\":\"";
        int at = body.indexOf(marker);
        while (at >= 0) {
            int nameStart = at + marker.length();
            String name = body.substring(nameStart, body.indexOf('"', nameStart));
            int next = body.indexOf(marker, nameStart);
            String fields = body.substring(nameStart, next < 0 ? body.length() : next);
            if (fields.contains("\"readOnlyHint\":false")) {
                tools.add(name);
            }
            at = next;
        }
        return tools;
    }

    /** The next change a tool told the app about, or null if none came. */
    private static ExternalChanges next(BlockingQueue<ExternalChanges> reported) throws InterruptedException {
        return reported.poll(5, TimeUnit.SECONDS);
    }

    /** Whether no change reached the app (none pending, none arriving shortly). */
    private static boolean nothingReported(BlockingQueue<ExternalChanges> reported) throws InterruptedException {
        return reported.poll(500, TimeUnit.MILLISECONDS) == null;
    }

    /** The text of the resource at {@code uri}, as resources/read gives it (JSON-escaped). */
    private static String readResource(HttpClient http, String sessionId, int id, String uri)
            throws IOException, InterruptedException {
        String body = post(http, "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"resources/read\","
                + "\"params\":{\"uri\":\"" + uri + "\"}}", sessionId).body();
        int at = body.indexOf("\"text\":\"");
        return at < 0 ? body : body.substring(at + 8);
    }

    /** The text of the resource at {@code uri}, read as JSON (so with its line breaks and quotes). */
    private static String resourceText(HttpClient http, String sessionId, int id, String uri)
            throws IOException, InterruptedException {
        String body = post(http, "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"resources/read\","
                + "\"params\":{\"uri\":\"" + uri + "\"}}", sessionId).body();
        int start = body.indexOf('{');
        if (start < 0) {
            return body;
        }
        try {
            return JsonParser.parseString(body.substring(start).strip()).getAsJsonObject().getAsJsonObject("result")
                    .getAsJsonArray("contents").get(0).getAsJsonObject().get("text").getAsString();
        } catch (RuntimeException e) {
            return body;
        }
    }

    /** The text between {@code from} and the next {@code to}, or "" when it is not there. */
    private static String between(String text, String from, String to) {
        int start = text.indexOf(from);
        if (start < 0) {
            return "";
        }
        start += from.length();
        int end = text.indexOf(to, start);
        return end < 0 ? "" : text.substring(start, end);
    }

    /** The part of a tools/list response that describes {@code name}: from its name to the next tool's. */
    private static String toolJson(String body, String name) {
        int at = body.indexOf("\"name\":\"" + name + "\"");
        if (at < 0) {
            return "";
        }
        int next = body.indexOf("\"name\":", at + 1);
        int start = body.lastIndexOf('{', at);
        return body.substring(Math.max(0, start), next < 0 ? body.length() : next);
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }

    private static boolean containsAll(String haystack, String... needles) {
        for (String needle : needles) {
            if (!haystack.contains(needle)) {
                return false;
            }
        }
        return true;
    }

    private static void check(String name, boolean condition, String detail) {
        if (condition) {
            passed++;
            System.out.println("  PASS  " + name);
        } else {
            failed++;
            System.out.println("  FAIL  " + name + "  -> " + detail);
        }
    }
}
