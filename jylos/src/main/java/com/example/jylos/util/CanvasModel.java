package com.example.jylos.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Parser for the open <a href="https://jsoncanvas.org">JSON Canvas</a> format used by
 * Obsidian {@code .canvas} files: a flat list of positioned {@code nodes} and the
 * {@code edges} connecting them.
 *
 * <p>Parsing is lenient and defensive — unknown node types and malformed entries are
 * skipped rather than failing the whole document, so a canvas authored by Obsidian (or
 * a future spec revision) still opens. This class only reads; rendering lives in
 * {@code CanvasView}.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.2.0
 */
public final class CanvasModel {

    private CanvasModel() {
    }

    /**
     * A whole canvas.
     *
     * @param nodes canvas nodes
     * @param edges connections between nodes
     */
    public record CanvasDoc(List<CanvasNode> nodes, List<CanvasEdge> edges) {
        public boolean isEmpty() {
            return nodes.isEmpty() && edges.isEmpty();
        }
    }

    /**
     * A canvas node. {@code type} is one of {@code text}, {@code file}, {@code link} or
     * {@code group}; the payload field used depends on it ({@link #text}/{@link #file}/
     * {@link #url}). Coordinates and sizes are in canvas (world) units.
     *
     * @param id unique canvas node id
     * @param type node type
     * @param x left coordinate in canvas units
     * @param y top coordinate in canvas units
     * @param width node width in canvas units
     * @param height node height in canvas units
     * @param text text-node Markdown content
     * @param file file reference for file/image nodes
     * @param url URL for link nodes
     * @param label optional display label
     * @param color optional Obsidian color token
     * @param subpath for a file node, the part of the file it shows ({@code #Heading} or
     *        {@code #^block}), or empty for the whole file
     * @param background for a group, the vault path of its background image, or empty
     * @param backgroundStyle for a group, how its background fills it: {@code cover} (the
     *        default), {@code ratio} or {@code repeat}
     */
    public record CanvasNode(String id, String type, double x, double y, double width, double height,
            String text, String file, String url, String label, String color,
            String subpath, String background, String backgroundStyle) {
    }

    /**
     * A connection between two nodes, optionally anchored to a side and labelled.
     *
     * @param id unique edge id
     * @param fromNode source node id
     * @param toNode target node id
     * @param fromSide optional source side
     * @param toSide optional target side
     * @param label optional edge label
     * @param color optional Obsidian color token
     * @param fromEnd how the edge ends at its source: {@code arrow}, or {@code none} (the default)
     * @param toEnd how the edge ends at its target: {@code none}, or {@code arrow} (the default)
     */
    public record CanvasEdge(String id, String fromNode, String toNode,
            String fromSide, String toSide, String label, String color, String fromEnd, String toEnd) {

        /** Whether an arrowhead is drawn where the edge leaves its source. */
        public boolean arrowAtStart() {
            return "arrow".equals(fromEnd);
        }

        /** Whether an arrowhead is drawn where the edge reaches its target. */
        public boolean arrowAtEnd() {
            return !"none".equals(toEnd);
        }
    }

    /**
     * Parses {@code json} into a {@link CanvasDoc}. Returns an empty document for null,
     * blank or invalid input rather than throwing.
     */
    public static CanvasDoc parse(String json) {
        JsonObject obj = parseObject(json);
        List<CanvasNode> nodes = new ArrayList<>();
        List<CanvasEdge> edges = new ArrayList<>();
        parseNodes(obj, nodes);
        parseEdges(obj, edges);
        return new CanvasDoc(nodes, edges);
    }

    /**
     * What a canvas links to, as a note's links are kept: {@code notes}, the notes its cards
     * show (their path, with the section they show) and the {@code [[links]]} of its text
     * cards; {@code files}, the other files its cards show (PDF, image, canvas…), the files
     * its text cards link to or embed, and its groups' background images. Each as written,
     * in the order of the cards.
     */
    public record Links(List<String> notes, List<String> files) {
    }

    /** The links of the canvas {@code json} (see {@link Links}); none for an invalid one. */
    public static Links linksOf(String json) {
        List<String> notes = new ArrayList<>();
        List<String> files = new ArrayList<>();
        for (CanvasNode node : parse(json).nodes()) {
            switch (node.type()) {
                case "file" -> {
                    if (node.file().isBlank()) {
                        break;
                    }
                    if (node.file().toLowerCase(Locale.ROOT).endsWith(".md")) {
                        notes.add(node.file() + node.subpath());
                    } else {
                        files.add(node.file());
                    }
                }
                case "text" -> {
                    notes.addAll(WikiLinkResolver.extractRawLinks(node.text()));
                    files.addAll(WikiLinkResolver.extractFileLinks(node.text()));
                }
                case "group" -> {
                    if (!node.background().isBlank()) {
                        files.add(node.background());
                    }
                }
                default -> {
                }
            }
        }
        return new Links(List.copyOf(notes), List.copyOf(files));
    }

    /** Parses {@code json} to a root object, or an empty object for null/blank/invalid input. */
    private static JsonObject parseObject(String json) {
        if (json == null || json.isBlank()) {
            return new JsonObject();
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            return root.isJsonObject() ? root.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    /**
     * A mutable canvas backed by its original JSON, so edits (e.g. moving a node) update
     * only the touched fields and {@link #toJson()} preserves everything else — including
     * keys this app does not understand. This is what makes saving a {@code .canvas}
     * round-trip safe with Obsidian.
     */
    public static final class Document {

        private final JsonObject root;

        private Document(JsonObject root) {
            this.root = root;
        }

        /** Parses {@code json} into an editable document (empty for null/blank/invalid). */
        public static Document parse(String json) {
            JsonObject obj = parseObject(json);
            if (!obj.has("nodes")) {
                obj.add("nodes", new JsonArray());
            }
            if (!obj.has("edges")) {
                obj.add("edges", new JsonArray());
            }
            return new Document(obj);
        }

        public List<CanvasNode> nodes() {
            List<CanvasNode> out = new ArrayList<>();
            parseNodes(root, out);
            return out;
        }

        public List<CanvasEdge> edges() {
            List<CanvasEdge> out = new ArrayList<>();
            parseEdges(root, out);
            return out;
        }

        public boolean isEmpty() {
            return nodes().isEmpty() && edges().isEmpty();
        }

        /** Updates a node's position (rounded to integers, as Obsidian stores them). */
        public void moveNode(String id, double x, double y) {
            if (id == null || !root.get("nodes").isJsonArray()) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("nodes")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    JsonObject n = el.getAsJsonObject();
                    n.addProperty("x", Math.round(x));
                    n.addProperty("y", Math.round(y));
                    return;
                }
            }
        }

        /** Adds a new text node and returns its generated id. */
        public String addTextNode(double x, double y, double width, double height, String text) {
            JsonObject n = newNode("text", x, y, width, height);
            n.addProperty("text", text == null ? "" : text);
            root.getAsJsonArray("nodes").add(n);
            return n.get("id").getAsString();
        }

        /** Adds a new link (URL) node and returns its generated id. */
        public String addLinkNode(double x, double y, double width, double height, String url) {
            JsonObject n = newNode("link", x, y, width, height);
            n.addProperty("url", url == null ? "" : url);
            root.getAsJsonArray("nodes").add(n);
            return n.get("id").getAsString();
        }

        /** Adds a new file node and returns its generated id. */
        public String addFileNode(double x, double y, double width, double height, String file) {
            JsonObject n = newNode("file", x, y, width, height);
            n.addProperty("file", file == null ? "" : file);
            root.getAsJsonArray("nodes").add(n);
            return n.get("id").getAsString();
        }

        /** Adds a new group node (labelled rectangle) and returns its generated id. */
        public String addGroupNode(double x, double y, double width, double height, String label) {
            JsonObject n = newNode("group", x, y, width, height);
            if (label != null && !label.isEmpty()) {
                n.addProperty("label", label);
            }
            root.getAsJsonArray("nodes").add(n);
            return n.get("id").getAsString();
        }

        /** Builds a node object with a fresh id and the common geometry fields. */
        private JsonObject newNode(String type, double x, double y, double width, double height) {
            JsonObject n = new JsonObject();
            n.addProperty("id", newId());
            n.addProperty("type", type);
            n.addProperty("x", Math.round(x));
            n.addProperty("y", Math.round(y));
            n.addProperty("width", Math.round(width));
            n.addProperty("height", Math.round(height));
            return n;
        }

        /** Updates a node's size (rounded to integers, as Obsidian stores them). */
        public void resizeNode(String id, double width, double height) {
            forNode(id, n -> {
                n.addProperty("width", Math.round(width));
                n.addProperty("height", Math.round(height));
            });
        }

        /** Sets (or clears, when {@code color} is null/blank) a node's color. */
        public void setNodeColor(String id, String color) {
            forNode(id, n -> applyColorProperty(n, color));
        }

        /** Sets (or clears, when {@code color} is null/blank) an edge's color. */
        public void setEdgeColor(String id, String color) {
            if (id == null || !root.get("edges").isJsonArray()) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("edges")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    applyColorProperty(el.getAsJsonObject(), color);
                    return;
                }
            }
        }

        /** Sets (or clears, when {@code label} is null/blank) an edge label. */
        public void setEdgeLabel(String id, String label) {
            if (id == null || !root.get("edges").isJsonArray()) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("edges")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    JsonObject edge = el.getAsJsonObject();
                    if (label == null || label.isBlank()) {
                        edge.remove("label");
                    } else {
                        edge.addProperty("label", label);
                    }
                    return;
                }
            }
        }

        /**
         * Sets whether an edge has an arrowhead at its source and at its target, writing only
         * what differs from the default (no arrow at the source, an arrow at the target).
         */
        public void setEdgeEnds(String id, boolean arrowAtStart, boolean arrowAtEnd) {
            if (id == null || !root.get("edges").isJsonArray()) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("edges")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    JsonObject edge = el.getAsJsonObject();
                    if (arrowAtStart) {
                        edge.addProperty("fromEnd", "arrow");
                    } else {
                        edge.remove("fromEnd");
                    }
                    if (arrowAtEnd) {
                        edge.remove("toEnd");
                    } else {
                        edge.addProperty("toEnd", "none");
                    }
                    return;
                }
            }
        }

        private static void applyColorProperty(JsonObject o, String color) {
            if (color == null || color.isBlank()) {
                o.remove("color");
            } else {
                o.addProperty("color", color);
            }
        }

        /** Applies {@code action} to the node object with the given id, if present. */
        private void forNode(String id, Consumer<JsonObject> action) {
            if (id == null || !root.get("nodes").isJsonArray()) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("nodes")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    action.accept(el.getAsJsonObject());
                    return;
                }
            }
        }

        /** Sets (or clears, when {@code label} is null/blank) a node's label (e.g. a group). */
        public void setNodeLabel(String id, String label) {
            forNode(id, n -> {
                if (label == null || label.isBlank()) {
                    n.remove("label");
                } else {
                    n.addProperty("label", label);
                }
            });
        }

        /** Sets (or clears, when blank) the part of its file a file node shows: {@code #Heading} or {@code #^block}. */
        /** Points the file card {@code id} to {@code file} (a vault path), keeping what it shows of it. */
        public void setNodeFile(String id, String file) {
            forNode(id, n -> n.addProperty("file", file == null ? "" : file));
        }

        public void setNodeSubpath(String id, String subpath) {
            forNode(id, n -> setOrRemove(n, "subpath", subpath));
        }

        /**
         * Sets a group's background image and how it fills the group ({@code cover},
         * {@code ratio} or {@code repeat}; blank for the default); a blank path clears both.
         */
        public void setGroupBackground(String id, String path, String style) {
            forNode(id, n -> {
                boolean none = path == null || path.isBlank();
                setOrRemove(n, "background", path);
                setOrRemove(n, "backgroundStyle", none ? null : style);
            });
        }

        private static void setOrRemove(JsonObject o, String key, String value) {
            if (value == null || value.isBlank()) {
                o.remove(key);
            } else {
                o.addProperty(key, value);
            }
        }

        /**
         * Turns the text card {@code id} into a card of the file {@code fileRef}, keeping its id
         * (so its connections), place, size and colour.
         *
         * @return whether a text card with that id was there
         */
        public boolean convertToFile(String id, String fileRef) {
            boolean[] done = {false};
            forNode(id, n -> {
                if ("text".equals(str(n, "type"))) {
                    n.addProperty("type", "file");
                    n.remove("text");
                    n.addProperty("file", fileRef);
                    done[0] = true;
                }
            });
            return done[0];
        }

        /** Updates the {@code text} of a text node. */
        public void setNodeText(String id, String text) {
            if (id == null) {
                return;
            }
            for (JsonElement el : root.getAsJsonArray("nodes")) {
                if (el.isJsonObject() && id.equals(str(el.getAsJsonObject(), "id"))) {
                    el.getAsJsonObject().addProperty("text", text == null ? "" : text);
                    return;
                }
            }
        }

        /**
         * Adds an edge between two nodes (optionally anchored to a side) and returns its id.
         * Blank sides are omitted so Obsidian falls back to its automatic anchoring.
         */
        public String addEdge(String fromNode, String fromSide, String toNode, String toSide) {
            JsonObject e = new JsonObject();
            String id = newId();
            e.addProperty("id", id);
            e.addProperty("fromNode", fromNode);
            if (fromSide != null && !fromSide.isEmpty()) {
                e.addProperty("fromSide", fromSide);
            }
            e.addProperty("toNode", toNode);
            if (toSide != null && !toSide.isEmpty()) {
                e.addProperty("toSide", toSide);
            }
            root.getAsJsonArray("edges").add(e);
            return id;
        }

        /** Removes a single edge by id. */
        public void removeEdge(String id) {
            if (id == null) {
                return;
            }
            root.add("edges", filtered(root.getAsJsonArray("edges"), o -> !id.equals(str(o, "id"))));
        }

        /**
         * Puts the cards {@code ids} over the others: last in the file, in the order they had.
         * Each card moves whole; whether anything changed.
         */
        public boolean bringToFront(Collection<String> ids) {
            return restack(ids, true);
        }

        /**
         * Puts the cards {@code ids} under the others: first in the file, in the order they had.
         * Each card moves whole; whether anything changed.
         */
        public boolean sendToBack(Collection<String> ids) {
            return restack(ids, false);
        }

        private boolean restack(Collection<String> ids, boolean toFront) {
            if (ids == null || ids.isEmpty() || !root.has("nodes") || !root.get("nodes").isJsonArray()) {
                return false;
            }
            JsonArray nodes = root.getAsJsonArray("nodes");
            JsonArray moving = new JsonArray();
            JsonArray staying = new JsonArray();
            for (JsonElement el : nodes) {
                boolean picked = el.isJsonObject() && ids.contains(str(el.getAsJsonObject(), "id"));
                (picked ? moving : staying).add(el);
            }
            JsonArray restacked = new JsonArray();
            restacked.addAll(toFront ? staying : moving);
            restacked.addAll(toFront ? moving : staying);
            if (restacked.equals(nodes)) {
                return false;
            }
            root.add("nodes", restacked);
            return true;
        }

        /** Removes a node and every edge attached to it. */
        public void removeNode(String id) {
            if (id == null) {
                return;
            }
            root.add("nodes", filtered(root.getAsJsonArray("nodes"),
                    o -> !id.equals(str(o, "id"))));
            root.add("edges", filtered(root.getAsJsonArray("edges"),
                    o -> !id.equals(str(o, "fromNode")) && !id.equals(str(o, "toNode"))));
        }

        /**
         * The cards {@code ids} and the edges between them, as a canvas JSON fragment to paste
         * later (also in another canvas). Every field of each card and edge is copied as is.
         */
        public String copyFragment(Collection<String> ids) {
            Set<String> wanted = new HashSet<>(ids);
            JsonObject fragment = new JsonObject();
            fragment.add("nodes", filtered(root.getAsJsonArray("nodes"), o -> wanted.contains(str(o, "id"))).deepCopy());
            fragment.add("edges", filtered(root.getAsJsonArray("edges"),
                    o -> wanted.contains(str(o, "fromNode")) && wanted.contains(str(o, "toNode"))).deepCopy());
            return fragment.toString();
        }

        /**
         * Adds the cards of a fragment from {@link #copyFragment} moved by {@code (dx, dy)}, with
         * new ids, and the edges between them reconnected to the new cards.
         *
         * @return the ids of the new cards, in the fragment's order; empty when {@code json} is
         *         not a fragment with cards (nothing is added then)
         */
        public List<String> pasteFragment(String json, double dx, double dy) {
            JsonObject fragment = json == null ? null : parseObject(json);
            if (fragment == null || !fragment.has("nodes") || !fragment.get("nodes").isJsonArray()) {
                return List.of();
            }
            Map<String, String> newIds = new LinkedHashMap<>();
            List<JsonObject> cards = new ArrayList<>();
            for (JsonElement el : fragment.getAsJsonArray("nodes")) {
                if (!el.isJsonObject() || str(el.getAsJsonObject(), "id").isEmpty()) {
                    continue;
                }
                JsonObject card = el.getAsJsonObject().deepCopy();
                String id = newId();
                newIds.put(str(card, "id"), id);
                card.addProperty("id", id);
                card.addProperty("x", Math.round(num(card, "x") + dx));
                card.addProperty("y", Math.round(num(card, "y") + dy));
                cards.add(card);
            }
            if (cards.isEmpty()) {
                return List.of();
            }
            cards.forEach(root.getAsJsonArray("nodes")::add);
            if (fragment.has("edges") && fragment.get("edges").isJsonArray()) {
                for (JsonElement el : fragment.getAsJsonArray("edges")) {
                    if (!el.isJsonObject()) {
                        continue;
                    }
                    JsonObject edge = el.getAsJsonObject().deepCopy();
                    String from = newIds.get(str(edge, "fromNode"));
                    String to = newIds.get(str(edge, "toNode"));
                    if (from != null && to != null) {
                        edge.addProperty("id", newId());
                        edge.addProperty("fromNode", from);
                        edge.addProperty("toNode", to);
                        root.getAsJsonArray("edges").add(edge);
                    }
                }
            }
            return List.copyOf(newIds.values());
        }

        /** Returns a new array keeping only the object elements that satisfy {@code keep}. */
        private static JsonArray filtered(JsonArray array, Predicate<JsonObject> keep) {
            JsonArray out = new JsonArray();
            for (JsonElement el : array) {
                if (el.isJsonObject() && keep.test(el.getAsJsonObject())) {
                    out.add(el);
                }
            }
            return out;
        }

        private static String newId() {
            return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }

        /** Replaces the whole document from JSON while keeping this mutable wrapper instance alive. */
        public void replaceWith(String json) {
            JsonObject parsed = parseObject(json);
            root.entrySet().removeIf(entry -> true);
            for (var entry : parsed.entrySet()) {
                root.add(entry.getKey(), entry.getValue());
            }
            if (!root.has("nodes")) {
                root.add("nodes", new JsonArray());
            }
            if (!root.has("edges")) {
                root.add("edges", new JsonArray());
            }
        }

        /** Serializes the canvas back to pretty-printed JSON, preserving unknown fields. */
        public String toJson() {
            return new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root);
        }
    }

    private static void parseNodes(JsonObject obj, List<CanvasNode> out) {
        if (!obj.has("nodes") || !obj.get("nodes").isJsonArray()) {
            return;
        }
        for (JsonElement el : obj.getAsJsonArray("nodes")) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject n = el.getAsJsonObject();
            String id = str(n, "id");
            if (id.isEmpty()) {
                continue;
            }
            out.add(new CanvasNode(
                    id,
                    str(n, "type"),
                    num(n, "x"), num(n, "y"),
                    num(n, "width"), num(n, "height"),
                    str(n, "text"), str(n, "file"), str(n, "url"),
                    str(n, "label"), str(n, "color"),
                    str(n, "subpath"), str(n, "background"), str(n, "backgroundStyle")));
        }
    }

    private static void parseEdges(JsonObject obj, List<CanvasEdge> out) {
        if (!obj.has("edges") || !obj.get("edges").isJsonArray()) {
            return;
        }
        for (JsonElement el : obj.getAsJsonArray("edges")) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject e = el.getAsJsonObject();
            String from = str(e, "fromNode");
            String to = str(e, "toNode");
            if (from.isEmpty() || to.isEmpty()) {
                continue;
            }
            out.add(new CanvasEdge(
                    str(e, "id"), from, to,
                    str(e, "fromSide"), str(e, "toSide"),
                    str(e, "label"), str(e, "color"),
                    str(e, "fromEnd"), str(e, "toEnd")));
        }
    }

    /** Reads a string member, returning "" when absent or not a primitive. */
    private static String str(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsString() : "";
    }

    /** Reads a numeric member, returning 0 when absent or not a number. */
    private static double num(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        try {
            return el != null && el.isJsonPrimitive() ? el.getAsDouble() : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
