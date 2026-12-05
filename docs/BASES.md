# Bases

Español: [es/BASES.md](es/BASES.md)

The Bases plugin (`plugins-source/com/example/jylos/plugin/builtin/bases/`) draws views of the
vault's files, defined in YAML in a fenced ```` ```base ```` block or in a base file (`.base`,
see [Base files](#base-files)), as tables and lists. The
format is the one of Obsidian bases: a block written for one shows the same files in the other.
It draws in the reading view and in Live Preview; while the cursor is inside the block, Live
Preview shows its source.

````markdown
```base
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
  - type: list
    name: By author
    order: [file.name, author]
```
````

## The YAML

| Key | What it holds |
| --- | --- |
| `filters` | A statement (a formula that is true or false), or `and`, `or` or `not` over a list of statements and other filters. `not` keeps the files for which none is true. Without filters a base takes every file of the vault |
| `formulas` | Named formulas, used as `formula.name` |
| `properties` | Settings of each property; `displayName` is the column header |
| `summaries` | Named summary formulas over `values`, the column's values: `values.mean().round(3)` |
| `views` | The views, each with `type` (`table` or `list`), `name`, `filters` (added to the base's with `and`), `order` (the properties shown), `sort` (a list of `property` and `direction`, `ASC` or `DESC`), `groupBy` (`property` and `direction`), `groupOrder` (the groups shown, in order; `null` is the group without a value), `limit` and `summaries` (property to summary name) |

A base without `views` shows a table with the file name. A view without `order` shows the file
name. Rows are sorted by name unless the view sorts them; empty values go last in either
direction. `limit` applies after sorting and before grouping. With several views the block shows
tabs to switch between them; they work without scripts, so they work in the reading view too.

### Cards

`type: cards` draws a grid of cards, one a file, with the properties of `order` under its name.
The view's settings:

| Key | What it does |
| --- | --- |
| `image` | The cover's property (`note.cover`): a link to an image of the vault (`"[[photo.png]]"`), an `https://` address or a colour (`#336699`). Without it, the card has no cover |
| `imageFit` | `contain` shows the whole image; empty or anything else crops it to fill the cover |
| `imageAspectRatio` | The cover's height to its width (`1.5` = one and a half times); 1 by default |
| `cardSize` | A card's width in pixels; 200 by default |

The `kanban` and `map` types are drawn as a table with a note saying so.

## Formulas

The language takes after JavaScript expressions:
- operators `+ - * / %`, `== != < > <= >=`, `! && ||` and parentheses;
- strings in single or double quotes, numbers, `true`, `false`, `null`, lists `[1, 2]` and
  regular expressions `/a+/gi`;
- members `a.b` and `a["b"]`, indexes `list[0]`, calls `f(x)` and methods `value.f(x)`.

| Name | Is |
| --- | --- |
| `file` | The row's file |
| `note` | Its properties: `note.price`, `note["unit price"]` |
| `formula` | The base's formulas: `formula.per_star` |
| `this` | The note showing the base: `this.file.name`, `this.status` |
| any other name | A property of the row: `price` is `note.price` |

Inside `filter`, `map` and `reduce`, `value` is the element, `index` its position and `acc`
what has been accumulated; in a summary, `values` is the list of the column's values.

### Values

Properties come typed: numbers, booleans, lists, dates (`2024-03-01`, with or without a time),
and links (`"[[Note]]"`). A date with a time zone, such as the files' dates, is shown in local
time.

Dates take durations: `date + "1M"`, `today() + "7d"`, `now() - "2h"`, with units `y`, `M`,
`w`, `d`, `h`, `m`, `s` (or `year(s)`, `month(s)`…). Two dates subtracted give a duration, which
compares with another: `(file.mtime - file.ctime) > duration("1w")`. A duration times a number
must have the duration first.

### Functions

| Of | Functions |
| --- | --- |
| Global | `if`, `date`, `duration`, `now`, `today`, `number`, `list`, `link`, `file`, `image`, `icon`, `html`, `escapeHTML`, `max`, `min`, `random` |
| Any value | `isTruthy()`, `isType(type)`, `toString()`, `isEmpty()` |
| Text | `length`, `contains`, `containsAll`, `containsAny`, `startsWith`, `endsWith`, `lower`, `title`, `trim`, `replace` (text or regular expression, with `$1`), `repeat`, `reverse`, `slice`, `split(separator, n)` |
| Number | `abs`, `ceil`, `floor`, `round(digits)`, `toFixed(digits)` |
| Date | `year`, `month`, `day`, `hour`, `minute`, `second`, `millisecond`, `date()`, `time()`, `format(pattern)`, `relative()` |
| List | `length`, `contains`, `containsAll`, `containsAny`, `filter`, `map`, `reduce`, `flat`, `join`, `reverse`, `slice`, `sort`, `unique`; also `sum`, `mean`, `median`, `min`, `max` |
| File | `name`, `basename`, `path`, `folder`, `ext`, `size`, `properties`, `tags`, `links`, `backlinks`, `ctime`, `mtime`; `asLink(display)`, `hasLink(file or path)`, `hasProperty(name)`, `hasTag(tags…)` (counts nested tags), `inFolder(folder)` (counts subfolders) |
| Link | `asFile()`, `linksTo(file)` |
| Object | `keys()`, `values()`, `isEmpty()` |
| Regular expression | `matches(text)` |

`format` takes Moment.js patterns (`YYYY-MM-DD`, `D MMMM YYYY`, `HH:mm`), with month and day
names in the system's language. `relative()` writes `3 days ago` or `hace 3 días`.

### Summaries

`Average`, `Min`, `Max`, `Sum`, `Range`, `Median`, `Stddev`, `Earliest`, `Latest`, `Checked`,
`Unchecked`, `Empty`, `Filled` and `Unique`, or the name of a formula of `summaries`. A table
shows them under their column, or at the top of each group when it groups. Numbers in a summary
show two decimals at most.

## Base files

A `.base` file holds a base on its own, in the same YAML as a block (without the
```` ``` ```` lines). The vault lists it with the base icon, and it opens in its own tab:

- **View:** all its views, with tabs. The tab chosen is remembered while the app stays open.
  `this` is the base file itself.
- **Text:** the header button ("View as text" / "View as base") shows the YAML in the editor, in
  source mode, without properties or the format bar. It is saved as any note is, as written, with
  no frontmatter. Going back to the view saves the text before drawing it.
- An open base is drawn again when the vault or the file itself changes, also from outside the
  app.

A note embeds it with `![[Books.base]]` (all views) or `![[Books.base#To read]]` (that view only,
by its name, case aside). It is drawn in the reading view and in Live Preview. Here `this` is the note embedding it. A view that does not exist shows a box with the
reason.

### Editing from the tab

In a `.base` file's tab, each view has a bar:

- **Sort:** the property sorted by first and its direction; the other sorts stay after it.
- **Filter:** the view's own filter, a condition a line, all of which must hold. A filter with
  `or` or `not` is edited as text.
- **Properties:** those the view shows, among its own, those of the base's files, its formulas and
  the file fields.
- **New view:** with a name and a type (table, list or cards).

What is chosen is written into the file, in the view and key that change. The rest of the text
stays as it was, comments included. A new value is written in one line (`[a, b]`). Accepting a
dialog without changing anything leaves the file alone.

A note's property is edited from its cell or card with the pencil (✎). It is written as the
properties panel writes it, in the same format: a number, a yes/no or a list (`[a, b]`) is saved
as one. Only that property is written: the note's other properties stay as they were written,
comments included. Names, formulas, file fields, tags and private notes are not edited.

Commands (command palette and the Bases menu):

| Command | What it does |
| --- | --- |
| Bases: Create base | Creates `Untitled base.base` in the open note's folder, with a view to start from, and opens it |
| Bases: Insert base | Writes a `base` block at the cursor; with no note open, shows it to copy |
| Bases: Embed base | Picks one of the vault's bases and writes `![[path.base]]` at the cursor |
| Bases: Copy table | Copies the open base's chosen view as tab-separated text, to paste into a spreadsheet |
| Bases: Change view | Chooses the view the open base shows, and the one *Copy table* copies |

An empty tab (a new tab, or no note open) has a **New base** tile, which does what *Bases: Create
base* does.

A SQLite vault keeps no files besides notes, so it has no `.base` files: there, write a base in a
`base` block.

## Errors

YAML that does not parse, a filter that does not work out or an unknown function shows a box
with the reason in place of the view. An error in one formula shows in its cells only.

## Data

The index (`BasesIndex`) reads each note from what the app already holds: its properties through
`NoteService.properties(note)`, its tags and links from the note, and the tags and links written
in its text from a summary the storage keeps with the note (`NoteService.derived`), so a base
does not read every file each time it is drawn. A note is read again when it changes.
When the vault has a `.base` file, the index is read in the background at startup, so the first
base opened does not wait for the vault to be read; a base opened while it is read waits for that
read instead of starting another one. Private notes are left out. Attachments are files of the base too, without properties.

## Agents (MCP)

With the MCP server plugin on, agents get two tools of Bases (see [MCP.md](MCP.md)):
`query_base` runs a base (a `.base` file by its path, or a base's YAML) and returns the rows of
one of its views, each with its file and the values of the view's columns, as data and as text
(at most 100 rows unless the call asks for more, up to 1000; the total is always given);
`create_base` writes a new `.base` file from its YAML once it reads as a base, never over a
file that is there, and only in a vault of folders. They point to the guide to the format,
`jylos://guides/bases`, an MCP resource Bases offers with `registerMcpResource`. They are served through
`PluginContext.registerMcpTool`, so the MCP plugin does not need Bases' code.

## Not done yet

- The kanban and map views.
- `file.embeds` is an empty list; `icon()` shows the icon's name.

## Tests

- `BasesAcceptanceTest`: the examples of the published Bases help, each expression with the
  result the help gives (inputs and results only), with the exact number of cases pinned.
- `BasesPluginTest`: YAML, filters, sorting, groups, limits, formulas, summaries, `this` and
  the HTML, over a vault in memory.
- `BasesIndexTest`: the index over a vault on disk.
- `BasesCardsTest`: the cards view and its covers.
- `BaseYamlEditTest` and `BasesEditsTest`: what the bar writes into the YAML, the rest of the text
  untouched, and what can be edited.
- `BasesFileViewTest`: base files: the view an embed names, the view chosen in its tab, `this`
  and the table as text.

Run them with `scripts/test-plugins.sh`.
