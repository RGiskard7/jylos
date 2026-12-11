# Wiki-links

Wiki-links connect your notes into a network, and they are what powers the graph and the backlinks panel.

## Create a link

Type `[[` in the editor and Jylos suggests notes as you type:

- Accents and case do not matter (`reunion` finds "Reunión"). Notes whose name starts with what you typed come first, then those with a word that starts with it, then those that contain it, then those with its letters in order (`pj` finds "Proyecto Jylos").
- Every note is listed with its folder, also two with the same name. Jylos writes the shortest link that names the one you pick: its name, or its path when another note has that name. Typing a `/` searches by path (`personal/reu`).
- A note's `aliases` are listed too, and are written as `[[Note|alias]]`.
- After `#` it lists the headings of that note (`[[Note#`), or of the open note (`[[#`). After `|` nothing is suggested: the text the link shows is yours.

Jylos also supports internal Markdown links:

```markdown
[[My Note]]
[label](my-note.md)
```

Click a link in the reading view to open the target note.

## Backlinks

The right panel lists incoming links: every note that links to the current note, whether via `[[wiki-links]]` or Markdown links. Canvases too: a canvas with a card of the note, or with a text card that links to it, is listed with one line per card.

## Renaming and moving

When you rename or move a note, a file or a folder in Jylos, Jylos looks for the files that linked to it and asks whether to update them: "Update the links that lead to it in 2 files?". If you accept, it changes:

- the `[[links]]`, `![[…]]` embeds and Markdown links of every note, including those in its properties;
- in canvases, the file cards, the groups' backgrounds and the links of the text cards.

Each link is written as it was: a name stays a name if it is enough to reach the note (if another note has the same name, it gets the folder), a path stays a path, a relative link (`../Note.md`) stays relative, and `.md` appears only if it was written. The section (`#Heading`), the text (`|alias`) and the `!` of embeds are kept. Only the links that would no longer reach their file change; those inside code are left alone.

Tick **Remember my answer** not to be asked again. You can change it in **Preferences › Vault › When a file is renamed or moved**: *Ask each time*, *Always* or *Never*.

Folder vaults only. Changes made outside Jylos (in the Finder, with Git or in another app) and those of the MCP server's `rename_note` and `move_note` tools do not update links.

## Resolution

Wiki-link resolution is shared between the preview, the graph and the backlinks panel through a single resolver (`WikiLinkResolver`), so the three always agree on what a link points to.

## Transclusion

Embed another note's rendered content inline with `![[Note]]` or a section with `![[Note#Heading]]`. Transclusion is bounded with cycle detection so recursive embeds cannot loop forever.

## Links in Kanban and Canvas

- A Kanban card can link to a note with `[[Title]]` or be converted into a note.
- Canvas nodes can link to notes and connect to each other with edges.

See [Knowledge graph](/guides/knowledge-graph) to visualize the network these links form.
