package com.example.jylos.data.dao.filesystem;

import java.io.StringReader;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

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
 * Writes the properties of a note into the properties it had, changing only the text of those
 * that changed: the others stay as the user wrote them (comments, quotes, order, style, line
 * ends). A changed value is written where it was, a list written in one line ({@code [a, b]})
 * again in one line; a property taken out goes with its lines; a new one goes at the end.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class FrontmatterEdit {

    private FrontmatterEdit() {
    }

    /**
     * {@code yaml} (the properties as written, read as {@code previous}) with the properties of
     * {@code root}; {@code null} when its text cannot be followed (properties written in one
     * line, indented, repeated or read under another name): then the block is written again.
     *
     * @param block writes properties one a line, as {@code key: value} lines
     * @param flow  writes a value in one line
     */
    static String edit(String yaml, Map<String, Object> previous, Map<String, Object> root,
            Function<Map<String, Object>, String> block, Function<Object, String> flow) {
        String lineEnd = yaml.contains("\r\n") ? "\r\n" : "\n";
        Node node;
        try {
            node = new Yaml(new SafeConstructor(new LoaderOptions())).compose(new StringReader(yaml));
        } catch (YAMLException e) {
            return null;
        }
        List<NodeTuple> entries;
        if (node == null) {
            entries = List.of();
        } else if (node instanceof MappingNode mapping && mapping.getFlowStyle() != DumperOptions.FlowStyle.FLOW) {
            entries = mapping.getValue();
        } else {
            return null;
        }
        StringBuilder out = new StringBuilder();
        int cursor = 0;
        Set<String> seen = new HashSet<>();
        for (NodeTuple entry : entries) {
            if (!(entry.getKeyNode() instanceof ScalarNode key) || key.getStartMark().getColumn() != 0
                    || !seen.add(key.getValue()) || !previous.containsKey(key.getValue())) {
                return null;
            }
            String name = key.getValue();
            int keyStart = at(yaml, key.getStartMark());
            int keyEnd = at(yaml, key.getEndMark());
            int valueEnd = trimEnd(yaml, keyEnd, end(yaml, entry.getValueNode()));
            if (!root.containsKey(name)) {
                out.append(yaml, cursor, keyStart);
                cursor = afterLine(yaml, valueEnd);
            } else if (!Objects.equals(root.get(name), previous.get(name))) {
                Object value = root.get(name);
                boolean oneLine = entry.getValueNode() instanceof CollectionNode<?> collection
                        && collection.getFlowStyle() == DumperOptions.FlowStyle.FLOW
                        && (value instanceof List<?> || value instanceof Map<?, ?>);
                String written = oneLine ? ": " + flow.apply(value) : afterKey(block, value);
                out.append(yaml, cursor, keyEnd).append(written.replace("\n", lineEnd));
                cursor = valueEnd;
            }
        }
        out.append(yaml, cursor, yaml.length());
        Map<String, Object> added = new LinkedHashMap<>();
        root.forEach((key, value) -> {
            if (!previous.containsKey(key)) {
                added.put(key, value);
            }
        });
        if (!added.isEmpty()) {
            if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') {
                out.append(lineEnd);
            }
            out.append(block.apply(added).replace("\n", lineEnd));
        }
        return out.toString();
    }

    /** {@code value} as it goes after its key: {@code ": x"}, or {@code ":"} and its lines. */
    private static String afterKey(Function<Map<String, Object>, String> block, Object value) {
        Map<String, Object> one = new LinkedHashMap<>();
        one.put("x", value);
        String written = block.apply(one);
        return written.substring(1).stripTrailing();
    }

    /** Where a value really ends: a list or map written over lines ends with its last value. */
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
                end = Math.max(end, Math.max(at(text, entry.getKeyNode().getEndMark()), end(text, entry.getValueNode())));
            }
        }
        return end;
    }

    /** Back from {@code end} past the line breaks a text written over lines ({@code |}) ends with. */
    private static int trimEnd(String text, int from, int end) {
        int index = end;
        while (index > from && Character.isWhitespace(text.charAt(index - 1))) {
            index--;
        }
        return index;
    }

    /** A mark's place in the text: the reader counts code points, the text chars. */
    private static int at(String text, Mark mark) {
        int total = text.codePointCount(0, text.length());
        return text.offsetByCodePoints(0, Math.min(mark.getIndex(), total));
    }

    /** Past the line break of the line holding {@code at}. */
    private static int afterLine(String text, int at) {
        int index = at;
        while (index < text.length() && text.charAt(index) != '\n' && text.charAt(index) != '\r') {
            index++;
        }
        if (index < text.length() && text.charAt(index) == '\r') {
            index++;
        }
        if (index < text.length() && text.charAt(index) == '\n') {
            index++;
        }
        return index;
    }
}
