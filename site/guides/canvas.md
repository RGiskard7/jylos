# Canvas

The Canvas editor opens and edits Obsidian-compatible `.canvas` files on an infinite, pan/zoom surface.

## What you can do

- Create, move, resize and colour text, link and group nodes.
- Connect and delete edges, with arrowheads.
- Create new canvases.
- Select several cards and move, delete, copy and paste them together.
- See the canvas among the incoming links of the notes its cards show, and in the graph. If you rename or move one of those notes, or a group's background image, Jylos can update the canvas: see [Renaming and moving](/guides/wiki-links#renaming-and-moving).

## Controls

- **Pan:** mouse wheel or two fingers on the trackpad (horizontally with Shift). Also by dragging the background with the middle button, or with the left one while holding Space.
- **Zoom:** Cmd/Ctrl + wheel, pinch on the trackpad, or the toolbar buttons. Shift+1, or the toolbar's fit button, brings every card into view.
- **Where it was left:** a canvas opens where it was last looked at, with the same zoom, also after restarting the app; one opened for the first time fits all its cards in view. This is kept on this computer, not in the `.canvas` file.
- **Select:** click a card; Shift+click or Cmd/Ctrl+click adds or removes cards; dragging on the background draws a box that selects the cards it touches; Cmd/Ctrl+A selects them all.
- **Move:** drag a selected card and the whole selection moves. Cards snap to the grid and line up with the edges and centres of the others; both are switched on or off from the settings button in the toolbar and are remembered.
- **Copy, cut and paste:** Cmd/Ctrl+C, X and V, with the edges between the copied cards. They can be pasted into another canvas.
- **Connect:** hovering a card shows a point on each side. Drag it onto another card to connect them; drop it on the empty canvas to create a text or note card there, already connected.
- **Resize:** drag any side or corner of the selected card.
- **Undo and redo:** Cmd/Ctrl+Z and Cmd/Ctrl+Shift+Z.
- **Delete:** Delete or Backspace deletes the selection.
- **Bring to front and send to back:** a card's menu puts it over or under the cards it overlaps. Groups are always drawn under the other cards, so a group goes over or under the other groups. The order is kept in the `.canvas` file, the order of its cards.
- **Convert to note:** a text card's menu has **Convert to note**. It creates a note with the card's text next to the canvas, under the name you choose (its first line is proposed), and the card then shows that note, keeping its place and connections.
- **Export as image:** the **More** button (⋯) in the toolbar saves the canvas as a PNG. First it asks:
  - **The whole canvas** or **What is in view**;
  - the **size**, from 1× to 4× (2× by default). For the whole canvas, 1× is its size at 100%; for what is in view, 1× is as it is seen on screen;
  - **Hide the text**: each line of text becomes a bar of its length, and web pages and PDF pages are left out. Useful to show the shape of a canvas without what it says.

  The dialog says how many pixels the picture will have. If it would go past 16384 pixels a side or 32 megapixels, it is made smaller and the dialog says so. The **Load page** buttons and the connection points are not in the picture.
- **Jump to group:** from the same **More** button, pick a group and the canvas moves to it and fits it in view.

## Safety

Saves round-trip safely: unknown fields are preserved, so a canvas produced or edited by another Obsidian-compatible tool stays intact.

## Related

- [Kanban](/guides/kanban) — for task-oriented boards.
