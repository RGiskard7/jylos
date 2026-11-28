import { describe, expect, it } from "vitest";
import { markdown } from "@codemirror/lang-markdown";
import { GFM } from "@lezer/markdown";
import { EditorState } from "@codemirror/state";
import { EditorView } from "@codemirror/view";
import { markExtension } from "../editor.js";
import { blockRenderField, livePreview, setBlockRenders, setEditorFocus } from "../live-preview.js";

// Inline code a plugin renders (Dataview's `= expression`): the host sends its HTML keyed
// "inline\n" + the trimmed code (EditorBlockRenderSupport.inlineKey), and Live Preview shows
// it in place of the code while the cursor is elsewhere.

function makeView(doc) {
  const parent = document.createElement("div");
  document.body.appendChild(parent);
  const view = new EditorView({
    state: EditorState.create({
      doc,
      extensions: [markdown({ extensions: [GFM, markExtension] }), blockRenderField, livePreview()]
    }),
    parent
  });
  view.dispatch({ effects: setEditorFocus.of(true) });
  return view;
}

const DOC = "Value `= 1 + 1` here and ``= two`` there, `plain` too.";

describe("plugin-rendered inline code", () => {
  it("shows the rendered HTML in place of the code", () => {
    const view = makeView(DOC);
    view.dispatch({
      selection: { anchor: view.state.doc.length },
      effects: setBlockRenders.of({ "inline\n= 1 + 1": "<b>2</b>", "inline\n= two": "<i>dos</i>" })
    });

    const rendered = [...view.contentDOM.querySelectorAll(".cm-live-inline-render")].map(span => span.innerHTML);
    expect(rendered).toEqual(["<b>2</b>", "<i>dos</i>"]);
    expect(view.contentDOM.textContent).not.toContain("= 1 + 1");
    expect(view.contentDOM.textContent).toContain("plain");
    view.destroy();
  });

  it("shows the code while the cursor is in it", () => {
    const view = makeView(DOC);
    const inside = DOC.indexOf("= 1 + 1") + 2;
    view.dispatch({
      selection: { anchor: inside },
      effects: setBlockRenders.of({ "inline\n= 1 + 1": "<b>2</b>", "inline\n= two": "<i>dos</i>" })
    });

    const rendered = [...view.contentDOM.querySelectorAll(".cm-live-inline-render")].map(span => span.innerHTML);
    expect(rendered).toEqual(["<i>dos</i>"]);
    expect(view.contentDOM.textContent).toContain("= 1 + 1");
    view.destroy();
  });

  it("leaves code without a rendered result as code", () => {
    const view = makeView(DOC);
    view.dispatch({ selection: { anchor: view.state.doc.length }, effects: setBlockRenders.of({}) });
    expect(view.contentDOM.querySelectorAll(".cm-live-inline-render").length).toBe(0);
    expect(view.contentDOM.textContent).toContain("= 1 + 1");
    view.destroy();
  });
});
