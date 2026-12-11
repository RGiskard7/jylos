package com.example.jylos.plugin.builtin.mcp;

import static com.example.jylos.plugin.builtin.mcp.McpSupport.errorResult;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.objectSchema;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.readOnly;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.refusePrivate;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.refuseUnsafeId;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.requiredArgument;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.stringProperty;
import static com.example.jylos.plugin.builtin.mcp.McpSupport.writes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.example.jylos.data.models.Note;
import com.example.jylos.service.EncryptionService;
import com.example.jylos.service.NoteService;
import com.example.jylos.util.CanvasModel;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;

/**
 * Tools for canvases ({@code .canvas}, the open JSON Canvas format): read one, create one, add
 * cards and connections, change a card, take cards and connections out.
 *
 * <p>Edits go through {@link CanvasModel.Document}, which changes only what it is asked and
 * keeps every other field of the file, also those Jylos does not know, as the app's own canvas
 * does. Each call is checked whole before anything is written: a connection to a card that is
 * not there, a colour or a side that is not one, leave the file as it was. An encrypted
 * (private) canvas is neither read nor changed.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class CanvasTools {

    private static final String EXTENSION = ".canvas";
    private static final Set<String> TYPES = Set.of("text", "file", "link", "group");
    private static final Set<String> SIDES = Set.of("top", "right", "bottom", "left");
    private static final Set<String> ENDS = Set.of("none", "arrow");
    private static final Set<String> BACKGROUND_STYLES = Set.of("cover", "ratio", "repeat");
    /** Obsidian's preset colours ("1" red to "6" purple) or a hex colour. */
    private static final Pattern COLOR = Pattern.compile("[1-6]|#[0-9A-Fa-f]{6}");
    /** Space between cards placed for the agent, and below what the canvas has. */
    private static final double GAP = 60;

    private CanvasTools() {
    }

    static List<SyncToolSpecification> build(NoteService noteService, VaultChanges changes) {
        return List.of(readCanvas(noteService), createCanvas(noteService, changes), addToCanvas(noteService, changes),
                updateCanvasNode(noteService, changes), removeFromCanvas(noteService, changes));
    }

    // ── Schemas ──────────────────────────────────────────────────────────────

    private static final String NODES_HELP = "Cards to add. Each: type (text, file, link or group; default text), "
            + "text (Markdown, for text), file (a vault path, for file) and optional subpath (#Heading or #^block, "
            + "to show only that part), url (for link), label and optional background (an image's vault path) and "
            + "backgroundStyle (cover, ratio or repeat) for group, "
            + "color (\"1\"-\"6\" or #rrggbb), optional x, y, width, height (placed below what the canvas has "
            + "when x and y are not given), and ref, a name to connect it in edges of the same call.";
    private static final String EDGES_HELP = "Connections to add. Each: from and to (a card id of the canvas or "
            + "the ref of a card of this call), optional fromSide and toSide (top, right, bottom, left), fromEnd and "
            + "toEnd (arrow or none; by default no arrow at from and an arrow at to), label, color.";

    private static Map<String, Object> arrayOfObjects(String description) {
        return Map.of("type", "array", "description", description, "items", Map.of("type", "object"));
    }

    private static Map<String, Object> arrayOfStrings(String description) {
        return Map.of("type", "array", "description", description, "items", Map.of("type", "string"));
    }

    private static Map<String, Object> numberProperty(String description) {
        return Map.of("type", "number", "description", description);
    }

    // ── read_canvas ──────────────────────────────────────────────────────────

    private static SyncToolSpecification readCanvas(NoteService noteService) {
        Tool tool = Tool.builder("read_canvas", objectSchema(Map.of(
                "id", stringProperty("The canvas id (its path in the vault, ending in .canvas).")), "id"))
                .description("Reads a canvas (.canvas): its cards (id, type, position, size, text, file, url, "
                        + "label, color) and the connections between them (id, from, to, sides, label).")
                .annotations(readOnly())
                .build();
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Found found = canvas(noteService, request.arguments(), "read");
                    if (found.error() != null) {
                        return found.error();
                    }
                    CanvasModel.Document doc = CanvasModel.Document.parse(found.note().getContent());
                    return CallToolResult.builder()
                            .addTextContent(summary(found.note().getId(), doc))
                            .structuredContent(data(found.note().getId(), doc))
                            .build();
                })
                .build();
    }

    // ── create_canvas ────────────────────────────────────────────────────────

    private static SyncToolSpecification createCanvas(NoteService noteService, VaultChanges changes) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("path", stringProperty("Where the canvas goes in the vault, such as \"Projects/Plan\" "
                + "(.canvas is added if missing). Its folder has to exist."));
        properties.put("nodes", arrayOfObjects(NODES_HELP));
        properties.put("edges", arrayOfObjects(EDGES_HELP));
        Tool tool = Tool.builder("create_canvas", objectSchema(properties, "path"))
                .description("Creates a canvas (.canvas, the JSON Canvas format Obsidian uses), empty or with "
                        + "cards and connections. An existing file is never written over. Format: the resource "
                        + Guides.CANVAS_URI + ".")
                .annotations(writes(false, false))
                .build();
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    String path = requiredArgument(request.arguments(), "path");
                    if (path == null) {
                        return errorResult("The 'path' argument is required.");
                    }
                    String file = path.replace('\\', '/').strip();
                    if (!file.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
                        file = file + EXTENSION;
                    }
                    CallToolResult unsafe = refuseUnsafeId(file, "path");
                    if (unsafe != null) {
                        return unsafe;
                    }
                    Optional<Path> root = noteService.getStorageRoot();
                    if (root.isEmpty()) {
                        return errorResult("Canvases are kept in a vault of folders; this vault keeps its notes "
                                + "in a database.");
                    }
                    if (noteService.getNoteById(file).isPresent()) {
                        return errorResult("There is already a file " + file + "; nothing was written.");
                    }
                    int slash = file.lastIndexOf('/');
                    if (slash > 0 && !Files.isDirectory(root.get().resolve(file.substring(0, slash)))) {
                        return errorResult("There is no folder " + file.substring(0, slash)
                                + " in the vault; create it first (create_folder), nothing was written.");
                    }
                    CanvasModel.Document doc = CanvasModel.Document.parse("");
                    Added added;
                    try {
                        added = add(doc, request.arguments());
                    } catch (IllegalArgumentException e) {
                        return errorResult(e.getMessage() + " Nothing was written.");
                    }
                    Note canvas = new Note(file.substring(slash + 1), doc.toJson());
                    if (slash > 0) {
                        canvas.setId(file.substring(0, slash) + "/");
                    }
                    Note created;
                    try {
                        created = noteService.createNote(canvas);
                    } catch (RuntimeException e) {
                        return errorResult("Could not create the canvas: " + e.getMessage());
                    }
                    changes.created(created.getId());
                    Map<String, Object> data = data(created.getId(), doc);
                    data.put("refs", added.refs());
                    return CallToolResult.builder()
                            .addTextContent("Created the canvas " + created.getId() + " with " + added.nodes()
                                    + " card(s) and " + added.edges() + " connection(s).")
                            .structuredContent(data)
                            .build();
                })
                .build();
    }

    // ── add_to_canvas ────────────────────────────────────────────────────────

    private static SyncToolSpecification addToCanvas(NoteService noteService, VaultChanges changes) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("id", stringProperty("The canvas id (its path in the vault, ending in .canvas)."));
        properties.put("nodes", arrayOfObjects(NODES_HELP));
        properties.put("edges", arrayOfObjects(EDGES_HELP));
        Tool tool = Tool.builder("add_to_canvas", objectSchema(properties, "id"))
                .description("Adds cards and connections to a canvas. Everything else in the file stays as it "
                        + "was. Returns the ids of the new cards (by their ref). Format: the resource "
                        + Guides.CANVAS_URI + ".")
                .annotations(writes(false, false))
                .build();
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Found found = canvas(noteService, request.arguments(), "changed");
                    if (found.error() != null) {
                        return found.error();
                    }
                    CanvasModel.Document doc = CanvasModel.Document.parse(found.note().getContent());
                    Added added;
                    try {
                        added = add(doc, request.arguments());
                    } catch (IllegalArgumentException e) {
                        return errorResult(e.getMessage() + " Nothing was written.");
                    }
                    CallToolResult failed = save(noteService, changes, found.note(), doc);
                    if (failed != null) {
                        return failed;
                    }
                    Map<String, Object> data = data(found.note().getId(), doc);
                    data.put("refs", added.refs());
                    return CallToolResult.builder()
                            .addTextContent("Added " + added.nodes() + " card(s) and " + added.edges()
                                    + " connection(s) to " + found.note().getId() + ".")
                            .structuredContent(data)
                            .build();
                })
                .build();
    }

    // ── update_canvas_node ───────────────────────────────────────────────────

    private static SyncToolSpecification updateCanvasNode(NoteService noteService, VaultChanges changes) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("id", stringProperty("The canvas id (its path in the vault, ending in .canvas)."));
        properties.put("node", stringProperty("The card's id, as read_canvas gives it."));
        properties.put("text", stringProperty("New text (Markdown) of a text card."));
        properties.put("label", stringProperty("New label of a group."));
        properties.put("color", stringProperty("New colour: \"1\"-\"6\" or #rrggbb; \"\" takes it away."));
        properties.put("x", numberProperty("New left position."));
        properties.put("y", numberProperty("New top position."));
        properties.put("width", numberProperty("New width."));
        properties.put("height", numberProperty("New height."));
        Tool tool = Tool.builder("update_canvas_node", objectSchema(properties, "id", "node"))
                .description("Changes a card of a canvas: its text, label, colour, position or size; what is not "
                        + "given stays as it is.")
                .annotations(writes(true, true))
                .build();
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Found found = canvas(noteService, request.arguments(), "changed");
                    if (found.error() != null) {
                        return found.error();
                    }
                    Map<String, Object> arguments = request.arguments();
                    String id = requiredArgument(arguments, "node");
                    CanvasModel.Document doc = CanvasModel.Document.parse(found.note().getContent());
                    CanvasModel.CanvasNode node = id == null ? null
                            : doc.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElse(null);
                    if (node == null) {
                        return errorResult("The canvas has no card " + id + ". Nothing was written.");
                    }
                    Object color = arguments.get("color");
                    if (color instanceof String text && !text.isEmpty() && !COLOR.matcher(text).matches()) {
                        return errorResult("The colour " + text + " is not one: use \"1\"-\"6\" or #rrggbb. "
                                + "Nothing was written.");
                    }
                    if (arguments.get("text") instanceof String text) {
                        doc.setNodeText(id, text);
                    }
                    if (arguments.get("label") instanceof String label) {
                        doc.setNodeLabel(id, label);
                    }
                    if (color instanceof String text) {
                        doc.setNodeColor(id, text);
                    }
                    if (number(arguments.get("x")) != null || number(arguments.get("y")) != null) {
                        doc.moveNode(id, orElse(number(arguments.get("x")), node.x()),
                                orElse(number(arguments.get("y")), node.y()));
                    }
                    if (number(arguments.get("width")) != null || number(arguments.get("height")) != null) {
                        doc.resizeNode(id, orElse(number(arguments.get("width")), node.width()),
                                orElse(number(arguments.get("height")), node.height()));
                    }
                    CallToolResult failed = save(noteService, changes, found.note(), doc);
                    if (failed != null) {
                        return failed;
                    }
                    return CallToolResult.builder()
                            .addTextContent("Changed the card " + id + " of " + found.note().getId() + ".")
                            .structuredContent(data(found.note().getId(), doc))
                            .build();
                })
                .build();
    }

    // ── remove_from_canvas ───────────────────────────────────────────────────

    private static SyncToolSpecification removeFromCanvas(NoteService noteService, VaultChanges changes) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("id", stringProperty("The canvas id (its path in the vault, ending in .canvas)."));
        properties.put("nodes", arrayOfStrings("Ids of the cards to take out (their connections go with them)."));
        properties.put("edges", arrayOfStrings("Ids of the connections to take out."));
        Tool tool = Tool.builder("remove_from_canvas", objectSchema(properties, "id"))
                .description("Takes cards (with their connections) and connections out of a canvas. A card's "
                        + "file, if it shows one, is not touched.")
                .annotations(writes(true, true))
                .build();
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Found found = canvas(noteService, request.arguments(), "changed");
                    if (found.error() != null) {
                        return found.error();
                    }
                    CanvasModel.Document doc = CanvasModel.Document.parse(found.note().getContent());
                    List<String> nodes = strings(request.arguments().get("nodes"));
                    List<String> edges = strings(request.arguments().get("edges"));
                    if (nodes.isEmpty() && edges.isEmpty()) {
                        return errorResult("Give the ids of the cards (nodes) or connections (edges) to take out.");
                    }
                    Set<String> nodeIds = new HashSet<>();
                    doc.nodes().forEach(n -> nodeIds.add(n.id()));
                    Set<String> edgeIds = new HashSet<>();
                    doc.edges().forEach(e -> edgeIds.add(e.id()));
                    List<String> missing = new ArrayList<>();
                    nodes.stream().filter(id -> !nodeIds.contains(id)).forEach(missing::add);
                    edges.stream().filter(id -> !edgeIds.contains(id)).forEach(missing::add);
                    if (!missing.isEmpty()) {
                        return errorResult("The canvas has no " + String.join(", ", missing)
                                + ". Nothing was written.");
                    }
                    nodes.forEach(doc::removeNode);
                    edges.forEach(doc::removeEdge);
                    CallToolResult failed = save(noteService, changes, found.note(), doc);
                    if (failed != null) {
                        return failed;
                    }
                    return CallToolResult.builder()
                            .addTextContent("Took " + nodes.size() + " card(s) and " + edges.size()
                                    + " connection(s) out of " + found.note().getId() + ".")
                            .structuredContent(data(found.note().getId(), doc))
                            .build();
                })
                .build();
    }

    // ── Shared ───────────────────────────────────────────────────────────────

    /** A canvas found by the call's {@code id}, or why not. */
    private record Found(Note note, CallToolResult error) {
    }

    private static Found canvas(NoteService noteService, Map<String, Object> arguments, String action) {
        String id = requiredArgument(arguments, "id");
        if (id == null) {
            return new Found(null, errorResult("The 'id' argument is required."));
        }
        CallToolResult unsafe = refuseUnsafeId(id, "id");
        if (unsafe != null) {
            return new Found(null, unsafe);
        }
        if (!id.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            return new Found(null, errorResult(id + " is not a canvas (a .canvas file)."));
        }
        Optional<Note> found = noteService.getNoteById(id);
        if (found.isEmpty()) {
            return new Found(null, errorResult("No canvas found for id '" + id + "'."));
        }
        CallToolResult refusal = refusePrivate(found.get(), action);
        if (refusal != null) {
            return new Found(null, refusal);
        }
        String content = found.get().getContent();
        // Encrypted on disk: the service gives the lock placeholder while locked, the ciphertext if
        // it cannot tell. Either way it is a private canvas.
        if (content != null && (EncryptionService.isEncrypted(content)
                || NoteService.LOCKED_PLACEHOLDER.equals(content.strip()))) {
            return new Found(null, errorResult("'" + id + "' is private and cannot be " + action + " over MCP."));
        }
        return new Found(found.get(), null);
    }

    private static CallToolResult save(NoteService noteService, VaultChanges changes, Note note,
            CanvasModel.Document doc) {
        note.setContent(doc.toJson());
        try {
            noteService.updateNote(note);
        } catch (RuntimeException e) {
            return errorResult("Could not save the canvas: " + e.getMessage());
        }
        changes.changed(Set.of(note.getId()));
        return null;
    }

    /** How many cards and connections a call added, and the ids its refs got. */
    private record Added(int nodes, int edges, Map<String, String> refs) {
    }

    /**
     * Adds the call's {@code nodes} and {@code edges} to {@code doc}.
     *
     * @throws IllegalArgumentException with every problem found, before {@code doc} is written
     */
    private static Added add(CanvasModel.Document doc, Map<String, Object> arguments) {
        List<Map<String, Object>> nodes = objects(arguments.get("nodes"));
        List<Map<String, Object>> edges = objects(arguments.get("edges"));
        List<String> problems = new ArrayList<>();
        Set<String> existing = new HashSet<>();
        doc.nodes().forEach(n -> existing.add(n.id()));
        Set<String> refs = new HashSet<>();
        for (Map<String, Object> node : nodes) {
            String type = text(node.get("type"), "text");
            if (!TYPES.contains(type)) {
                problems.add("A card's type " + type + " is not text, file, link or group.");
            }
            if (type.equals("file") && (text(node.get("file"), "").isEmpty()
                    || refuseUnsafeId(text(node.get("file"), ""), "file") != null)) {
                problems.add("A file card needs file, a path inside the vault.");
            }
            if (type.equals("link") && text(node.get("url"), "").isEmpty()) {
                problems.add("A link card needs url.");
            }
            String color = text(node.get("color"), "");
            if (!color.isEmpty() && !COLOR.matcher(color).matches()) {
                problems.add("The colour " + color + " is not one: use \"1\"-\"6\" or #rrggbb.");
            }
            String style = text(node.get("backgroundStyle"), "");
            if (!style.isEmpty() && !BACKGROUND_STYLES.contains(style)) {
                problems.add("The background style " + style + " is not cover, ratio or repeat.");
            }
            String background = text(node.get("background"), "");
            if (!background.isEmpty() && refuseUnsafeId(background, "background") != null) {
                problems.add("A group's background is a path inside the vault.");
            }
            String ref = text(node.get("ref"), "");
            if (!ref.isEmpty() && !refs.add(ref)) {
                problems.add("The ref " + ref + " is given to two cards.");
            }
        }
        for (Map<String, Object> edge : edges) {
            for (String end : List.of("from", "to")) {
                String target = text(edge.get(end), "");
                if (!refs.contains(target) && !existing.contains(target)) {
                    problems.add("A connection's " + end + " " + (target.isEmpty() ? "is missing" : target
                            + " is neither a card of the canvas nor a ref of this call") + ".");
                }
            }
            for (String side : List.of("fromSide", "toSide")) {
                String value = text(edge.get(side), "");
                if (!value.isEmpty() && !SIDES.contains(value)) {
                    problems.add("The side " + value + " is not top, right, bottom or left.");
                }
            }
            for (String end : List.of("fromEnd", "toEnd")) {
                String value = text(edge.get(end), "");
                if (!value.isEmpty() && !ENDS.contains(value)) {
                    problems.add("The end " + value + " is not arrow or none.");
                }
            }
            String color = text(edge.get("color"), "");
            if (!color.isEmpty() && !COLOR.matcher(color).matches()) {
                problems.add("The colour " + color + " is not one: use \"1\"-\"6\" or #rrggbb.");
            }
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", problems));
        }

        // Cards without a place go in a row below what the canvas has.
        double left = 0;
        double top = 0;
        List<CanvasModel.CanvasNode> had = doc.nodes();
        if (!had.isEmpty()) {
            left = had.stream().mapToDouble(CanvasModel.CanvasNode::x).min().orElse(0);
            top = had.stream().mapToDouble(n -> n.y() + n.height()).max().orElse(0) + GAP;
        }
        double cursor = left;
        Map<String, String> ids = new LinkedHashMap<>();
        Map<String, String> byRef = new HashMap<>();
        for (Map<String, Object> node : nodes) {
            String type = text(node.get("type"), "text");
            double width = orElse(number(node.get("width")), defaultWidth(type));
            double height = orElse(number(node.get("height")), defaultHeight(type));
            Double x = number(node.get("x"));
            Double y = number(node.get("y"));
            double atX = x != null ? x : cursor;
            double atY = y != null ? y : top;
            if (x == null) {
                cursor += width + GAP;
            }
            String id = switch (type) {
                case "file" -> doc.addFileNode(atX, atY, width, height, text(node.get("file"), ""));
                case "link" -> doc.addLinkNode(atX, atY, width, height, text(node.get("url"), ""));
                case "group" -> doc.addGroupNode(atX, atY, width, height, text(node.get("label"), ""));
                default -> doc.addTextNode(atX, atY, width, height, text(node.get("text"), ""));
            };
            String color = text(node.get("color"), "");
            if (!color.isEmpty()) {
                doc.setNodeColor(id, color);
            }
            String subpath = text(node.get("subpath"), "");
            if (type.equals("file") && !subpath.isEmpty()) {
                doc.setNodeSubpath(id, subpath.startsWith("#") ? subpath : "#" + subpath);
            }
            if (type.equals("group")) {
                doc.setGroupBackground(id, text(node.get("background"), ""), text(node.get("backgroundStyle"), ""));
            }
            String ref = text(node.get("ref"), "");
            if (!ref.isEmpty()) {
                ids.put(ref, id);
                byRef.put(ref, id);
            }
        }
        for (Map<String, Object> edge : edges) {
            String from = text(edge.get("from"), "");
            String to = text(edge.get("to"), "");
            String id = doc.addEdge(byRef.getOrDefault(from, from), text(edge.get("fromSide"), ""),
                    byRef.getOrDefault(to, to), text(edge.get("toSide"), ""));
            String label = text(edge.get("label"), "");
            if (!label.isEmpty()) {
                doc.setEdgeLabel(id, label);
            }
            String color = text(edge.get("color"), "");
            if (!color.isEmpty()) {
                doc.setEdgeColor(id, color);
            }
            String fromEnd = text(edge.get("fromEnd"), "");
            String toEnd = text(edge.get("toEnd"), "");
            if (!fromEnd.isEmpty() || !toEnd.isEmpty()) {
                doc.setEdgeEnds(id, "arrow".equals(fromEnd), !"none".equals(toEnd));
            }
        }
        return new Added(nodes.size(), edges.size(), ids);
    }

    private static double defaultWidth(String type) {
        return switch (type) {
            case "file", "link" -> 400;
            case "group" -> 600;
            default -> 300;
        };
    }

    private static double defaultHeight(String type) {
        return switch (type) {
            case "file" -> 300;
            case "link" -> 240;
            case "group" -> 400;
            default -> 150;
        };
    }

    /** The canvas as data: its cards and connections. */
    private static Map<String, Object> data(String id, CanvasModel.Document doc) {
        List<Object> nodes = new ArrayList<>();
        for (CanvasModel.CanvasNode node : doc.nodes()) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("id", node.id());
            card.put("type", node.type());
            card.put("x", node.x());
            card.put("y", node.y());
            card.put("width", node.width());
            card.put("height", node.height());
            putIfSet(card, "text", node.text());
            putIfSet(card, "file", node.file());
            putIfSet(card, "subpath", node.subpath());
            putIfSet(card, "url", node.url());
            putIfSet(card, "label", node.label());
            putIfSet(card, "background", node.background());
            putIfSet(card, "backgroundStyle", node.backgroundStyle());
            putIfSet(card, "color", node.color());
            nodes.add(card);
        }
        List<Object> edges = new ArrayList<>();
        for (CanvasModel.CanvasEdge edge : doc.edges()) {
            Map<String, Object> link = new LinkedHashMap<>();
            link.put("id", edge.id());
            link.put("fromNode", edge.fromNode());
            link.put("toNode", edge.toNode());
            putIfSet(link, "fromSide", edge.fromSide());
            putIfSet(link, "toSide", edge.toSide());
            putIfSet(link, "fromEnd", edge.fromEnd());
            putIfSet(link, "toEnd", edge.toEnd());
            putIfSet(link, "label", edge.label());
            putIfSet(link, "color", edge.color());
            edges.add(link);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("nodes", nodes);
        data.put("edges", edges);
        return data;
    }

    /** The canvas as text: one line a card, one a connection. */
    private static String summary(String id, CanvasModel.Document doc) {
        StringBuilder out = new StringBuilder();
        out.append("Canvas ").append(id).append(": ").append(doc.nodes().size()).append(" card(s), ")
                .append(doc.edges().size()).append(" connection(s).\n");
        for (CanvasModel.CanvasNode node : doc.nodes()) {
            String what = switch (node.type()) {
                case "file" -> node.file();
                case "link" -> node.url();
                case "group" -> node.label();
                default -> node.text();
            };
            out.append("- [").append(node.id()).append("] ").append(node.type()).append(": ")
                    .append(oneLine(what)).append('\n');
        }
        for (CanvasModel.CanvasEdge edge : doc.edges()) {
            // The line shows its arrows: -> (the default), <->, <-- or -- (none).
            out.append("- [").append(edge.id()).append("] ").append(edge.fromNode())
                    .append(edge.arrowAtStart() ? " <-" : " -").append(edge.arrowAtEnd() ? "> " : "- ")
                    .append(edge.toNode());
            if (edge.label() != null && !edge.label().isEmpty()) {
                out.append(" (").append(edge.label()).append(')');
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static String oneLine(String text) {
        if (text == null) {
            return "";
        }
        String line = text.replaceAll("\\s+", " ").strip();
        return line.length() > 120 ? line.substring(0, 117) + "..." : line;
    }

    private static void putIfSet(Map<String, Object> into, String key, String value) {
        if (value != null && !value.isEmpty()) {
            into.put(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> objects(Object value) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    out.add((Map<String, Object>) map);
                }
            }
        }
        return out;
    }

    private static List<String> strings(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !item.toString().isBlank()) {
                    out.add(item.toString().strip());
                }
            }
        }
        return out;
    }

    private static String text(Object value, String fallback) {
        return value == null ? fallback : value.toString().strip();
    }

    private static Double number(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text.strip());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static double orElse(Double value, double fallback) {
        return value != null ? value : fallback;
    }
}
