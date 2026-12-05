package com.example.jylos.plugin.builtin.mcp;

import java.util.List;

import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.Resource;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/**
 * The guides this server offers as resources, for an agent to read before it writes a format
 * the tools handle: today the canvas ({@code jylos://guides/canvas}). Other plugins offer theirs
 * through the app ({@code PluginContext.registerMcpResource}), such as Bases' guide to a base.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class Guides {

    static final String CANVAS_URI = "jylos://guides/canvas";

    /** How a canvas is written, and how the canvas tools take it. */
    static final String CANVAS = """
            # Canvas format (JSON Canvas)

            A canvas is a `.canvas` file: the open JSON Canvas format (version 1.0, the one Obsidian uses) with
            two lists, `nodes` (the cards) and `edges` (the connections between them). Coordinates are in
            pixels, `x` grows to the right and `y` downwards; a card's `x`/`y` is its top-left corner.

            ```json
            {
              "nodes": [
                {"id": "idea", "type": "text", "x": 0, "y": 0, "width": 300, "height": 150,
                 "text": "## Idea\\nA card holds **Markdown**."},
                {"id": "note", "type": "file", "x": 400, "y": 0, "width": 400, "height": 300,
                 "file": "Projects/Plan.md"},
                {"id": "site", "type": "link", "x": 0, "y": 250, "width": 400, "height": 240,
                 "url": "https://jsoncanvas.org"},
                {"id": "box", "type": "group", "x": -40, "y": -60, "width": 880, "height": 600,
                 "label": "Plan", "color": "4"}
              ],
              "edges": [
                {"id": "e1", "fromNode": "idea", "fromSide": "right", "toNode": "note", "toSide": "left",
                 "label": "details"},
                {"id": "e2", "fromNode": "idea", "toNode": "site", "color": "#336699"}
              ]
            }
            ```

            ## Cards (`nodes`)

            Every card has `id` (unique in the canvas), `type`, `x`, `y`, `width`, `height` and,
            optionally, `color`. By type:

            | type | holds |
            | --- | --- |
            | `text` | `text`: Markdown, with wiki-links (`[[Note]]`), tags and embeds |
            | `file` | `file`: a path in the vault (`Folder/Note.md`, `image.png`); a note shows its text, an image itself |
            | `link` | `url`: a web address |
            | `group` | `label`: a titled box around other cards (cards inside its area belong to it) |

            ## Connections (`edges`)

            `id`, `fromNode` and `toNode` (card ids), and optionally `fromSide` / `toSide` (`top`, `right`,
            `bottom`, `left`; without them the line takes the nearest sides), `label` and `color`.

            ## Colours

            `"1"` red, `"2"` orange, `"3"` yellow, `"4"` green, `"5"` cyan, `"6"` purple, or a hex colour
            `"#rrggbb"`.

            ## With the tools

            - `read_canvas` gives the cards and connections with their ids: read before changing.
            - `create_canvas` and `add_to_canvas` take `nodes` and `edges` as above, with two differences:
              a card's `id` is made for it, and a card without `x`/`y` is placed in a row below what the
              canvas has. Give a card a `ref` (any name) to connect it in the same call:
              `"edges": [{"from": "a-ref-or-an-id", "to": "other"}]`.
            - `update_canvas_node` changes a card's text, label, colour, position or size.
            - `remove_from_canvas` takes cards (with their connections) and connections out.
            - Whatever else the file has, also keys Jylos does not know, is kept. A call with a mistake (a
              connection to a card that is not there, a colour or side that is not one) writes nothing and
              says why. Private canvases are neither read nor changed.
            """;

    private Guides() {
    }

    static List<SyncResourceSpecification> build() {
        return List.of(text(CANVAS_URI, "Canvas format",
                "How a canvas (.canvas, JSON Canvas) is written: cards, connections, colours, and how the canvas "
                        + "tools take them.",
                "text/markdown", CANVAS));
    }

    /** A resource whose content is {@code text}. */
    static SyncResourceSpecification text(String uri, String name, String description, String mimeType,
            String text) {
        Resource resource = Resource.builder().uri(uri).name(name).description(description).mimeType(mimeType)
                .build();
        return new SyncResourceSpecification(resource,
                (exchange, request) -> new ReadResourceResult(List.of(new TextResourceContents(uri, mimeType, text))));
    }
}
