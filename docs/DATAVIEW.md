# Dataview plugin

Español: [es/DATAVIEW.md](es/DATAVIEW.md)

Query your notes' metadata from inside a note. Write a fenced <code>```dataview</code>
block and the **note preview** replaces it with the query result.

````markdown
```dataview
TABLE rating AS "Score", file.mtime AS "Updated"
FROM #book AND -"archive"
WHERE rating >= 4
SORT rating DESC
LIMIT 10
```
````

The plugin ships in `plugins-source/com/example/jylos/plugin/builtin/dataview/` and is built by
`scripts/build-plugins.sh` into `jylos/plugins/DataviewPlugin.jar`.

## Where results appear

Results render in **both** the reading-mode preview and the editor's Live Preview. While
the cursor is inside a block it reverts to its source so the query can be edited — the
same reveal-on-edit rule Live Preview applies to tables and images.

The two surfaces run the same parser, engine and renderer (`DataviewRunner`), so a query
cannot produce a different table depending on whether the note is being read or edited.

`dataviewjs` blocks are **not** supported — arbitrary JavaScript queries would need a
scripting surface the host does not expose, and would mean executing code out of note
content. Such a block renders an explanatory notice rather than failing silently.

## Metadata sources

| Source | Syntax |
|--------|--------|
| YAML frontmatter | `rating: 5`, `tags: [book, scifi]`, block lists |
| Inline field (own line) | `status:: read` |
| Inline field (bracketed) | `… [due:: 2026-03-01]` or `(due:: 2026-03-01)` |
| Tags | `#book` in the body, or a frontmatter `tags`/`tag` field |
| Tasks | `- [ ] text` / `- [x] text` |

Field names match case-insensitively, and `-`, `_` and spaces are equivalent: `due-date`,
`Due Date` and `due_date` are the same field. Other punctuation is dropped and names may use
any alphabet or emoji (`[This is a Test.:: 1]` is `this-is-a-test`). A bracketed field may
hold brackets (`[key:: [value]]`), and `\]` escapes one.

Values are typed automatically: numbers, `true`/`false`, `"quoted text"`, dates, durations
(`2 hours`), `[[links]]` and `#tags`. Several of those separated by commas are a list
(`1, 2, "three"`, or `[[a]],` with a trailing comma); anything else stays the text written,
commas included (`city:: Madrid, Spain`). In frontmatter, `tag: a b` and `tag: a, b` are two
tags each.

Fenced code blocks are skipped when scanning a note, so a `#comment` or a `::` inside a
code sample is not mistaken for metadata.

### Implicit `file` fields

`file.name` · `file.path` · `file.folder` · `file.link` · `file.size` · `file.ctime` ·
`file.cday` · `file.mtime` · `file.mday` · `file.tags` · `file.etags` · `file.outlinks` ·
`file.inlinks` · `file.tasks` · `file.starred` · `file.pinned` · `file.ext` · `file.aliases` ·
`file.day` · `file.frontmatter`

`file.day` is the note's `date` property, or else a date in its name (`2024-03-17 Sunday`,
`20240317`). `file.frontmatter` holds the properties alone, with their names as written.

`this` refers to the note holding the query, e.g. `this.file.name`.

## Query types

| Form | Result |
|------|--------|
| `TABLE expr, expr AS "Name"` | A table, with an implicit link column first |
| `LIST [expr]` | A bullet list of links, or of the given expression |
| `TASK` | Checklist items, grouped by their note |
| `CALENDAR date` | A month calendar with a dot on each note's `date`, linked to the note |

`WITHOUT ID` drops the implicit link column: `TABLE WITHOUT ID rating`.

`CALENDAR file.cday FROM #journal` opens on the current month; the arrows go to the other
months that have notes (months with none are skipped). Weeks start on Monday, as in the
Calendar plugin, and a dot shows the note's name on hover.

In a `TASK` query the task's own fields resolve first: `text`, `completed`, `checked`,
`fullyCompleted` (it and every subtask done), `status`, `line`, `section` (a link to the
heading it is under), `tags`, `outlinks`, `children`, `parent` (the line of the item it is
nested under), `blockId`, `annotated`, plus its inline fields and date emojis: 📅 `due`,
✅ `completion`, ➕ `created`, 🛫 `start`, ⏳ `scheduled`.

A matching task shows with its subtasks and notes nested under it, and a matching subtask
of a matching task is not listed twice. Its checkbox ticks or unticks the task in its note,
in the reading view and in Live Preview: only the character in the brackets changes, and
only if the line is still that task. A note open with unsaved edits is kept with a warning,
not overwritten. `file.lists` has every list item of a note, tasks
included, with the same fields.

## FROM

| Source | Selects |
|--------|---------|
| `#tag` | Pages with that tag — hierarchical, so `#project` also matches `#project/active` |
| `"folder"` | Pages in that folder (including nested paths) |
| `[[Note]]` | Pages that link **to** `Note` |
| `outgoing([[Note]])` | Pages `Note` links to |
| `incoming([[Note]])` | Same as `[[Note]]` |
| `csv("data/books.csv")` | The rows of a CSV file in the vault folder: the first line names the columns. Only on its own, and not in a vault kept in a database |

Combine with `AND` / `OR` (also `&` / `|`), negate with `-`, `!` or `NOT`, group with
parentheses. `AND` and `OR` bind equally and read left to right, so `#a OR #b AND #c` means
`(#a OR #b) AND #c`; use parentheses to say otherwise:

```
FROM (#book OR #article) AND -"archive"
```

`FROM [[]]` means "this note".

## Clauses

| Clause | Notes |
|--------|-------|
| `WHERE expr` | May be repeated; all conditions must hold |
| `SORT expr [ASC\|DESC]` | Several keys, comma-separated |
| `GROUP BY expr [AS name]` | Renders one section per group |
| `FLATTEN list AS name` | One row per element; applied **before** `WHERE` |
| `LIMIT n` | Caps rows, or groups when grouped |

Clauses may appear in any order after the projection.

## Expressions

Operators: `+ - * / %`, `= != > >= < <=`, `AND OR NOT` (`& | !`, `&& ||`). `AND` and `OR`
bind equally and read left to right: `a OR b AND c` is `(a OR b) AND c`. A text times a
number repeats it (`"ab" * 2` is `"abab"`), and `"text"[0]` is its first character.

`AND` and `OR` short-circuit, so `field AND length(field) > 0` is safe on pages that lack
the field. Comparisons are total: comparing a string to a date, or a missing field to a
number, yields a defined result rather than dropping the row with an error.

Literals: numbers, `"strings"`, `true`/`false`/`null`, `[[links]]`, `#tags`, lists
(`[1, 2]`) and objects (`{a: 1}`). `today`, `now`, `tomorrow` and `yesterday` are built in.

Names may contain letters of any alphabet, digits, `_`, `-` and emoji: `time-played` is one
field, while `time - played`, with spaces, is a subtraction.

In a string, a backslash escapes a quote (`"say \"hi\""`) or itself (`"\\"`); before any
other character it stays, so `"\d+"` is the regular expression `\d+`.

### Functions as values

`(x) => expression` is a function, for the functions that take one: `map(list, f)`,
`filter(list, f)`, `reduce(list, f)` (also `reduce(list, "+")`), `sort(list, key)`,
`minby(list, key)`, `maxby(list, key)`, and `any`, `all` and `none` as `any(list, test)`. It
sees the fields of the note, and can take several arguments or none: `(a, b) => a + b`,
`() => 1`.

```
TABLE map(file.tasks, (t) => t.text) AS "Tasks"
WHERE any(file.tasks, (t) => !t.completed)
```

### Dates and durations

A date can be written without quotes inside `date(…)`: `date(2021-01-14)`,
`date(2021-01-14T09:30)` or `date(2021-01)`, the first of that month. A time zone after the
seconds (`Z`, `+02:00`, `[Europe/Madrid]`) keeps the clock time written. `date(…)` also
takes `today`, `now`, `yesterday`, `tomorrow`, and the start or end of this week, month or
year: `sow`/`eow`, `som`/`eom`, `soy`/`eoy` (or `start-of-week`, `end-of-month`, …). A date's
parts are `.year`, `.month`, `.day`, `.hour`, `.minute`, `.second`, `.millisecond`,
`.weekday` (1 is Monday), `.week` and `.weekyear`.

A duration can be written without quotes too: `dur(1 week)`, `dur(4h15m)`.

A duration keeps the units it was written in, and is added to a date by the calendar:
`date(2026-01-31) + dur(1 month)` is February 28. Subtracting two dates gives the duration
between them, with its parts: `(date(today) - file.cday).years`. A duration reads as words
(`2 days, 6 minutes`); `durationformat(dur, "d 'days', h 'h'")` writes it another way.

A plain number next to a date, or compared with a duration, counts days, with a month as 30
days and a year as 365: `date(today) - 7` is a week ago, and both of these work:

```
WHERE file.mtime >= date(today) - dur("30 days")
WHERE date(today) - file.mday <= 7
```

### Functions

`length` `contains` `icontains` `econtains` `containsword` `typeof` `meta` `display` `hash`
`lower` `upper` `replace` `split` `join` `truncate` `startswith` `endswith` `substring`
`padleft` `padright` `regextest` `regexmatch` `regexreplace`
`number` `string` `round` `floor` `ceil` `abs` `min` `max` `sum` `product` `average`
`currencyformat` `date` `dateformat` `localtime` `striptime` `dur` `durationformat`
`default` `ldefault` `ifnull` `choice` `nonnull` `firstvalue` `extract`
`link` `elink` `embed`
`sort` `reverse` `unique` `flat` `slice` `first` `last` `any` `all` `none`
`list` `array` `object` `map` `filter` `reduce` `minby` `maxby`

They behave as in Dataview. In particular: `contains` minds case in text (`icontains` does
not) and looks inside the elements of a list; `regextest(pattern, text)` finds the pattern
anywhere and `regexmatch(pattern, text)` needs it to cover the whole text; `split` takes a
regular expression; `meta(link)` gives a link's `path`, `subpath`, `type` (`file`, `header`
or `block`), `display` and `embed`; `date(text, "MM/dd/yyyy")` reads a date in that format.
Functions on text also take a list, and give a list of results.

One difference: `display(date)` writes the date as `2024-11-18`, as Jylos shows dates
everywhere.

## Inline queries

Write `` `= expression` `` in prose to show a computed value:

```markdown
This note is called `= this.file.name` and links to `= length(this.file.outlinks)` others.
```

It shows in the reading view and in the editor's Live Preview, where the code comes back
while the cursor is in it. Anything that is not a valid expression is left exactly as
written, so `` `= 1 +` `` used as prose is never mangled.

## Markdown in results

A value that holds Markdown is drawn as in a note: an image or an embedded note
(`cover:: ![[cover.jpg]]`), formatting, links and tags, with the same look as the reading
view. Images are found from the note holding the query. HTML written in a value stays text.
`embed(link)` draws a note embedded, and `embed(link, false)` as a plain link; `![[Note]]` in
an expression is an embedded link.

```
TABLE cover, embed(file.link) AS "Summary"
FROM #book
```

## Indexing and performance

Queries need each note's **full** body — an inline field or task can sit anywhere in the
file, while the notes list only holds a truncated head. In a folder vault the plugin keeps,
with the vault's metadata cache, a summary of each note: the length of its text and the lines
that can hold a task, a field, a tag or a link, on their own line numbers, plus the code
fences. It is worked out when a note is read and again only when its file changes, so after a
restart queries read no unchanged note. In memory, pages are cached against the note's
modified timestamp; later queries are map lookups. Note events invalidate only the affected
note. A note the vault could not list from its file (SQLite storage, a note whose properties
cannot be read) is read whole, as before.

**Private notes are excluded** from the index by design: a query renders into a preview
that may be exported or shared, so surfacing the contents of a note marked private would
leak it. Attachments and canvas files are excluded too — they carry no Markdown metadata.

## Errors

A query that cannot be parsed or evaluated renders an error box in place, naming the
problem and echoing the query. The rest of the note still renders.

## Tests

```bash
./scripts/test-plugins.sh
```

Compiles `plugins-source/` together with `plugins-test/` and runs the behavioural checks in
`plugins-test/com/example/jylos/plugin/builtin/dataview/DataviewPluginTest.java` (metadata
extraction, every clause, functions, HTML escaping, the end-to-end preview transform, and
that the editor and preview surfaces agree on the same query).

`DataviewAcceptanceTest.java`, in the same folder, runs the inputs and expected results of
the official Dataview test suite (MIT; see `THIRD-PARTY-NOTICES.md`). The cases not passed
yet are listed by name with the work that will fix them; the bench fails when another case
fails, or when a listed one starts passing.

The host-side hooks are covered by `PreviewEnhancerTransformTest` and
`EditorBlockRenderSupportTest` in the Maven suite, and the editor's side of the block
contract by `editor-web/src/__tests__/block-render.test.js`.
