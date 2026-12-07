package com.example.jylos.plugin.builtin.mcp;

import java.util.List;

import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.Resource;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/**
 * The guides this server offers as resources, for an agent to read before it writes a format
 * the tools handle: notes ({@code jylos://guides/notes}) and canvases ({@code jylos://guides/canvas}). Other plugins offer theirs
 * through the app ({@code PluginContext.registerMcpResource}), such as Bases' guide to a base.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class Guides {

    static final String CANVAS_URI = "jylos://guides/canvas";
    static final String NOTES_URI = "jylos://guides/notes";

    /** How a note is written: properties, links, embeds, tags, callouts…, and how the note tools take it. */
    static final String NOTES = """
            # Note syntax

            A note is a Markdown file (`.md`): CommonMark with tables, task lists, strikethrough and links
            written as plain addresses, plus the syntax of Obsidian notes below. A note written this way reads
            the same in Jylos and in Obsidian.

            ```markdown
            ---
            tags: [project, idea]
            aliases: [The plan]
            status: draft
            due: 2024-06-01
            up: "[[Projects]]"
            ---
            # Plan

            Links to [[Other note]], [[Folder/Note|shown text]], a [[Note#Heading]] and a [[Note#^block-1]].
            An embed shows the other note here: ![[Other note]]; an image, as wide as given: ![[diagram.png|300]].

            A #tag in the text, and a nested one: #project/jylos.

            > [!warning] Before publishing
            > A callout: `note`, `tip`, `warning`, `danger`, `info`, `question`, `quote`… A `-` after the
            > type (`[!info]-`) starts it folded.

            ==Highlighted==, ~~struck~~, **bold**, *italic*, `code`. %%A comment, not shown when reading.%%

            - [ ] A task
            - [x] A task done

            A paragraph that can be linked to by its block id. ^block-1

            | Column | Other |
            | --- | --- |
            | a | b |

            Inline math $e^{i\\pi} + 1 = 0$, a footnote[^1].

            [^1]: The footnote's text.
            ```

            ## Properties

            The YAML between `---` lines at the very top. Jylos reads them as YAML 1.2, as Obsidian does:
            `yes`, `no` or `10:30` are text; `true`, `12` and `1.5` a boolean and numbers; dates are written
            `2024-06-01`. A link in a property is written in quotes: `up: "[[Projects]]"`. Some names mean
            something:

            | Property | Means |
            | --- | --- |
            | `tags` | The note's tags, as a list, without `#` |
            | `aliases` | Other names the note is found and linked by |
            | `private` | `true` marks an encrypted note (the app encrypts it; do not write it by hand) |

            Other properties are free; bases and Dataview queries read them.

            ## Links

            - `[[Note]]` links by name; `[[Folder/Note]]` by path when two notes share a name. The name is
              the file's, without `.md`.
            - `[[Note|text]]` shows `text`; `[[Note#Heading]]` links to a heading, `[[Note#^id]]` to a block
              marked `^id` at the end of its paragraph or list item, `[[#Heading]]` to a heading of the same
              note.
            - `![[…]]` embeds instead of linking: a note, a section, a block, an image (`![[photo.png|300]]`,
              or `|300x200`), a canvas (`![[Board.canvas]]`, drawn as a picture of its cards) or a base
              (`![[Books.base]]`, `![[Books.base#View]]`).
            - Plain Markdown links work too: `[text](Folder/Note.md)`, `[site](https://example.org)`.

            ## Tags

            `#tag` in the text (not inside code or links) or in `tags`. Letters, digits, `_`, `-` and `/`
            for nesting (`#project/jylos` is under `#project`); a tag needs a character that is not a digit
            (`#1984` is not a tag).

            ## Blocks

            Code blocks (```` ```language ````) are shown as code. Some languages are drawn instead, by
            plugins that come on by default: `mermaid` (diagrams), `dataview` (queries) and `base` (views of
            the vault; see `jylos://guides/bases`). Math is written with KaTeX between `$…$` (inline) or
            `$$…$$` (a block).

            ## With the tools

            - `read_note` gives the note's text without its properties; the tags come apart.
            - `update_note` with a text without properties keeps the note's properties as they were. To
              change them, give the text with its properties block (`---` … `---`) at the top.
            - `create_note` takes the whole note, properties block included.
            - Write links by the note's name, as `list_notes` and `search_notes` give it.
            """;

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
                 "file": "Projects/Plan.md", "subpath": "#Goals"},
                {"id": "site", "type": "link", "x": 0, "y": 250, "width": 400, "height": 240,
                 "url": "https://jsoncanvas.org"},
                {"id": "box", "type": "group", "x": -40, "y": -60, "width": 880, "height": 600,
                 "label": "Plan", "color": "4"}
              ],
              "edges": [
                {"id": "e1", "fromNode": "idea", "fromSide": "right", "toNode": "note", "toSide": "left",
                 "label": "details"},
                {"id": "e2", "fromNode": "idea", "toNode": "site", "color": "#336699",
                 "fromEnd": "arrow"}
              ]
            }
            ```

            ## Cards (`nodes`)

            Every card has `id` (unique in the canvas), `type`, `x`, `y`, `width`, `height` and,
            optionally, `color`. By type:

            | type | holds |
            | --- | --- |
            | `text` | `text`: Markdown, with wiki-links (`[[Note]]`), tags and embeds |
            | `file` | `file`: a path in the vault (`Folder/Note.md`, `image.png`); a note shows its text, an image itself, a PDF its first page, another canvas a picture of it. Optional `subpath`: `#Heading` or `#^block` shows only that part of the note |
            | `link` | `url`: a web address; the app loads the page when the user asks |
            | `group` | `label`: a titled box around other cards (cards inside its area belong to it). Optional `background`: an image's path in the vault, and `backgroundStyle`: `cover` (fills and crops, the default), `ratio` (shows it whole) or `repeat` (tiles it) |

            ## Connections (`edges`)

            `id`, `fromNode` and `toNode` (card ids), and optionally `fromSide` / `toSide` (`top`, `right`,
            `bottom`, `left`; without them the line takes the nearest sides), `fromEnd` / `toEnd` (`arrow`
            or `none`; by default no arrow at `fromNode` and an arrow at `toNode`), `label` and `color`.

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
              connection to a card that is not there, a colour, side or end that is not one) writes nothing and
              says why. Private canvases are neither read nor changed.
            """;

    private Guides() {
    }

    static List<SyncResourceSpecification> build() {
        return List.of(text(NOTES_URI, "Note syntax",
                "How a note is written: properties, links, embeds, tags, callouts, tasks, footnotes, math, and "
                        + "how the note tools take its properties.",
                "text/markdown", NOTES),
                text(CANVAS_URI, "Canvas format",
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
