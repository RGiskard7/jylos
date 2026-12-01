# Visual identity

Español: [es/BRAND.md](es/BRAND.md)

The rules for how Jylos looks: brand, colour, type, icons and shape. They apply to the desktop
app's built-in light and dark themes, the website and any future mobile app. External themes
(`themes/`) are free to do otherwise.

![Jylos banner](assets/banner.png)

## Idea

The logo is a **J drawn as a constellation**: glowing nodes joined by edges, the note graph turned
into a letter, on a night-blue background. The product itself is calm: neutral surfaces, one
indigo accent for anything you can act on, and the brand's colour kept for brand moments.

Three rules carry the rest:

1. **Indigo is the accent.** Links, selection, buttons, focus and active icons use it. Nothing
   else in the interface is coloured, apart from the semantic colours.
2. **Dark is graphite:** near-neutral with a faint cool tint. Night blue belongs to the brand
   (icon, splash screen, website).
3. **The mint-to-indigo gradient belongs to the brand:** icon, splash screen, welcome, empty
   states and marketing. Never on buttons, bars, borders or interface text.

## Brand colours

| Name | Hex | Use |
|------|-----|-----|
| Night | `#0b0c2e` | Brand background (icon, banner, splash) |
| Deep night | `#050d2f` | Darkest point of the brand background |
| Mint | `#5eead4` | Start of the gradient |
| Cyan | `#27dffc` | Second brand colour |
| Azure | `#3b82f6` | Middle of the gradient |
| Indigo | `#5563d6` | Product accent; the icon's faces |
| Bright indigo | `#8a96ff` | End of the gradient: indigo that glows on night blue |

- **Gradient:** mint `#5eead4` → cyan `#27dffc` → azure `#3b82f6` → bright indigo `#8a96ff`,
  from the J's curve to its top. The icon's nodes and edges, its border and the wordmark use it.
- **No violet, purple or magenta** in the brand or the interface. The exceptions are content:
  syntax colours inside code blocks and the colour of each callout type. The icon's reflections
  lean slightly to violet, as a shade of indigo; nothing else of the brand does.

## Product colours

The names match the variables in `modern-theme.css` and `dark-theme.css` (without `-fx-`).

- **Contrast (WCAG AA, 4.5:1):** in dark, every text colour meets it on `base-bg`, `sidebar-bg`
  and `header-bg`. In light, `text-main` and `text-muted` meet it everywhere; `text-faint`,
  `accent` and `cyan` meet it on `base-bg` (4.9, 4.9 and 5.1) but drop to 4.2–4.7 on `sidebar-bg`
  and `header-bg`: enough for icons and large text (3:1), short for body text.

| Token | Light | Dark |
|-------|-------|------|
| `base-bg` (editor, reading view) | `#fafafa` | `#18191d` |
| `sidebar-bg` | `#eef0f2` | `#1d1e23` |
| `header-bg` (headers, toolbars, status bar) | `#e8eaed` | `#222329` |
| `hover-bg` | `#e2e5e9` | `#2c2e35` |
| `fn-border-color` | `#c6c9ce` | `#33353d` |
| `text-main` | `#1f2024` | `#e3e4e8` |
| `text-muted` | `#4a4d52` | `#a4a7b0` |
| `text-faint` | `#6b6e74` | `#868a94` |
| `accent` (links, icons, focus) | `#5563d6` | `#8ea0ff` |
| `accent-hover` | `#4755c2` | `#a3b3ff` |
| `accent-pressed` | `#3946ad` | `#7889f0` |
| `selected-bg` (selected row, primary button) | `#5563d6` | `#5563d6` |
| `selected-text` | `#ffffff` | `#ffffff` |
| `accent-contrast` (text on an `accent` fill) | `#ffffff` | `#18191d` |
| `accent-soft` (focus ring, soft highlight) | `rgba(85, 99, 214, 0.18)` | `rgba(142, 160, 255, 0.22)` |
| `cyan` (second brand colour in the product) | `#0e7490` | `#27dffc` |
| `success` | `#10b981` | `#34d399` |
| `warning` | `#f59e0b` | `#fbbf24` |
| `danger` | `#ef4444` | `#f87171` |

- In dark, the accent as text is `#8ea0ff`: `#5563d6` on `#18191d` falls short of AA. As a fill
  with white text (selected row, primary button) `#5563d6` stays.
- The light semantic colours are for icons, fills and borders; on a light background they do not
  reach 4.5:1 as body text.
- The graphite surfaces have a hue of 228–230° and 9 % saturation: as calm as a neutral grey, with
  just enough cool tint for the indigo and cyan to belong.

## Markdown content

The editor and the reading view use the same tokens as the interface. They do not carry a palette
of their own.

| Element | Rule |
|---------|------|
| Headings | `text-main`, weight 700. Reading view: H1 2em, H2 1.5em, H3 1.25em; H1 and H2 with a bottom border in `fn-border-color`. Editor (live preview): H1 1.35em, H2 1.22em |
| Internal link (`[[note]]`) | `accent`, dashed underline; solid on hover |
| External link | `accent`, underline on hover |
| Link to a missing note | `danger` |
| Bold | `text-main`, weight 700. Not 600: the system font in the reading view and the editor has no 600 face and draws it as regular |
| Inline code | JetBrains Mono at 0.9em, `text-main` on `header-bg`, radius 4 |
| Code block | `header-bg` background, `fn-border-color` border, radius 6 |
| Quote | 4 px left border in `accent`, `sidebar-bg` background, text in `text-muted` |
| Highlight (`==text==`) | Light: `#fff3b0` background. Dark: `#4a3f0a` background, `#ffe08a` text |
| Tables | Header in `sidebar-bg`, borders in `fn-border-color` |
| Images | Radius 6 |

Syntax colours inside code blocks are the only other colours in the content.

## Graph

Notes in `text-muted`, links between them in a faint `text-main`, the hovered or selected note and
its links in `accent`, tags in `cyan`. Colour groups chosen by the person are the exception.

## Typography

| Use | Font | Size |
|-----|------|------|
| Interface | System: Segoe UI (Windows), SF Pro (macOS), Helvetica Neue, sans-serif | 13 px |
| Note content | System | 14 px (preference), line height 1.6 |
| Note title | System, weight 600 | content size + 2 px |
| Code | JetBrains Mono, Fira Code, Consolas, monospace | 0.9em inline; 13 px in blocks |
| Website and marketing | Inter | — |

- **Readable line length:** 700 px when the option is on.
- The interface follows the system font so that Jylos feels native on every platform. Inter is
  reserved for the website and marketing.

## Icons

- **Set:** Feather (line icons), through Ikonli. Bootstrap Icons only where Feather has no glyph.
- **Size:** 16 px by default, 12 and 14 px in dense rows.
- **Colour:** `text-muted`; `accent` when active (pinned, toggled on); `selected-text` on a
  selected row; `danger` for destructive actions.

## Shape and spacing

| Radius | Use |
|--------|-----|
| 4 | Small controls, inline code, chips |
| 6 | Buttons, fields, code blocks, images |
| 8 | Cards, popovers, menus |
| 12 | Dialogs, panels, mobile sheets |

- Spacing on a 4 px grid: 4, 8, 12, 16, 24.
- No shadows on flat surfaces; a soft shadow only on what floats (menus, popovers, dialogs).

## Logo

![Jylos icon](assets/app-icon.png)

- **Icon:** the constellation J on a night-blue rounded square with a thin gradient border: glowing
  edges in the mint-to-indigo gradient, and faces shaded in the colour of their brightest corner,
  fading towards the opposite edge, which give it depth. The edges are soft neon tubes (a fine
  light core in their colour) and the nodes are solid and glowing, with a fine light rim: they
  stand out from the edges without shouting. Along the J's right side, long narrow reflections in
  an indigo leaning to violet, each with a fine edge of its own, make it look like a folded strip
  lit from the right. It is never recoloured, outlined or placed without its own
  background.
- **Horizontal logo:** the J inside a circle and the wordmark "Jylos" in Inter Bold, in the same
  gradient, on night blue.
- **Source:** `jylos/src/main/resources/icons/app-icon.svg`. The window and installer icons
  (`app-icon.png`, `icon.png`, `icon.ico`, `icon.icns`) and the website's `logo.png` are exported
  from it.
- **Clear space:** at least a quarter of the icon's width on every side.
- **Smallest size:** 16 px (favicon, window title bar).
- The name, logo and icons are not covered by the MIT licence: see
  [TRADEMARKS.md](../TRADEMARKS.md).

## Mobile

The full brief for the mobile app (tokens in JSON, components, Markdown, graph, app icon per
platform) is in [es/ESTILO_MOVIL.md](es/ESTILO_MOVIL.md). In short, the same tokens and rules, with the
platform's sizes:

- **Font:** system (SF Pro on iOS, Roboto on Android). Body and note content 16–17 pt, interface
  15 pt, captions 13 pt.
- **Touch targets:** 44 pt on iOS, 48 dp on Android.
- **Light or dark:** follows the system unless the user chooses.
- **Splash and welcome:** night blue `#0b0c2e` with the icon; the gradient and the constellation
  motif belong here and in empty states.
- **Icons:** Feather in SVG, at 20–24 pt.
