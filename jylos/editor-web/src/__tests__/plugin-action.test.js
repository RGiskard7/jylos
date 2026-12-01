import { afterEach, describe, expect, it, vi } from "vitest";
import { markdown } from "@codemirror/lang-markdown";
import { GFM } from "@lezer/markdown";
import { EditorState } from "@codemirror/state";
import { EditorView } from "@codemirror/view";
import { markExtension } from "../editor.js";
import { blockRenderField, livePreview, setBlockRenders, setEditorFocus } from "../live-preview.js";

// A plugin's rendered block may hold an element marked with data-jylos-action (Dataview's
// task checkboxes): a click on it goes to the app as that action, instead of putting the
// cursor into the block.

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

const BLOCK = "```dataview\nTASK\n```";
const ACTION = "jylos://plugin/dataview/toggle?line=3";

afterEach(() => {
  delete window.javaEditor;
});

describe("plugin actions in rendered blocks", () => {
  it("sends a click on a marked element to the app and leaves the cursor where it was", () => {
    const pluginAction = vi.fn();
    window.javaEditor = { pluginAction };
    const view = makeView(`Intro.\n\n${BLOCK}\n\nOutro.`);
    const end = view.state.doc.length;
    view.dispatch({
      selection: { anchor: end },
      effects: setBlockRenders.of({ "dataview\nTASK": `<input type="checkbox" class="box" data-jylos-action="${ACTION}"> Pack` })
    });

    const box = view.contentDOM.querySelector("input.box");
    expect(box).not.toBeNull();
    box.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, button: 0 }));
    box.dispatchEvent(new MouseEvent("click", { bubbles: true, button: 0 }));

    expect(pluginAction).toHaveBeenCalledTimes(1);
    expect(pluginAction).toHaveBeenCalledWith(ACTION);
    expect(view.state.selection.main.head).toBe(end);
    view.destroy();
  });

  it("lets the controls of an interactive block work without putting the cursor into it", () => {
    const view = makeView(`Intro.\n\n${BLOCK}\n\nOutro.`);
    const end = view.state.doc.length;
    view.dispatch({
      selection: { anchor: end },
      effects: setBlockRenders.of({ "dataview\nTASK": `<div data-jylos-interactive><input type="radio" id="m0" name="m" checked><input type="radio" id="m1" name="m"><label class="next" for="m1">›</label></div>` })
    });
    const next = view.contentDOM.querySelector("label.next");
    next.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, button: 0 }));
    next.click();
    expect(view.contentDOM.querySelector("#m1").checked).toBe(true);
    expect(view.state.selection.main.head).toBe(end);
    view.destroy();
  });

  it("still puts the cursor into the block on a click elsewhere in it", () => {
    const pluginAction = vi.fn();
    window.javaEditor = { pluginAction };
    const view = makeView(`Intro.\n\n${BLOCK}\n\nOutro.`);
    view.dispatch({
      selection: { anchor: view.state.doc.length },
      effects: setBlockRenders.of({ "dataview\nTASK": `<input type="checkbox" data-jylos-action="${ACTION}"> <span class="text">Pack</span>` })
    });
    view.contentDOM.querySelector("span.text").dispatchEvent(new MouseEvent("mousedown", { bubbles: true, button: 0 }));
    expect(pluginAction).not.toHaveBeenCalled();
    expect(view.state.selection.main.head).toBeLessThan(view.state.doc.length);
    view.destroy();
  });
});
