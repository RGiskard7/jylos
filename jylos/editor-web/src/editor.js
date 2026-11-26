import { autocompletion, closeBrackets, closeBracketsKeymap, completionKeymap } from "@codemirror/autocomplete";
import { setLinkNotes, setLinkTitles, wikiLinkCompletion } from "./link-suggest.js";
import { defaultKeymap, history, historyKeymap, indentWithTab, redo, redoDepth, undo, undoDepth } from "@codemirror/commands";
import { bracketMatching, defaultHighlightStyle, HighlightStyle, indentOnInput, syntaxHighlighting, syntaxTree } from "@codemirror/language";
import { languages } from "@codemirror/language-data";
import { markdown } from "@codemirror/lang-markdown";
import { highlightSelectionMatches, openSearchPanel, search, searchKeymap } from "@codemirror/search";
import { Compartment, EditorSelection, EditorState, Prec } from "@codemirror/state";
import {
  Decoration,
  dropCursor,
  EditorView,
  highlightActiveLine,
  keymap,
  MatchDecorator,
  ViewPlugin,
  WidgetType
} from "@codemirror/view";
import { Tag, tags } from "@lezer/highlight";
import { GFM } from "@lezer/markdown";
import { colourEmojiSupported, EMOJI_FONT_FAMILY, EMOJI_RUN, emojiClusters, emojiKind } from "./emoji.js";
import { blockRenderField, imageConverted, livePreview, openMarkdownLink, openNoteLink, setBlockRenders, setMathReady } from "./live-preview.js";

// `==mark==` highlight syntax is a common CommonMark extension (Obsidian,
// Typora) but isn't part of GFM, so @lezer/markdown has no built-in node for
// it. This inline parser mirrors @lezer/markdown's own Strikethrough
// extension (same delimiter-pair mechanism, `==` instead of `~~`).
const markContentTag = Tag.define();
const markPunctuation = /[!"#$%&'()*+,\-./:;<=>?@[\\\]^_`{|}~\xA1‐-‧]/;
const markDelimiter = { resolve: "Mark", mark: "MarkMark" };
const markExtension = {
  defineNodes: [
    { name: "Mark", style: { "Mark/...": markContentTag } },
    { name: "MarkMark", style: tags.processingInstruction }
  ],
  parseInline: [{
    name: "Mark",
    parse(cx, next, pos) {
      if (next !== 61 /* '=' */ || cx.char(pos + 1) !== 61 || cx.char(pos + 2) === 61) return -1;
      const before = cx.slice(pos - 1, pos);
      const after = cx.slice(pos + 2, pos + 3);
      const spaceBefore = /\s|^$/.test(before);
      const spaceAfter = /\s|^$/.test(after);
      const punctuationBefore = markPunctuation.test(before);
      const punctuationAfter = markPunctuation.test(after);
      return cx.addDelimiter(
        markDelimiter,
        pos,
        pos + 2,
        !spaceAfter && (!punctuationAfter || spaceBefore || punctuationBefore),
        !spaceBefore && (!punctuationBefore || spaceAfter || punctuationAfter)
      );
    },
    after: "Emphasis"
  }]
};

let view;
let suppressChangeNotification = false;
const themeCompartment = new Compartment();
const fontCompartment = new Compartment();
const phraseCompartment = new Compartment();
const highlightCompartment = new Compartment();
const presentationCompartment = new Compartment();
const editableCompartment = new Compartment();

function editorHighlight(config) {
  const dark = Boolean(config?.dark);
  const palette = config?.palette || {};
  const accent = config?.accent || palette.accent || (dark ? "#8ea0ff" : "#5563d6");
  const foreground = palette.foreground || (dark ? "#e3e4e8" : "#1f2024");
  const muted = palette.muted || (dark ? "#a4a7b0" : "#4a4d52");
  const string = dark ? "#a8cc8c" : "#347a37";
  const keyword = dark ? "#c792ea" : "#7c3db5";
  const number = dark ? "#f78c6c" : "#a33b20";

  return HighlightStyle.define([
    // Headings in the text colour: the accent is for what can be clicked (docs/BRAND.md).
    { tag: tags.heading1, color: foreground, fontSize: "1.35em", fontWeight: "700" },
    { tag: tags.heading2, color: foreground, fontSize: "1.22em", fontWeight: "700" },
    { tag: tags.heading3, color: foreground, fontSize: "1.12em", fontWeight: "700" },
    { tag: tags.heading, color: foreground, fontWeight: "700" },
    { tag: tags.strong, color: foreground, fontWeight: "700" },
    { tag: tags.emphasis, fontStyle: "italic" },
    { tag: tags.strikethrough, textDecoration: "line-through" },
    { tag: markContentTag, backgroundColor: dark ? "#4a3f0a" : "#fff3b0", color: dark ? "#ffe08a" : foreground },
    { tag: [tags.link, tags.url], color: accent, textDecoration: "underline" },
    { tag: tags.monospace, color: foreground, fontFamily: "ui-monospace, SFMono-Regular, Menlo, Consolas, monospace" },
    { tag: tags.meta, color: muted },
    { tag: tags.quote, color: muted, fontStyle: "italic" },
    { tag: [tags.keyword, tags.typeName, tags.className, tags.definitionKeyword], color: keyword },
    { tag: [tags.string, tags.regexp], color: string },
    { tag: [tags.number, tags.bool, tags.null], color: number },
    { tag: [tags.comment, tags.docComment], color: muted, fontStyle: "italic" },
    { tag: tags.invalid, color: dark ? "#ff6b6b" : "#b42318", textDecoration: "underline wavy" }
  ]);
}

const wikiLinkMatcher = new MatchDecorator({
  regexp: /!?(?:\[\[[^\]\n]+\]\])/g,
  decoration: match => Decoration.mark({ class: match[0].startsWith("!") ? "cm-embed" : "cm-wikilink" })
});

const wikiLinkDecorations = ViewPlugin.fromClass(class {
  constructor(editorView) {
    this.decorations = wikiLinkMatcher.createDeco(editorView);
  }

  update(update) {
    this.decorations = wikiLinkMatcher.updateDeco(update, this.decorations);
  }
}, { decorations: value => value.decorations });

// Where the engine draws colour emoji (see emoji.js), each one is wrapped in its own
// element with an emoji font and stays editable text. Elsewhere, and for sequences the
// engine cannot draw whole, an emoji is replaced by an <img> rasterised by the same
// Java2D path the reading view uses. The bridge call only happens in toDOM(), which
// CodeMirror calls only for a genuinely new widget (eq() reuses the existing DOM node
// otherwise) — typing and scrolling over already-rendered emoji never touch the bridge
// again, and the Java side caches by run+theme besides.
class EmojiWidget extends WidgetType {
  constructor(run) {
    super();
    this.run = run;
  }

  eq(other) {
    return this.run === other.run;
  }

  toDOM() {
    const src = window.javaEditor?.rasterizeEmoji(this.run);
    if (!src) {
      const fallback = document.createElement("span");
      fallback.textContent = this.run;
      return fallback;
    }
    const img = document.createElement("img");
    img.className = "cm-emoji";
    img.alt = this.run;
    img.src = src;
    return img;
  }

  ignoreEvent() {
    return false;
  }
}

const emojiGlyph = Decoration.mark({ class: "cm-emoji-glyph" });

// An emoji image under the cursor/selection stays raw text, editable and selectable
// like any other character — only emoji fully outside the selection become images.
function buildEmojiDecorations(editorView) {
  const colour = colourEmojiSupported();
  const decorations = [];
  const selectionRanges = editorView.state.selection.ranges;
  for (const visible of editorView.visibleRanges) {
    const text = editorView.state.sliceDoc(visible.from, visible.to);
    for (const match of text.matchAll(EMOJI_RUN)) {
      let from = visible.from + match.index;
      for (const cluster of emojiClusters(match[0])) {
        const to = from + cluster.length;
        const kind = colour ? emojiKind(cluster) : "sequence";
        if (kind === "colour") {
          decorations.push(emojiGlyph.range(from, to));
        } else if (kind === "sequence"
            // Strict inequalities: a caret merely touching an edge (e.g. resting right
            // after a just-typed emoji) does not count as "inside" it — only a caret or
            // selection that actually spans into it keeps it as raw, editable text.
            && !selectionRanges.some(range => range.from < to && range.to > from)) {
          decorations.push(Decoration.replace({ widget: new EmojiWidget(cluster) }).range(from, to));
        }
        from = to;
      }
    }
  }
  return Decoration.set(decorations, true);
}

const emojiDecorations = ViewPlugin.fromClass(class {
  constructor(editorView) {
    this.decorations = buildEmojiDecorations(editorView);
  }

  update(update) {
    if (update.docChanged || update.viewportChanged || update.selectionSet) {
      this.decorations = buildEmojiDecorations(update.view);
    }
  }
}, { decorations: value => value.decorations });

// JavaFX's WebKit leaves KeyboardEvent.key empty, so CodeMirror names keys from
// keyCode as if the keyboard were US. On a Spanish Mac, Option + the key right of P
// types "[" but arrives as "Alt-`", the completion shortcut: CodeMirror cancels the
// keydown and the "[" is never typed. On macOS Option+key is how symbols are typed
// in any layout, so bindings on Option + a character are dropped there.
const IS_MAC = /Mac/.test(navigator.platform);

function isOptionCharacterKey(key) {
  const parts = key.split(/-(?!$)/);
  const name = parts.pop();
  const modifiers = parts.map(part => part.toLowerCase());
  return [...name].length === 1
    && modifiers.some(part => part === "alt" || part === "a")
    && !modifiers.some(part => ["mod", "cmd", "meta", "m", "ctrl", "control", "c"].includes(part));
}

function typingSafeKeymap(bindings) {
  if (!IS_MAC) return bindings;
  return bindings.filter(binding => {
    const key = binding.mac || binding.key;
    return !key || !isOptionCharacterKey(key);
  });
}

// Centered content column width (Obsidian's own default), shared with the preview
// pane's equivalent rule in MarkdownPreview.java. Margins are plain auto margins on
// a max-width block, so they shrink and disappear as the panel narrows — no resize
// listener needed, same as Obsidian (also a web-rendered editor underneath).
const READABLE_LINE_LENGTH_PX = 700;

// An external theme's colours (config.palette, sent by Java) win over the built-in dark and
// light ones; the accent chosen in Preferences (config.accent) wins over the theme's.
function editorTheme(config) {
  const dark = Boolean(config.dark);
  const palette = config.palette || {};
  const accent = config.accent || palette.accent || (dark ? "#8ea0ff" : "#5563d6");
  const background = palette.background || (dark ? "#18191d" : "#fafafa");
  const foreground = palette.foreground || (dark ? "#e3e4e8" : "#1f2024");
  const muted = palette.muted || (dark ? "#a4a7b0" : "#4a4d52");
  const panel = palette.panel || (dark ? "#222329" : "#e8eaed");
  const border = palette.border || (dark ? "#33353d" : "#c6c9ce");
  const selection = palette.selection || (dark ? "#35548a" : "#b9d2ff");
  const surface = palette.surface || (dark ? "#1d1e23" : "#eef0f2");
  const codeBackground = palette.surface || (dark ? "#1d1e23" : "#eef0f2");
  const readableLineLength = Boolean(config.readableLineLength);

  return EditorView.theme({
    "&": {
      height: "100%",
      color: foreground,
      backgroundColor: background,
      "--jylos-accent": accent,
      "--jylos-muted": muted,
      "--jylos-panel": panel,
      "--jylos-border": border,
      "--jylos-code-bg": codeBackground
    },
    ".cm-scroller": {
      overflow: "auto",
      fontFamily: "ui-monospace, SFMono-Regular, Menlo, Consolas, monospace",
      lineHeight: "1.55"
    },
    ".cm-content": readableLineLength
      ? {
        minHeight: "100%",
        padding: "16px 18px",
        caretColor: foreground,
        maxWidth: `${READABLE_LINE_LENGTH_PX}px`,
        marginLeft: "auto",
        marginRight: "auto"
      }
      : { minHeight: "100%", padding: "16px 18px", caretColor: foreground },
    ".cm-line": { padding: "0" },
    ".cm-dropCursor": { borderLeftColor: foreground },
    "::selection": { backgroundColor: selection },
    ".cm-activeLine": { backgroundColor: surface },
    ".cm-panels": { color: foreground, backgroundColor: panel, borderColor: border },
    ".cm-panels.cm-panels-top": { borderBottom: `1px solid ${border}` },
    ".cm-search label": { color: foreground },
    ".cm-textfield": { color: foreground, backgroundColor: background, border: `1px solid ${border}` },
    ".cm-button": { color: foreground, background: panel, border: `1px solid ${border}` },
    ".cm-tooltip": { color: foreground, backgroundColor: panel, border: `1px solid ${border}` },
    ".cm-tooltip-autocomplete > ul > li[aria-selected]": { color: foreground, backgroundColor: selection },
    ".cm-wikilink, .cm-embed": { color: accent, fontWeight: "600" },
    ".cm-emoji-glyph": { fontFamily: EMOJI_FONT_FAMILY },
    ".cm-emoji": { height: "1.05em", width: "auto", maxWidth: "none", verticalAlign: "-0.15em", margin: "0 0.04em", display: "inline" },
    ".cm-embed": { textDecoration: "underline" },
    ".tok-link, .tok-url": { color: accent },
    ".tok-meta": { color: muted },
    ".tok-string": { color: dark ? "#a8cc8c" : "#347a37" },
    ".tok-keyword, .tok-typeName": { color: dark ? "#c792ea" : "#7c3db5" },
    ".tok-comment": { color: muted, fontStyle: "italic" }
  }, { dark });
}

function fontTheme(size) {
  const safe = Math.max(10, Math.min(36, Number(size) || 14));
  return EditorView.theme({ ".cm-scroller": { fontSize: `${safe}px` } });
}

function notifyDocumentChanged(update) {
  if (!update.docChanged || suppressChangeNotification) return;
  window.javaEditor?.onDocumentChanged(update.state.doc.toString());
}

function selectedRange() {
  return view.state.selection.main;
}

function copySelection() {
  const range = selectedRange();
  if (range.empty) return false;
  window.javaEditor?.copyToClipboard(view.state.sliceDoc(range.from, range.to));
  return true;
}

function cutSelection() {
  if (!view || view.state.readOnly) return false;
  if (!copySelection()) return false;
  const range = selectedRange();
  view.dispatch({ changes: { from: range.from, to: range.to }, selection: { anchor: range.from }, userEvent: "delete.cut" });
  return true;
}

function pasteClipboard() {
  if (!view || view.state.readOnly) return false;
  const text = window.javaEditor?.readClipboard();
  if (typeof text !== "string") return false;
  view.dispatch(view.state.replaceSelection(text));
  return true;
}

function selectAll() {
  view.dispatch({ selection: EditorSelection.single(0, view.state.doc.length), userEvent: "select" });
  return true;
}

// In source mode a click is for writing: Cmd/Ctrl+click follows a link in the active tab,
// and with Shift too, or with the middle button (which fires no click), in a new tab.
function sourceLinkNavigation() {
  return EditorView.domEventHandlers({
    click(event, editorView) {
      if (window.__jylosEditorConfig?.livePreview || !(event.metaKey || event.ctrlKey)) return false;
      return followLinkAt(event, editorView, event.shiftKey);
    },
    mousedown(event, editorView) {
      if (window.__jylosEditorConfig?.livePreview || event.button !== 1) return false;
      return followLinkAt(event, editorView, true);
    }
  });
}

function followLinkAt(event, editorView, newTab) {
  const position = editorView.posAtCoords({ x: event.clientX, y: event.clientY });
  if (position == null) return false;

  const line = editorView.state.doc.lineAt(position);
  for (const match of line.text.matchAll(/!?\[\[([^\]\n]+)\]\]/g)) {
    const from = line.from + match.index;
    const to = from + match[0].length;
    if (position >= from && position <= to) {
      // The heading or block stays in the link, so the note opens there.
      openNoteLink(match[1].split("|", 1)[0].trim(), newTab);
      event.preventDefault();
      return true;
    }
  }

  let node = syntaxTree(editorView.state).resolveInner(position, 1);
  while (node && !["Link", "Autolink"].includes(node.name)) node = node.parent;
  if (!node) return false;
  const urlNode = directChild(node, "URL");
  const target = urlNode
    ? editorView.state.sliceDoc(urlNode.from, urlNode.to).trim()
    : editorView.state.sliceDoc(node.from, node.to).replace(/^<|>$/g, "");
  openMarkdownLink(target, newTab);
  event.preventDefault();
  return true;
}

function directChild(node, name) {
  for (let child = node.firstChild; child; child = child.nextSibling) {
    if (child.name === name) return child;
  }
  return null;
}

function editableExtensions(editable) {
  return [EditorState.readOnly.of(!editable), EditorView.editable.of(editable)];
}

function createState(doc, config) {
  const editable = Boolean(config?.editable);
  return EditorState.create({
    doc: doc || "",
    extensions: [
    history({ newGroupDelay: 500 }),
    // Deliberately NOT using drawSelection(): it replaces native text
    // selection with a JS-measured overlay that (a) fights our own
    // `::selection` theme rule — CodeMirror injects a Prec.highest
    // `::selection { background: transparent }` override that our CSS was
    // conflicting with, producing double/mismatched selection rendering —
    // and (b) recomputes overlay rectangles via layout measurement on every
    // scroll tick, which is expensive inside a WebView. Native selection
    // (the browser's own ::selection rendering) is what "select like any
    // other editor" means in practice: double-click word, drag, triple-click
    // line, all handled by WebKit itself with no per-frame JS cost.
    dropCursor(),
    // Alt-drag rectangular selection is a code-editor feature with little
    // value in a note-taking app, and JavaFX WebView has a known modifier-key
    // desync with WebKit that made it a suspect for broken plain drag-select.
    indentOnInput(),
    bracketMatching(),
    closeBrackets(),
    search({ top: true }),
    highlightSelectionMatches(),
    highlightActiveLine(),
    markdown({ extensions: [GFM, markExtension], codeLanguages: languages }),
    syntaxHighlighting(defaultHighlightStyle, { fallback: true }),
    highlightCompartment.of(syntaxHighlighting(editorHighlight(config))),
    blockRenderField,
    presentationCompartment.of(config?.livePreview ? livePreview() : []),
    editableCompartment.of(editableExtensions(editable)),
    wikiLinkDecorations,
    emojiDecorations,
    // Its own keymap is registered below, filtered, at the same highest precedence
    // the default would get (so Enter/arrows act on an open list first).
    autocompletion({ override: [wikiLinkCompletion], activateOnTyping: true, defaultKeymap: false }),
    Prec.highest(keymap.of(typingSafeKeymap(completionKeymap))),
    sourceLinkNavigation(),
    keymap.of(typingSafeKeymap([indentWithTab, ...closeBracketsKeymap, ...defaultKeymap, ...searchKeymap, ...historyKeymap])),
    EditorView.lineWrapping,
    EditorView.updateListener.of(notifyDocumentChanged),
    EditorView.exceptionSink.of(error => window.javaEditor?.onEditorError(String(error?.stack || error))),
    themeCompartment.of(editorTheme(config || {})),
    fontCompartment.of(fontTheme(config?.fontSize)),
    phraseCompartment.of(EditorState.phrases.of(config?.labels || {}))
    ]
  });
}

function initialize(config) {
  if (view) return;
  window.__jylosEditorConfig = config || {};
  view = new EditorView({
    state: createState("", window.__jylosEditorConfig),
    parent: document.getElementById("editor")
  });
}

function setDocument(text) {
  if (!view) return;
  suppressChangeNotification = true;
  // A fresh state is the canonical CodeMirror boundary between documents and
  // guarantees that undo cannot cross from one note into another.
  view.setState(createState(text || "", window.__jylosEditorConfig || {}));
  suppressChangeNotification = false;
}

function replaceDocument(text) {
  if (!view) return;
  view.dispatch({
    changes: { from: 0, to: view.state.doc.length, insert: text || "" },
    userEvent: "input"
  });
}

function replaceSelection(text, cursorOffset = -1) {
  if (!view || view.state.readOnly) return;
  const range = selectedRange();
  const insert = text || "";
  const anchor = cursorOffset >= 0 ? range.from + cursorOffset : range.from + insert.length;
  view.dispatch({ changes: { from: range.from, to: range.to, insert }, selection: { anchor }, userEvent: "input" });
  view.focus();
}

function replaceRange(from, to, text, anchor = -1) {
  if (!view || view.state.readOnly) return;
  const insert = text || "";
  const safeFrom = Math.max(0, Math.min(Number(from) || 0, view.state.doc.length));
  const safeTo = Math.max(safeFrom, Math.min(Number(to) || safeFrom, view.state.doc.length));
  const target = anchor >= 0 ? anchor : safeFrom + insert.length;
  view.dispatch({ changes: { from: safeFrom, to: safeTo, insert }, selection: { anchor: target }, userEvent: "input" });
  view.focus();
}

// Going to a heading (a link to it, the outline): the caret there and that line at the top,
// as the reading view does, not merely somewhere in sight.
function scrollToOffset(pos) {
  if (!view) return false;
  const safePos = Math.max(0, Math.min(Number(pos) || 0, view.state.doc.length));
  view.dispatch({
    selection: EditorSelection.cursor(safePos),
    effects: EditorView.scrollIntoView(safePos, { y: "start", yMargin: 10 }),
    userEvent: "select"
  });
  view.focus();
  return true;
}

// Where the document is shown: the start of the first line in sight, how many px of it are
// above the editor's top edge (negative while the padding above the first line shows), and
// the selection. A note left and shown again later (back,
// forward, its tab) goes back there; a note just opened starts at its top.
function getViewPosition() {
  if (!view) return null;
  const edge = view.scrollDOM.getBoundingClientRect().top;
  const line = view.lineBlockAtHeight(Math.max(0, edge - view.documentTop));
  // Measured from the caret's box at the line's start, which is what scrollIntoView lines up
  // again; negative above the first line, while the editor's top padding was in sight.
  const caret = view.coordsAtPos(line.from, 1);
  const offset = caret ? edge - caret.top : edge - view.documentTop - line.top;
  const range = view.state.selection.main;
  return JSON.stringify({ top: line.from, offset, anchor: range.anchor, head: range.head });
}

function setViewPosition(position) {
  if (!view) return;
  const length = view.state.doc.length;
  const clamp = value => Math.max(0, Math.min(Number(value) || 0, length));
  if (!position) {
    view.dispatch({ selection: EditorSelection.cursor(0) });
    view.scrollDOM.scrollTop = 0;
    return;
  }
  // As CodeMirror's own scroll snapshots: that line at the top, the same px past it, which
  // holds even while the heights of the lines not drawn yet are only estimated.
  view.dispatch({
    selection: EditorSelection.single(clamp(position.anchor), clamp(position.head)),
    effects: EditorView.scrollIntoView(clamp(position.top), { y: "start", yMargin: -(Number(position.offset) || 0) })
  });
}

window.JylosEditor = {
  initialize,
  setDocument,
  replaceDocument,
  getSelectedText: () => view ? view.state.sliceDoc(selectedRange().from, selectedRange().to) : "",
  getSelectionFrom: () => view ? selectedRange().from : 0,
  getSelectionTo: () => view ? selectedRange().to : 0,
  getCaretPosition: () => view ? selectedRange().head : 0,
  // Document position under a point of the page (diagnostics, tests): -1 when none.
  positionAt: (x, y) => view ? (view.posAtCoords({ x, y }) ?? -1) : -1,
  replaceSelection,
  replaceRange,
  scrollToOffset,
  getViewPosition,
  setViewPosition,
  focus: () => view?.focus(),
  undo: () => Boolean(view && !view.state.readOnly && undo(view)),
  redo: () => Boolean(view && !view.state.readOnly && redo(view)),
  cut: cutSelection,
  copy: copySelection,
  paste: pasteClipboard,
  selectAll,
  canUndo: () => Boolean(view && undoDepth(view.state) > 0),
  canRedo: () => Boolean(view && redoDepth(view.state) > 0),
  isEditable: () => Boolean(view && !view.state.readOnly),
  hasSelection: () => Boolean(view && !selectedRange().empty),
  hasEditorFocus: () => Boolean(view?.hasFocus),
  openSearch: () => Boolean(view && openSearchPanel(view)),
  openReplace: () => {
    if (!view) return false;
    openSearchPanel(view);
    const replaceInput = view.dom.querySelector('.cm-search input[name="replace"]');
    if (replaceInput) {
      replaceInput.focus();
      replaceInput.select();
    }
    return true;
  },
  setTheme(config) {
    window.__jylosEditorConfig = { ...window.__jylosEditorConfig, ...config };
    view?.dispatch({ effects: [
      themeCompartment.reconfigure(editorTheme(window.__jylosEditorConfig)),
      highlightCompartment.reconfigure(syntaxHighlighting(editorHighlight(window.__jylosEditorConfig)))
    ] });
  },
  setFontSize(size) {
    window.__jylosEditorConfig.fontSize = size;
    view?.dispatch({ effects: fontCompartment.reconfigure(fontTheme(size)) });
  },
  setAutocompleteTitles(titles) {
    setLinkTitles(titles);
  },
  /** The notes [[ suggests: { name, folder, link, aliases } each (see link-suggest.js). */
  setLinkSuggestions(notes) {
    setLinkNotes(notes);
  },
  setLabels(labels) {
    window.__jylosEditorConfig.labels = labels || {};
    view?.dispatch({ effects: phraseCompartment.reconfigure(EditorState.phrases.of(labels || {})) });
  },
  setBlockRenders(renders) {
    view?.dispatch({ effects: setBlockRenders.of(renders || {}) });
  },
  setMathReady() {
    view?.dispatch({ effects: setMathReady.of(true) });
  },
  // The host's answer to javaEditor.convertImage(id, source): a PNG data URI, or "".
  imageConverted,
  setLivePreviewEnabled(enabled) {
    window.__jylosEditorConfig.livePreview = Boolean(enabled);
    view?.dispatch({ effects: presentationCompartment.reconfigure(enabled ? livePreview() : []) });
  },
  setReadableLineLength(enabled) {
    window.__jylosEditorConfig.readableLineLength = Boolean(enabled);
    view?.dispatch({ effects: themeCompartment.reconfigure(editorTheme(window.__jylosEditorConfig)) });
  },
  setEditable(editable) {
    const enabled = Boolean(editable);
    window.__jylosEditorConfig.editable = enabled;
    view?.dispatch({ effects: editableCompartment.reconfigure(editableExtensions(enabled)) });
  },
  isLivePreviewEnabled: () => Boolean(window.__jylosEditorConfig?.livePreview)
};

// Exported for tests only, so the `==mark==` parser extension can be
// exercised directly against @codemirror/lang-markdown without going through
// the WebView bridge.
export { markExtension };
