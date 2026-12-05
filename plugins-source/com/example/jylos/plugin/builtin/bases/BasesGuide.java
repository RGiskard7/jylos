package com.example.jylos.plugin.builtin.bases;

/**
 * The guide to the format of a base that Bases offers agents as an MCP resource
 * ({@code jylos://guides/bases}): what an agent needs to write one that reads, as the plugin
 * reads it.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesGuide {

    static final String URI = "jylos://guides/bases";

    static final String TEXT = """
            # Base format (Bases)

            A base is YAML, in a `.base` file or in a ```` ```base ```` block of a note, that shows the
            vault's files as views: tables, lists or cards. It is the format of Obsidian bases.

            ```yaml
            filters:
              and:
                - file.hasTag("book")
                - 'status != "abandoned"'
            formulas:
              per_star: "(pages / rating).round(1)"
            properties:
              formula.per_star:
                displayName: Pages per star
            views:
              - type: table
                name: Books
                order: [file.name, author, pages, formula.per_star]
                sort:
                  - property: pages
                    direction: DESC
                summaries:
                  pages: Sum
              - type: cards
                name: Covers
                order: [file.name, author]
                image: note.cover
            ```

            ## Keys

            | Key | Holds |
            | --- | --- |
            | `filters` | A statement (a formula true or false), or `and`, `or`, `not` over a list of statements and other filters. Without it, every file of the vault |
            | `formulas` | Named formulas, used as `formula.name` |
            | `properties` | Per property settings; `displayName` is the column header |
            | `summaries` | Named summary formulas over `values` (the column's values) |
            | `views` | The views (below) |

            A view has `type` (`table`, `list` or `cards`), `name`, `filters` (added to the base's with
            `and`), `order` (the properties shown, in order), `sort` (a list of `property` and `direction`,
            `ASC` or `DESC`), `groupBy` (`property` and `direction`), `limit` and `summaries` (property to a
            summary: `Sum`, `Average`, `Min`, `Max`, `Range`, `Median`, `Stddev`, `Earliest`, `Latest`,
            `Checked`, `Unchecked`, `Empty`, `Filled`, `Unique`, or a formula of `summaries`).

            A `cards` view also has `image` (the cover's property: an image link `"[[photo.png]]"`, an
            `https://` address or a colour `#336699`), `imageFit` (`contain`, or empty to crop),
            `imageAspectRatio` (height to width, 1 by default) and `cardSize` (width in pixels, 200).

            Quote a statement that starts with a quote or holds `: ` or `#`, as YAML needs:
            `'status != "done"'`.

            ## Formulas

            Expressions as in JavaScript: `+ - * / %`, `== != < > <= >=`, `! && ||`, parentheses, strings in
            quotes, numbers, `true`, `false`, `null`, lists `[1, 2]`, regular expressions `/a+/i`, members
            `a.b` and `a["b c"]`, calls `f(x)` and methods `value.f(x)`.

            | Name | Is |
            | --- | --- |
            | `file` | The row's file: `file.name`, `file.path`, `file.folder`, `file.ext`, `file.size`, `file.ctime`, `file.mtime`, `file.tags`, `file.links`, `file.backlinks`, `file.properties` |
            | `note` | Its properties: `note.price`, `note["unit price"]`; a bare name (`price`) is the same |
            | `formula` | The base's formulas: `formula.per_star` |
            | `this` | The note showing the base (or the base file): `file.hasLink(this.file)` |

            Methods: of files `hasTag("a", "b")` (nested tags count), `inFolder("Reading")` (subfolders
            count), `hasLink(file)`, `hasProperty("name")`, `asLink()`; of text `contains`, `startsWith`,
            `endsWith`, `lower`, `title`, `trim`, `replace`, `split`, `slice`, `length`; of numbers `round(n)`,
            `toFixed(n)`, `abs`, `floor`, `ceil`; of dates `format("YYYY-MM-DD")`, `relative()`, `year`,
            `month`, `day`; of lists `contains`, `filter`, `map`, `reduce`, `join`, `sort`, `unique`,
            `length`, `sum`, `mean`. Global: `if(condition, then, else)`, `date("2024-01-15")`,
            `duration("7d")`, `now()`, `today()`, `number(x)`, `list(x)`, `link(path)`, `max`, `min`.

            Dates take durations: `today() + "7d"`, `file.mtime > now() - "1w"` (units `y M w d h m s`).

            ## With the tools

            - `query_base` runs a base (by its `.base` file or by its YAML) and gives the rows of one of its
              views as data: use it to check a base does what it should before writing it.
            - `create_base` writes a `.base` file from its YAML, after checking it reads, in a folder that
              exists; it never writes over a file.
            - A ```` ```base ```` block is written into a note with the note tools (`update_note`).
            """;

    private BasesGuide() {
    }
}
