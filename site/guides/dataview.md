# Dataview

Query your notes' metadata from inside a note. Write a fenced ```` ```dataview ```` block and the note preview replaces it with the query result.

````markdown
```dataview
TABLE rating AS "Score", file.mtime AS "Updated"
FROM #book AND -"archive"
WHERE rating >= 4
SORT rating DESC
LIMIT 10
```
````

Results render in both the reading-mode preview and the editor's Live Preview. `dataviewjs` blocks are not supported.

## Query types

| Form | Result |
| --- | --- |
| `TABLE expr, expr AS "Name"` | A table, with an implicit link column first |
| `LIST [expr]` | A bullet list of links, or of the given expression |
| `TASK` | Checklist items, grouped by their note, with their subtasks nested |
| `CALENDAR date` | A month calendar with a dot on each note's date |

`WITHOUT ID` drops the implicit link column.

## Metadata sources

| Source | Syntax |
| --- | --- |
| YAML frontmatter | `rating: 5`, `tags: [book, scifi]` |
| Inline field (own line) | `status:: read` |
| Inline field (bracketed) | `… [due:: 2026-03-01]` |
| Tags | `#book` in the body, or a frontmatter `tags` field |
| Tasks | `- [ ] text` / `- [x] text` |

Field names match case-insensitively, and `-`, `_` and spaces are equivalent. Values are typed automatically (numbers, booleans, dates, links, lists).

## Implicit `file` fields

`file.name` · `file.path` · `file.folder` · `file.link` · `file.size` · `file.ctime` · `file.cday` · `file.mtime` · `file.mday` · `file.tags` · `file.etags` · `file.outlinks` · `file.inlinks` · `file.tasks` · `file.starred` · `file.pinned` · `file.ext` · `file.aliases` · `file.day` · `file.frontmatter`

`this` refers to the note holding the query, e.g. `this.file.name`.

## FROM

| Source | Selects |
| --- | --- |
| `#tag` | Pages with that tag (hierarchical) |
| `"folder"` | Pages in that folder |
| `[[Note]]` | Pages that link **to** `Note` |
| `outgoing([[Note]])` | Pages `Note` links to |
| `csv("data/books.csv")` | The rows of a CSV file in the vault |

Combine with `AND` / `OR` (or `&` / `|`), negate with `-` or `NOT`, group with parentheses. `AND` and `OR` bind equally and read left to right.

## Clauses

`WHERE` (repeatable), `SORT expr [ASC|DESC]`, `GROUP BY expr [AS name]`, `FLATTEN list AS name`, `LIMIT n`.

## Expressions

Functions such as `map`, `filter`, `reduce`, `sort`, `minby` and `maxby` take a function written `(x) => …`:

````markdown
```dataview
TABLE map(file.tasks, (t) => t.text) AS "Tasks"
WHERE any(file.tasks, (t) => !t.completed)
```
````

Dates and durations can be written without quotes: `date(2021-01-14)`, `date(som)` (start of this month), `dur(1 week)`. A field name may contain a dash, as in `time-played`.

The [technical guide](https://github.com/RGiskard7/jylos/blob/main/docs/DATAVIEW.md) lists every function.

## Markdown in results

A value with an image or an embedded note (`cover:: ![[cover.jpg]]`), formatting or links is drawn as in the note. `embed(file.link)` shows a note embedded in the result.

## Inline queries

Write `` `= expression` `` in prose to show a computed value:

```markdown
This note is called `= this.file.name` and links to `= length(this.file.outlinks)` others.
```

They show in the reading view and in Live Preview.

## Private notes

Private notes are excluded from the index by design: a query renders into a preview that may be exported or shared.

## Related

- Technical details: [DATAVIEW.md](https://github.com/RGiskard7/jylos/blob/main/docs/DATAVIEW.md)
- [Plugins](/guides/plugins)
