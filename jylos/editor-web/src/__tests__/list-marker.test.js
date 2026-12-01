import { afterEach, describe, expect, it } from "vitest";
import { markdown } from "@codemirror/lang-markdown";
import { GFM } from "@lezer/markdown";
import { EditorState } from "@codemirror/state";
import { EditorView } from "@codemirror/view";
import { markExtension } from "../editor.js";
import { blockRenderField, livePreview, setEditorFocus } from "../live-preview.js";

// A list's bullet in live preview is in the muted text colour: the accent is for what can be
// clicked (docs/BRAND.md), and a bullet cannot.

const views = [];

afterEach(() => {
  views.splice(0).forEach((view) => view.destroy());
  document.body.innerHTML = "";
});

function makeView(doc, anchor) {
  const parent = document.createElement("div");
  document.body.appendChild(parent);
  const view = new EditorView({
    state: EditorState.create({
      doc,
      selection: { anchor },
      extensions: [markdown({ extensions: [GFM, markExtension] }), blockRenderField, livePreview()]
    }),
    parent
  });
  views.push(view);
  view.dispatch({ effects: setEditorFocus.of(true) });
  return view;
}

/** The declarations of every style rule whose selector names this class. */
function rulesFor(className) {
  const text = [...document.querySelectorAll("style")].map((s) => s.textContent).join("\n");
  return text.split("}").filter((rule) => rule.split("{")[0].includes(`.${className}`))
    .map((rule) => rule.split("{")[1] || "").join("\n");
}

describe("list bullets in live preview", () => {
  it("are drawn in the muted text colour, not the accent", () => {
    const doc = "- uno\n- dos\n\nTexto aparte";
    const view = makeView(doc, doc.length);

    expect(view.dom.querySelectorAll(".cm-live-list-marker").length).toBe(2);
    const rules = rulesFor("cm-live-list-marker");
    expect(rules).toContain("var(--jylos-muted)");
    expect(rules).not.toContain("var(--jylos-accent)");
  });
});
