package com.example.jylos.plugin.builtin.bases;

import java.io.StringReader;
import java.util.List;
import java.util.Map;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.Mark;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.CollectionNode;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

/**
 * Writes a change made from a base's view into its YAML, where it goes, leaving the rest of the
 * text as it was written: comments, quotes, order and spacing of every other key and view.
 *
 * <p>The text is read for where each key and value is, and only the characters of the one
 * changed are replaced; a new value is written in one line ({@code [a, b]},
 * {@code {property: x, direction: ASC}}), which any reader of YAML reads as the block form.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BaseYamlEdit {

    private BaseYamlEdit() {
    }

    /**
     * Sets {@code key} of the view at {@code view} to {@code value}, or takes it out when
     * {@code value} is {@code null}.
     *
     * @throws BasesException when the base does not read or has no such view
     */
    static String setViewKey(String yaml, int view, String key, Object value) {
        String text = yaml == null ? "" : yaml;
        MappingNode mapping = view(text, view);
        String lineEnd = lineEnd(text);
        NodeTuple found = null;
        int foundAt = -1;
        List<NodeTuple> entries = mapping.getValue();
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).getKeyNode() instanceof ScalarNode scalar && scalar.getValue().equals(key)) {
                found = entries.get(i);
                foundAt = i;
                break;
            }
        }
        boolean oneLine = mapping.getFlowStyle() == DumperOptions.FlowStyle.FLOW;
        if (value == null) {
            if (found == null) {
                return text;
            }
            int keyStart = at(text, found.getKeyNode().getStartMark());
            int valueEnd = end(text, found);
            if (oneLine) {
                if (foundAt > 0) {
                    int previousEnd = end(text, entries.get(foundAt - 1));
                    return text.substring(0, previousEnd) + text.substring(valueEnd);
                }
                int next = foundAt + 1 < entries.size()
                        ? at(text, entries.get(foundAt + 1).getKeyNode().getStartMark())
                        : valueEnd;
                return text.substring(0, keyStart) + text.substring(next);
            }
            return text.substring(0, lineStart(text, keyStart)) + text.substring(afterLine(text, valueEnd));
        }
        String written = flow(value);
        if (found != null) {
            int keyEnd = at(text, found.getKeyNode().getEndMark());
            return text.substring(0, keyEnd) + ": " + written + text.substring(end(text, found));
        }
        if (oneLine) {
            int close = at(text, mapping.getEndMark()) - 1;
            return text.substring(0, close) + (entries.isEmpty() ? "" : ", ") + key + ": " + written
                    + text.substring(close);
        }
        int column = entries.isEmpty() ? mapping.getStartMark().getColumn()
                : entries.get(0).getKeyNode().getStartMark().getColumn();
        return insertLine(text, endOfLine(text, end(text, mapping)), " ".repeat(column) + key + ": " + written,
                lineEnd);
    }

    /**
     * Adds {@code view} after the base's last view, written as they are (one per line, or all in
     * one line); a base without views gets them.
     *
     * @throws BasesException when the base does not read
     */
    static String addView(String yaml, Map<String, Object> view) {
        String text = yaml == null ? "" : yaml;
        String lineEnd = lineEnd(text);
        Node root = compose(text);
        if (root == null) {
            return text + (text.isEmpty() || text.endsWith("\n") ? "" : lineEnd) + "views:" + lineEnd
                    + block(view, 2, 4, lineEnd) + lineEnd;
        }
        if (!(root instanceof MappingNode mapping)) {
            throw new BasesException("The base is not a map of settings.");
        }
        NodeTuple views = null;
        for (NodeTuple entry : mapping.getValue()) {
            if (entry.getKeyNode() instanceof ScalarNode scalar && scalar.getValue().equals("views")) {
                views = entry;
            }
        }
        if (views == null) {
            return text + (text.isEmpty() || text.endsWith("\n") ? "" : lineEnd) + "views:" + lineEnd
                    + block(view, 2, 4, lineEnd) + lineEnd;
        }
        if (!(views.getValueNode() instanceof SequenceNode list)) {
            int keyEnd = at(text, views.getKeyNode().getEndMark());
            return text.substring(0, keyEnd) + ":" + lineEnd + block(view, 2, 4, lineEnd)
                    + text.substring(end(text, views));
        }
        if (list.getFlowStyle() == DumperOptions.FlowStyle.FLOW) {
            int close = at(text, list.getEndMark()) - 1;
            return text.substring(0, close) + (list.getValue().isEmpty() ? "" : ", ") + flow(view)
                    + text.substring(close);
        }
        int dash = list.getStartMark().getColumn();
        int keys = dash + 2;
        if (!list.getValue().isEmpty() && list.getValue().get(0) instanceof MappingNode first
                && first.getFlowStyle() != DumperOptions.FlowStyle.FLOW) {
            keys = first.getStartMark().getColumn();
        }
        return insertLine(text, endOfLine(text, end(text, list)), block(view, dash, keys, lineEnd), lineEnd);
    }

    /** {@code view} written one key a line: {@code - first: …} at {@code dash}, the rest at {@code keys}. */
    private static String block(Map<String, Object> view, int dash, int keys, String lineEnd) {
        StringBuilder out = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, Object> entry : view.entrySet()) {
            if (first) {
                out.append(" ".repeat(dash)).append("- ");
                first = false;
            } else {
                out.append(lineEnd).append(" ".repeat(keys));
            }
            out.append(entry.getKey()).append(": ").append(flow(entry.getValue()));
        }
        return out.toString();
    }

    /** Writes {@code line} as a line of its own at {@code at}, the end of a line (or of the text). */
    private static String insertLine(String text, int at, String line, String lineEnd) {
        if (at >= text.length()) {
            return text + (text.isEmpty() || text.endsWith("\n") ? "" : lineEnd) + line + lineEnd;
        }
        return text.substring(0, at) + lineEnd + line + text.substring(at);
    }

    private static MappingNode view(String text, int index) {
        Node root = compose(text);
        if (root instanceof MappingNode mapping) {
            for (NodeTuple entry : mapping.getValue()) {
                if (entry.getKeyNode() instanceof ScalarNode scalar && scalar.getValue().equals("views")
                        && entry.getValueNode() instanceof SequenceNode views) {
                    if (index >= 0 && index < views.getValue().size()
                            && views.getValue().get(index) instanceof MappingNode view) {
                        return view;
                    }
                }
            }
        }
        throw new BasesException("The base has no view " + (index + 1) + ".");
    }

    private static Node compose(String text) {
        try {
            return new Yaml(new SafeConstructor(new LoaderOptions())).compose(new StringReader(text));
        } catch (YAMLException e) {
            String message = e.getMessage() == null ? "" : e.getMessage().lines().findFirst().orElse("");
            throw new BasesException("The base is not valid YAML: " + message);
        }
    }

    /** A value in one line of YAML. */
    static String flow(Object value) {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.FLOW);
        options.setWidth(Integer.MAX_VALUE);
        options.setSplitLines(false);
        return new Yaml(options).dump(value).stripTrailing();
    }

    /** Where an entry's value really ends: a list or map written over lines ends with its last value. */
    private static int end(String text, NodeTuple entry) {
        return Math.max(at(text, entry.getKeyNode().getEndMark()), end(text, entry.getValueNode()));
    }

    private static int end(String text, Node node) {
        if (!(node instanceof CollectionNode<?> collection)
                || collection.getFlowStyle() == DumperOptions.FlowStyle.FLOW) {
            return at(text, node.getEndMark());
        }
        int end = at(text, node.getStartMark());
        if (node instanceof SequenceNode list) {
            for (Node item : list.getValue()) {
                end = Math.max(end, end(text, item));
            }
        } else if (node instanceof MappingNode mapping) {
            for (NodeTuple entry : mapping.getValue()) {
                end = Math.max(end, end(text, entry));
            }
        }
        return end;
    }

    /** A mark's place in the text: the reader counts code points, the text chars. */
    private static int at(String text, Mark mark) {
        int points = mark.getIndex();
        int total = text.codePointCount(0, text.length());
        return text.offsetByCodePoints(0, Math.min(points, total));
    }

    private static int lineStart(String text, int at) {
        int line = text.lastIndexOf('\n', at - 1);
        return line + 1;
    }

    /** Where the line holding {@code at} ends, before its line break (after a comment on it). */
    private static int endOfLine(String text, int at) {
        int index = at;
        while (index < text.length() && text.charAt(index) != '\n' && text.charAt(index) != '\r') {
            index++;
        }
        return index;
    }

    /** Past the line break of the line holding {@code at}. */
    private static int afterLine(String text, int at) {
        int index = endOfLine(text, at);
        if (index < text.length() && text.charAt(index) == '\r') {
            index++;
        }
        if (index < text.length() && text.charAt(index) == '\n') {
            index++;
        }
        return index;
    }

    private static String lineEnd(String text) {
        return text.contains("\r\n") ? "\r\n" : "\n";
    }
}
