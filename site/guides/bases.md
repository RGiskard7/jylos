# Bases

Views of your notes as tables and lists, with filters, formulas, groups and summaries. Write the
base in YAML in a fenced ```` ```base ```` block; the reading view and Live Preview draw it.
The format is the one of Obsidian bases.

````markdown
```base
filters:
  and:
    - file.hasTag("book")
formulas:
  per_star: "(pages / rating).round(1)"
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
    name: List
    order: [file.name, author]
```
````

With several views, tabs switch between them.

## Filters

A filter is a formula that is true or false for each file, such as `file.hasTag("book")`,
`file.inFolder("Reading")`, `status != "done"` or `file.hasLink(this.file)`. Combine them under
`and`, `or` and `not`. `filters` at the top apply to every view; a view's own `filters` are added
to them.

## Formulas

`formulas` gives names to calculations, shown as `formula.name`. A bare name is a property of the
note (`price` is `note.price`), `file` is the file (`file.name`, `file.mtime`, `file.tags`) and
`this` is the note showing the base.

```yaml
formulas:
  total: "price * quantity"
  due_soon: 'due < today() + "7d"'
  label: 'if(done, "✔ " + file.name, file.name)'
```

Text, numbers, dates and lists have their own functions: `"hello".title()`,
`(2.567).toFixed(2)`, `date.format("D MMMM YYYY")`, `tags.contains("x")`,
`[1, 2, 3].filter(value > 1)`.

## Views

| Key | Does |
| --- | --- |
| `type` | `table` or `list` |
| `order` | The properties shown, in order |
| `sort` | `property` and `direction` (`ASC` or `DESC`), first sort first |
| `groupBy` | Groups the rows by a property |
| `limit` | The most rows shown |
| `summaries` | A summary under a column: `Sum`, `Average`, `Min`, `Max`, `Median`, `Earliest`, `Latest`, `Filled`, `Unique`… |

`properties` sets a column's header with `displayName`.

## Not yet

`.base` files, embedding a base with `![[…]]`, the cards view and editing from the view.

## Related

- Technical details: [BASES.md](https://github.com/RGiskard7/jylos/blob/main/docs/BASES.md)
- [Dataview](/guides/dataview)
- [Plugins](/guides/plugins)
