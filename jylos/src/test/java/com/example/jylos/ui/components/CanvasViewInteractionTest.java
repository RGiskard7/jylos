package com.example.jylos.ui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.example.jylos.tests.FxTestSupport.onFx;

import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;
import com.example.jylos.ui.web.HtmlView;
import com.example.jylos.util.CanvasModel;
import com.example.jylos.util.CanvasModel.CanvasNode;
import com.example.jylos.workspace.CanvasViewStore.View;

import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Labeled;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Polygon;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Using the canvas as in Obsidian: edges are curves, a box dragged on the background selects
 * the cards it touches, the selection moves, is deleted, copied and pasted together, cards
 * snap to the grid and to other cards (with a saved switch), the wheel pans and Cmd/Ctrl +
 * wheel zooms.
 */
class CanvasViewInteractionTest {

    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");

    /** a and b side by side with an edge a → b; c under a. */
    private static final String DOC = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
              {"id":"b","type":"text","x":400,"y":0,"width":200,"height":100,"text":"B"},
              {"id":"c","type":"text","x":0,"y":400,"width":200,"height":100,"text":"C"}
            ],"edges":[
              {"id":"ab","fromNode":"a","fromSide":"right","toNode":"b","toSide":"left"}
            ]}""";

    private Preferences prefs;

    @BeforeEach
    void freshPreferences() {
        prefs = Preferences.userRoot().node("/com/example/jylos/test/" + UUID.randomUUID());
    }

    @AfterEach
    void dropPreferences() throws Exception {
        // Back to the user's before removing the node: other canvases built later read them.
        CanvasView.usePreferences(null);
        prefs.removeNode();
    }

    @Test
    void anEdgeIsACurveLeavingAndEnteringTheCardsAtTheirSides() throws Exception {
        assumeFx();
        List<Double> curve = onFx(() -> {
            Fixture f = new Fixture(DOC);
            Node edge = f.view.lookup(".canvas-edge");
            assertTrue(edge instanceof CubicCurve, "edge drawn as " + edge);
            CubicCurve c = (CubicCurve) edge;
            return List.of(c.getStartX(), c.getStartY(), c.getControlX1(), c.getControlX2(), c.getEndX(), c.getEndY());
        });
        // From a's right side (200,50) to b's left side (400,50), bending 100 out of each.
        assertEquals(List.of(200.0, 50.0, 300.0, 300.0, 400.0, 50.0), curve);
    }

    @Test
    void aBoxDraggedOnTheBackgroundSelectsTheCardsItTouches() throws Exception {
        assumeFx();
        List<String> selected = onFx(() -> {
            Fixture f = new Fixture(DOC);
            Point2D from = f.sceneOf("a", -0.1, -0.1);
            Point2D to = f.sceneOf("b", 0.5, 0.5);
            f.dragOnBackground(from, to, MouseButton.PRIMARY);
            return f.selected();
        });
        assertEquals(List.of("a", "b"), selected);
    }

    @Test
    void clickingSelectsOneCardAndShiftClickingAddsAnother() throws Exception {
        assumeFx();
        List<List<String>> steps = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            List<String> one = f.selected();
            f.click("c", true);
            List<String> two = f.selected();
            f.click("b", false);
            return List.of(one, two, f.selected());
        });
        assertEquals(List.of(List.of("a"), List.of("a", "c"), List.of("b")), steps);
    }

    @Test
    void draggingASelectedCardMovesTheWholeSelection() throws Exception {
        assumeFx();
        prefs.putBoolean("canvas.snapToGrid", false);
        prefs.putBoolean("canvas.snapToObjects", false);
        List<Double> moved = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.click("b", true);
            double scale = f.scale();
            f.dragCard("a", 100 * scale, 50 * scale);
            assertEquals(List.of("a", "b"), f.selected(), "still both selected after the drag");
            return List.of(f.node("a").x(), f.node("a").y(), f.node("b").x(), f.node("b").y(),
                    f.node("c").x(), f.node("c").y());
        });
        assertEquals(List.of(100.0, 50.0, 500.0, 50.0, 0.0, 400.0), moved);
    }

    @Test
    void aMovedCardSnapsToTheCardsAroundItUnlessSnappingIsSwitchedOff() throws Exception {
        assumeFx();
        // 7 right and 5 down of where it was: c's left edge and b's top edge pull it back.
        assertEquals(List.of(0.0, 0.0), nudgeA(7, 5));
        onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.setting("canvas.snap_to_objects").setSelected(false);
            f.setting("canvas.snap_to_grid").setSelected(false);
            return null;
        });
        assertFalse(prefs.getBoolean("canvas.snapToObjects", true), "the switch is saved");
        assertEquals(List.of(7.0, 5.0), nudgeA(7, 5), "a new canvas reads the saved switch");
    }

    private List<Double> nudgeA(double dx, double dy) throws Exception {
        return onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.dragCard("a", dx * f.scale(), dy * f.scale());
            return List.of(f.node("a").x(), f.node("a").y());
        });
    }

    @Test
    void deleteRemovesEveryCardSelected() throws Exception {
        assumeFx();
        List<String> left = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.click("b", true);
            f.key(KeyCode.DELETE, false);
            return f.document.nodes().stream().map(CanvasNode::id).toList();
        });
        assertEquals(List.of("c"), left);
    }

    @Test
    void copyAndPasteDuplicatesTheSelectionWithItsEdgesAndSelectsTheCopy() throws Exception {
        assumeFx();
        List<Object> result = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.click("b", true);
            f.key(KeyCode.C, true);
            f.key(KeyCode.V, true);
            List<String> copies = f.selected();
            return List.of(f.document.nodes().size(), f.document.edges().size(), copies,
                    copies.stream().map(id -> f.node(id).x()).sorted().toList());
        });
        assertEquals(5, result.get(0));
        assertEquals(2, result.get(1), "the edge between them is copied too");
        @SuppressWarnings("unchecked")
        List<String> copies = (List<String>) result.get(2);
        assertEquals(2, copies.size());
        assertFalse(copies.contains("a") || copies.contains("b"), "the copies are selected: " + copies);
        assertEquals(List.of(30.0, 430.0), result.get(3));
    }

    @Test
    void theWheelPansAndCmdOrCtrlWheelZooms() throws Exception {
        assumeFx();
        List<Double> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            Bounds before = f.boxInScene("a");
            f.scroll(0, -100, false);
            Bounds panned = f.boxInScene("a");
            f.scroll(0, 100, true);
            Bounds zoomed = f.boxInScene("a");
            return List.of(panned.getMinY() - before.getMinY(), panned.getWidth() - before.getWidth(),
                    zoomed.getWidth() - panned.getWidth());
        });
        assertTrue(seen.get(0) < -50, "scrolling down moves the canvas up: " + seen);
        assertEquals(0.0, seen.get(1), 1e-6, "without zooming");
        assertNotEquals(0.0, seen.get(2), "Cmd/Ctrl + wheel zooms");
    }

    @Test
    void shiftOneFitsTheWholeCanvasInViewAsTheFitButtonDoes() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.show();
            f.scroll(0, 300, true);
            f.scroll(0, -400, false);
            View moved = f.view.currentView();

            f.shiftOnly(KeyCode.DIGIT1, "!");
            View afterShiftOne = f.view.currentView();
            Bounds seenArea = f.viewport.localToScene(f.viewport.getLayoutBounds());
            boolean allInView = f.ids().stream().map(f::boxInScene).allMatch(seenArea::contains);

            f.scroll(0, -400, false);
            View movedAgain = f.view.currentView();
            f.key(KeyCode.DIGIT1, false);
            View afterOne = f.view.currentView();
            f.keyShift(KeyCode.DIGIT1);
            View afterShortcutShiftOne = f.view.currentView();

            for (Node node : f.view.lookupAll(".button")) {
                if (node instanceof Button button && button.getTooltip() != null
                        && "Fit to content (Shift+1)".equals(button.getTooltip().getText())) {
                    button.fire();
                }
            }
            View fitButton = f.view.currentView();
            f.close();
            return List.of(moved.equals(afterShiftOne), allInView, rounded(afterShiftOne).equals(rounded(fitButton)),
                    afterOne.equals(movedAgain), afterShortcutShiftOne.equals(movedAgain));
        });
        assertEquals(List.of(false, true, true, true, true), seen,
                "[moved stays, all cards in view, as the fit button, plain 1 does nothing, Cmd/Ctrl+Shift+1 neither]");
    }

    @Test
    void shiftOneWhileWritingInACardWritesAndLeavesTheViewAlone() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.show();
            f.scroll(0, -400, false);
            View moved = f.view.currentView();
            Method edit = CanvasView.class.getDeclaredMethod("editTextNode", String.class);
            edit.setAccessible(true);
            edit.invoke(f.view, "a");
            Node editor = f.view.lookup(".canvas-node-editor");
            editor.requestFocus();
            KeyEvent shiftOne = new KeyEvent(KeyEvent.KEY_PRESSED, "!", "!", KeyCode.DIGIT1, true, false, false, false);
            Event.fireEvent(editor, shiftOne);
            View after = f.view.currentView();
            f.close();
            return List.of(editor != null, after.equals(moved));
        });
        assertEquals(List.of(true, true), seen);
    }

    @Test
    void aCardsMenuBringsItToTheFrontOrSendsItToTheBackAndItCanBeUndone() throws Exception {
        assumeFx();
        String doc = """
                {"nodes":[
                  {"id":"g1","type":"group","x":-50,"y":-50,"width":400,"height":300,"label":"G1"},
                  {"id":"g2","type":"group","x":-40,"y":-40,"width":400,"height":300,"label":"G2"},
                  {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
                  {"id":"b","type":"text","x":100,"y":50,"width":200,"height":100,"text":"B"}
                ],"edges":[]}""";
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc);
            f.show();
            List<Object> out = new ArrayList<>();
            f.cardMenu("a");
            out.add(f.openMenuItem("canvas.bring_to_front").isDisable() + "/"
                    + f.openMenuItem("canvas.send_to_back").isDisable());
            f.openMenuItem("canvas.bring_to_front").fire();
            out.add(f.ids());
            out.add(f.drawnAbove("a", "b"));
            out.add(f.view.hasUnsavedChanges());
            f.cardMenu("a");
            out.add(f.openMenuItem("canvas.bring_to_front").isDisable() + "/"
                    + f.openMenuItem("canvas.send_to_back").isDisable());
            f.closeMenus();
            f.key(KeyCode.Z, true);
            out.add(f.ids());
            out.add(f.drawnAbove("a", "b"));
            f.cardMenu("g2");
            f.openMenuItem("canvas.send_to_back").fire();
            out.add(f.ids());
            out.add(f.drawnAbove("g1", "g2"));
            f.close();
            return out;
        });
        assertEquals(List.of("false/true", List.of("g1", "g2", "b", "a"), true, true, "true/false",
                List.of("g1", "g2", "a", "b"), false, List.of("g2", "g1", "a", "b"), true), seen);
    }

    @Test
    void fittingBringsInTheCardsAtNegativeCoordinatesTooCentred() throws Exception {
        assumeFx();
        // As a canvas made elsewhere often is: a group starting left of and above the origin.
        // Taller than wide for the view, so it fits by its height and centring sideways matters.
        String doc = """
                {"nodes":[
                  {"id":"g","type":"group","x":-40,"y":-60,"width":1000,"height":1400,"label":"Proyecto"},
                  {"id":"a","type":"text","x":0,"y":0,"width":380,"height":220,"text":"A"},
                  {"id":"b","type":"text","x":560,"y":40,"width":360,"height":200,"text":"B"}
                ],"edges":[]}""";
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc);
            f.show();
            List<Object> out = new ArrayList<>(inViewAndCentred(f));
            f.scroll(0, -400, false);
            f.shiftOnly(KeyCode.DIGIT1, "!");
            out.addAll(inViewAndCentred(f));
            f.close();
            return out;
        });
        assertEquals(List.of(true, true, true, true), seen, "[all in view, centred] on opening and after Shift+1");
    }

    /** Whether every card is in view, and the group as far from the left side as from the right. */
    private static List<Boolean> inViewAndCentred(Fixture f) {
        Bounds seenArea = f.viewport.localToScene(f.viewport.getLayoutBounds());
        Bounds group = f.boxInScene("g");
        return List.of(f.ids().stream().map(f::boxInScene).allMatch(seenArea::contains),
                Math.abs((group.getMinX() - seenArea.getMinX()) - (seenArea.getMaxX() - group.getMaxX())) < 1);
    }

    private static View rounded(View view) {
        return new View(Math.round(view.x() * 100) / 100.0, Math.round(view.y() * 100) / 100.0,
                Math.round(view.zoom() * 1000) / 1000.0);
    }

    @Test
    void theMiddleButtonPansWhileTheLeftButtonSelects() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            Bounds before = f.boxInScene("c");
            Point2D empty = f.sceneOf("b", 0.5, 4.0);
            f.dragOnBackground(empty, empty.add(0, -150), MouseButton.MIDDLE);
            double middle = f.boxInScene("c").getMinY() - before.getMinY();
            Bounds after = f.boxInScene("c");
            f.dragOnBackground(empty, empty.add(0, -150), MouseButton.PRIMARY);
            return List.of(middle, f.boxInScene("c").getMinY() - after.getMinY());
        });
        assertEquals(-150.0, (Double) seen.get(0), 1e-6, "middle drag pans");
        assertEquals(0.0, (Double) seen.get(1), 1e-6, "left drag draws a selection box instead");
    }

    /**
     * As in Obsidian: dragging with the right button pans, and a right click that does not move
     * opens the menu. JavaFX asks for the menu on press (macOS) or on release (Windows); either
     * way a drag must not leave a menu behind.
     */
    @Test
    void theRightButtonPansWhenDraggedAndOpensTheMenuWhenItDoesNot() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.show();
            Bounds before = f.boxInScene("c");
            Point2D empty = f.sceneOf("b", 0.5, 4.0);
            f.rightDrag(empty, empty.add(0, -150), true);
            f.rightDrag(empty, empty.add(0, -150), false);
            double panned = f.boxInScene("c").getMinY() - before.getMinY();
            int menusAfterDrags = f.openMenus();
            f.rightDrag(empty, empty, false);
            int menusAfterClick = f.openMenus();
            f.close();
            return List.of(panned, menusAfterDrags, menusAfterClick);
        });
        assertEquals(List.of(-300.0, 0, 1), seen);
    }

    /** Only one menu is open at a time, and pressing the canvas closes it. */
    @Test
    void onlyOneMenuIsOpenAndPressingTheCanvasClosesIt() throws Exception {
        assumeFx();
        List<Integer> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.show();
            Point2D empty = f.sceneOf("b", 0.5, 4.0);
            f.rightDrag(empty, empty, false);
            f.rightDrag(empty.add(40, 0), empty.add(40, 0), false);
            int afterTwo = f.openMenus();
            f.dragOnBackground(empty.add(80, 0), empty.add(80, 0), MouseButton.PRIMARY);
            int afterPress = f.openMenus();
            f.close();
            return List.of(afterTwo, afterPress);
        });
        assertEquals(List.of(1, 0), seen);
    }

    @Test
    void shiftWheelPansSideways() throws Exception {
        assumeFx();
        List<Double> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            Bounds before = f.boxInScene("a");
            f.scrollShift(0, -100);
            Bounds after = f.boxInScene("a");
            return List.of(after.getMinX() - before.getMinX(), after.getMinY() - before.getMinY());
        });
        assertTrue(seen.get(0) < -50, "Shift + wheel moves the canvas sideways: " + seen);
        assertEquals(0.0, seen.get(1), 1e-6, "and not up or down");
    }

    @Test
    void cmdZUndoesAndCmdShiftZRedoes() throws Exception {
        assumeFx();
        List<List<String>> steps = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.key(KeyCode.DELETE, false);
            List<String> deleted = f.ids();
            f.key(KeyCode.Z, true);
            List<String> undone = f.ids();
            f.keyShift(KeyCode.Z);
            return List.of(deleted, undone, f.ids());
        });
        assertEquals(List.of(List.of("b", "c"), List.of("a", "b", "c"), List.of("b", "c")), steps);
    }

    @Test
    void draggingFromASideOfACardOntoAnotherConnectsThemByTheSidesThatFaceEachOther() throws Exception {
        assumeFx();
        List<String> edge = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.dragFromHandle("a", "bottom", f.sceneOf("c", 0.5, 0.5));
            return f.document.edges().stream().filter(e -> !e.id().equals("ab"))
                    .map(e -> e.fromNode() + ":" + e.fromSide() + "->" + e.toNode() + ":" + e.toSide()).toList();
        });
        assertEquals(List.of("a:bottom->c:top"), edge);
    }

    @Test
    void droppingAnEdgeOnTheEmptyCanvasOffersACardThatComesConnected() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.show();
            f.click("b", false);
            Point2D empty = f.sceneOf("b", 0.5, 4.5);
            f.dragFromHandle("b", "bottom", empty);
            MenuItem addText = f.openMenuItem("canvas.add_text");
            addText.fire();
            List<String> ids = f.ids();
            String added = ids.stream().filter(id -> !List.of("a", "b", "c").contains(id)).findFirst().orElse("none");
            String edge = f.document.edges().stream().filter(e -> e.toNode().equals(added))
                    .map(e -> e.fromNode() + ":" + e.fromSide() + "->new:" + e.toSide()).findFirst().orElse("no edge");
            boolean editing = f.view.lookup(".canvas-node-editor") != null;
            f.close();
            return List.of(ids.size(), edge, editing);
        });
        assertEquals(List.of(4, "b:bottom->new:top", true), seen);
    }

    @Test
    void aCardResizesFromItsLeftSideKeepingItsRightSide() throws Exception {
        assumeFx();
        prefs.putBoolean("canvas.snapToGrid", false);
        List<Double> size = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.click("a", false);
            f.dragResize("left", -40 * f.scale(), 0);
            return List.of(f.node("a").x(), f.node("a").width(), f.node("a").height());
        });
        assertEquals(List.of(-40.0, 240.0, 100.0), size);
    }

    @Test
    void theConnectionPointsOfACardShowWhileThePointerIsOverIt() throws Exception {
        assumeFx();
        List<Boolean> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            boolean before = f.handleVisible("c", "top");
            f.moveTo(f.sceneOf("c", 0.5, 0.5));
            boolean over = f.handleVisible("c", "top");
            f.moveTo(f.sceneOf("c", 0.5, 3.0));
            return List.of(before, over, f.handleVisible("c", "top"));
        });
        assertEquals(List.of(false, true, false), seen);
    }

    // ── Fixture ────────────────────────────────────────────────────────────

    /** a, b and c in a row: "plain" a → b keeps the default ends, "both" b → c has two arrows, "none" a → c none. */
    private static final String ENDS = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
              {"id":"b","type":"text","x":400,"y":0,"width":200,"height":100,"text":"B"},
              {"id":"c","type":"text","x":800,"y":0,"width":200,"height":100,"text":"C"}
            ],"edges":[
              {"id":"plain","fromNode":"a","fromSide":"right","toNode":"b","toSide":"left"},
              {"id":"both","fromNode":"b","fromSide":"right","toNode":"c","toSide":"left","fromEnd":"arrow","toEnd":"arrow"},
              {"id":"none","fromNode":"a","fromSide":"bottom","toNode":"c","toSide":"bottom","toEnd":"none"}
            ]}""";

    @Test
    void eachEdgeShowsTheArrowsItsEndsSay() throws Exception {
        assumeFx();
        List<String> arrows = onFx(() -> visibleArrows(new Fixture(ENDS)));
        assertEquals(List.of("both:end", "both:start", "plain:end"), arrows);
    }

    @Test
    void theStartArrowPointsBackIntoTheCardTheEdgeLeaves() throws Exception {
        assumeFx();
        List<Double> tips = onFx(() -> {
            Fixture f = new Fixture(ENDS);
            List<Double> out = new ArrayList<>();
            for (Node node : f.view.lookupAll(".canvas-edge-arrow")) {
                if (node instanceof Polygon arrow
                        && "both:start".equals(node.getProperties().get(CanvasView.EDGE_ARROW_KEY))) {
                    // The tip is the first point: on b's right side (600, 50).
                    out.add(arrow.getPoints().get(0));
                    out.add(arrow.getPoints().get(1));
                    // And the base lies to the right of the tip, along the curve.
                    out.add(arrow.getPoints().get(2) - arrow.getPoints().get(0) > 0 ? 1.0 : -1.0);
                }
            }
            return out;
        });
        assertEquals(List.of(600.0, 50.0, 1.0), tips);
    }

    @Test
    void theEdgeMenuSetsItsDirection() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(ENDS);
            f.show();
            List<Object> out = new ArrayList<>();
            for (String direction : List.of("both", "none", "one")) {
                f.edgeMenu("plain");
                f.openMenuItem("canvas.edge.direction." + direction).fire();
                CanvasModel.CanvasEdge plain = f.document.edges().stream().filter(e -> e.id().equals("plain"))
                        .findFirst().orElseThrow();
                out.add(direction + ":" + plain.arrowAtStart() + "," + plain.arrowAtEnd() + ":"
                        + visibleArrows(f).stream().filter(a -> a.startsWith("plain:")).toList());
            }
            f.close();
            return out;
        });
        assertEquals(List.of("both:true,true:[plain:end, plain:start]", "none:false,false:[]",
                "one:false,true:[plain:end]"), seen);
    }

    private static List<String> visibleArrows(Fixture f) {
        return f.view.lookupAll(".canvas-edge-arrow").stream()
                .filter(Node::isVisible)
                .map(node -> String.valueOf(node.getProperties().get(CanvasView.EDGE_ARROW_KEY)))
                .sorted().toList();
    }

    @Test
    void aFileCardWithASubpathShowsOnlyThatSection() throws Exception {
        assumeFx();
        Path dir = Files.createTempDirectory("canvas-subpath");
        Files.writeString(dir.resolve("Plan.md"), """
                # Plan

                Intro text.

                ## First

                Text of the first section.

                ## Second

                Only this section. ^blk

                ### Deeper

                Still inside the second.

                ## Third

                After it.
                """);
        String doc = """
                {"nodes":[
                  {"id":"sec","type":"file","x":0,"y":0,"width":300,"height":300,"file":"Plan.md","subpath":"#Second"},
                  {"id":"blk","type":"file","x":400,"y":0,"width":300,"height":300,"file":"Plan.md","subpath":"#^blk"},
                  {"id":"all","type":"file","x":800,"y":0,"width":300,"height":300,"file":"Plan.md"},
                  {"id":"gone","type":"file","x":0,"y":400,"width":300,"height":300,"file":"Plan.md","subpath":"#Nowhere"}
                ],"edges":[]}""";
        List<String> texts = onFx(() -> {
            Fixture f = new Fixture(doc, ref -> dir.resolve(ref));
            return List.of(f.textOf("sec"), f.textOf("blk"), f.textOf("all"), f.textOf("gone"));
        });
        String sec = texts.get(0);
        assertTrue(sec.contains("Only this section") && sec.contains("Still inside the second"), sec);
        assertFalse(sec.contains("Text of the first section") || sec.contains("After it") || sec.contains("Intro"), sec);
        String blk = texts.get(1);
        assertTrue(blk.contains("Only this section"), blk);
        assertFalse(blk.contains("Still inside") || blk.contains("Text of the first"), blk);
        String all = texts.get(2);
        assertTrue(all.contains("Intro") && all.contains("After it"), all);
        String gone = texts.get(3);
        assertTrue(gone.contains("Nowhere"), gone);
        assertFalse(gone.contains("Intro") || gone.contains("Only this section"), gone);
    }

    @Test
    void aGroupShowsItsBackgroundImageAsItsStyleSays() throws Exception {
        assumeFx();
        Path dir = Files.createTempDirectory("canvas-background");
        BufferedImage png = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
        javax.imageio.ImageIO.write(png, "png", dir.resolve("b.png").toFile());
        String doc = """
                {"nodes":[
                  {"id":"cover","type":"group","x":0,"y":0,"width":300,"height":200,"background":"b.png"},
                  {"id":"ratio","type":"group","x":400,"y":0,"width":300,"height":200,"background":"b.png","backgroundStyle":"ratio"},
                  {"id":"repeat","type":"group","x":800,"y":0,"width":300,"height":200,"background":"b.png","backgroundStyle":"repeat"},
                  {"id":"plain","type":"group","x":0,"y":400,"width":300,"height":200},
                  {"id":"missing","type":"group","x":400,"y":400,"width":300,"height":200,"background":"nope.png"}
                ],"edges":[]}""";
        List<String> seen = onFx(() -> {
            Fixture f = new Fixture(doc, ref -> {
                Path p = dir.resolve(ref);
                return Files.exists(p) ? p : null;
            });
            List<String> out = new ArrayList<>();
            for (String id : List.of("cover", "ratio", "repeat", "plain", "missing")) {
                Region bg = (Region) f.box(id).lookup(".canvas-group-background");
                if (bg == null || bg.getBackground() == null || bg.getBackground().getImages().isEmpty()) {
                    out.add(id + ":none");
                    continue;
                }
                BackgroundImage image = bg.getBackground().getImages().get(0);
                String how = image.getSize().isCover() ? "cover"
                        : image.getSize().isContain() ? "contain"
                        : image.getRepeatX() == BackgroundRepeat.REPEAT ? "repeat" : "other";
                out.add(id + ":" + how + ":" + Math.round(bg.getWidth()) + "x" + Math.round(bg.getHeight())
                        + ":" + bg.isMouseTransparent());
            }
            return out;
        });
        assertEquals(List.of("cover:cover:300x200:true", "ratio:contain:300x200:true",
                "repeat:repeat:300x200:true", "plain:none", "missing:none"), seen);
    }

    @Test
    void aCardOfAnotherCanvasShowsAPictureOfIt() throws Exception {
        assumeFx();
        Path dir = Files.createTempDirectory("canvas-inner");
        Files.writeString(dir.resolve("Other.canvas"), """
                {"nodes":[
                  {"id":"x","type":"text","x":0,"y":0,"width":200,"height":100,"text":"Inner A"},
                  {"id":"y","type":"text","x":1600,"y":800,"width":200,"height":100,"text":"Inner B"}
                ],"edges":[{"id":"xy","fromNode":"x","toNode":"y"}]}""");
        String doc = """
                {"nodes":[
                  {"id":"cv","type":"file","x":0,"y":0,"width":400,"height":300,"file":"Other.canvas"}
                ],"edges":[]}""";
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc, ref -> Files.exists(dir.resolve(ref)) ? dir.resolve(ref) : null);
            Region card = f.box("cv");
            Node picture = card.lookup(".canvas-node-miniature");
            if (picture == null) {
                return List.of("no picture", f.textOf("cv"));
            }
            Bounds inCard = card.sceneToLocal(picture.localToScene(picture.getBoundsInLocal()));
            return List.of(f.textOf("cv").contains("Inner A") && f.textOf("cv").contains("Inner B"),
                    picture.lookupAll(".canvas-mini-card").size(), picture.lookupAll(".canvas-mini-edge").size(),
                    inCard.getMinX() >= -0.5 && inCard.getMaxX() <= card.getWidth() + 0.5
                            && inCard.getMinY() >= -0.5 && inCard.getMaxY() <= card.getHeight() + 0.5,
                    inCard.getWidth() > card.getWidth() / 2);
        });
        assertEquals(List.of(true, 2, 1, true, true), seen);
    }

    @Test
    void aPdfCardShowsItsFirstPageAndHowManyPagesItHas() throws Exception {
        assumeFx();
        Path dir = Files.createTempDirectory("canvas-pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.addPage(new PDPage());
            pdf.addPage(new PDPage());
            pdf.save(dir.resolve("doc.pdf").toFile());
        }
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(dir.resolve("one.pdf").toFile());
        }
        String doc = """
                {"nodes":[{"id":"p","type":"file","x":0,"y":0,"width":300,"height":400,"file":"doc.pdf"},
                  {"id":"q","type":"file","x":400,"y":0,"width":300,"height":400,"file":"one.pdf"}],"edges":[]}""";
        Fixture[] holder = new Fixture[1];
        onFx(() -> {
            holder[0] = new Fixture(doc, ref -> dir.resolve(ref));
            return null;
        });
        List<Object> seen = List.of();
        for (int i = 0; i < 50; i++) {
            seen = onFx(() -> {
                Node page = holder[0].box("p").lookup(".canvas-node-pdf-page");
                boolean drawn = page instanceof ImageView view && view.getImage() != null
                        && view.getImage().getWidth() > 0;
                String one = holder[0].textOf("q");
                return List.of(drawn, holder[0].textOf("p").contains("3 pages"),
                        one.contains("1 page") && !one.contains("1 pages"));
            });
            if (Boolean.TRUE.equals(seen.get(0)) && Boolean.TRUE.equals(seen.get(2))) {
                break;
            }
            Thread.sleep(100);
        }
        assertEquals(List.of(true, true, true), seen);
    }

    @Test
    void aLinkCardLoadsItsPageOnlyWhenAskedAndKeepsItWhenTheCanvasRedraws() throws Exception {
        assumeFx();
        Path dir = Files.createTempDirectory("canvas-link");
        Path page = dir.resolve("page.html");
        Files.writeString(page, "<html><body>Hello page</body></html>");
        String url = page.toUri().toString();
        String doc = """
                {"nodes":[
                  {"id":"l","type":"link","x":0,"y":0,"width":400,"height":300,"url":"%s"},
                  {"id":"t","type":"text","x":600,"y":0,"width":200,"height":100,"text":"T"}
                ],"edges":[]}""".formatted(url);
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc);
            boolean before = f.box("l").lookup(".canvas-node-web") != null;
            Button load = (Button) f.box("l").lookupAll(".button").stream()
                    .filter(n -> "canvas.link.load".equals(n.getUserData())).findFirst().orElse(null);
            if (load == null) {
                return List.of(before, "no load button");
            }
            load.fire();
            Node web = f.box("l").lookup(".canvas-node-web");
            String location = web instanceof HtmlView view ? view.location() : "no page";
            f.click("t", false);
            f.key(KeyCode.DELETE, false);
            Node after = f.box("l").lookup(".canvas-node-web");
            return List.of(before, location, after == web && after != null);
        });
        assertEquals(List.of(false, url, true), seen);
    }

    @Test
    void onlyATextCardsMenuOffersToConvertItIntoANote() throws Exception {
        assumeFx();
        String doc = """
                {"nodes":[
                  {"id":"t","type":"text","x":0,"y":0,"width":200,"height":100,"text":"T"},
                  {"id":"f","type":"file","x":400,"y":0,"width":200,"height":100,"file":"Plan.md"}
                ],"edges":[]}""";
        List<Boolean> offered = onFx(() -> {
            Fixture f = new Fixture(doc);
            f.show();
            List<Boolean> out = new ArrayList<>();
            for (String id : List.of("t", "f")) {
                f.cardMenu(id);
                boolean has;
                try {
                    f.openMenuItem("canvas.convert_to_note");
                    has = true;
                } catch (AssertionError none) {
                    has = false;
                }
                out.add(has);
            }
            f.close();
            return out;
        });
        assertEquals(List.of(true, false), offered);
    }

    @Test
    void convertingATextCardWritesItsTextToANewNoteAndTheCardShowsThatNote() throws Exception {
        assumeFx();
        String doc = """
                {"nodes":[
                  {"id":"t","type":"text","x":10,"y":20,"width":200,"height":100,"text":"# My idea\nMore."},
                  {"id":"o","type":"text","x":400,"y":0,"width":200,"height":100,"text":"O"}
                ],"edges":[{"id":"e","fromNode":"o","toNode":"t"}]}""";
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc);
            List<String> created = new ArrayList<>();
            f.view.setNoteCreator((name, text) -> {
                created.add(name + "=" + text);
                return name.equals("Refused") ? null : "Ideas/" + name + ".md";
            });
            String proposed = CanvasView.proposedNoteName("# My idea: v2/3\nMore.");
            boolean refused = f.view.convertToNote("t", "Refused");
            String stillText = f.node("t").type();
            boolean done = f.view.convertToNote("t", "My idea");
            CanvasNode card = f.node("t");
            return List.of(proposed, refused, stillText, done, created, card.type() + ":" + card.file(),
                    f.document.edges().get(0).toNode(), card.x() + "," + card.y());
        });
        assertEquals(List.of("My idea v2 3", false, "text", true,
                List.of("Refused=# My idea\nMore.", "My idea=# My idea\nMore."), "file:Ideas/My idea.md", "t", "10.0,20.0"),
                seen);
    }

    @Test
    void theCanvasExportsAsAnImageOfAllItsCardsAtTheScaleAsked() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            WritableImage one = f.view.exportImage(1.0);
            WritableImage two = f.view.exportImage(2.0);
            // DOC's cards take 600 x 500; the picture adds 40 around them.
            PixelReader pixels = one.getPixelReader();
            int corner = pixels.getArgb(2, 2);
            int marks = 0;
            for (int y = 40; y < 140; y++) {
                for (int x = 40; x < 240; x++) {
                    if (pixels.getArgb(x, y) != corner) {
                        marks++;
                    }
                }
            }
            return List.of((int) one.getWidth(), (int) one.getHeight(), (int) two.getWidth(), (int) two.getHeight(),
                    marks > 0);
        });
        assertEquals(List.of(680, 580, 1360, 1160, true), seen);
    }

    @Test
    void onlyWhatIsInViewCanBeExported() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            f.view.zoomToNode("a");
            Rectangle2D area = f.view.exportArea(false);
            WritableImage image = f.view.exportImage(new CanvasExport.Options(false, 1.0, false));
            WritableImage twice = f.view.exportImage(new CanvasExport.Options(false, 2.0, false));
            Bounds shown = f.viewport.getLayoutBounds();
            return List.of(Math.round(area.getMinX() + area.getWidth() / 2), Math.round(area.getMinY() + area.getHeight() / 2),
                    area.getWidth() > 200 && area.getWidth() < 680,
                    List.of((int) image.getWidth(), (int) image.getHeight()),
                    List.of((int) Math.round(shown.getWidth()), (int) Math.round(shown.getHeight())),
                    List.of((int) twice.getWidth(), (int) twice.getHeight()),
                    f.view.exportArea(true));
        });
        // Card a (0,0 200x100) fills the view, centred; at 1x the picture is as large as the view
        // on screen, at 2x twice; the whole canvas is its cards plus 40 around.
        assertEquals(List.of(100L, 50L, true), seen.subList(0, 3));
        assertEquals(seen.get(4), seen.get(3));
        @SuppressWarnings("unchecked")
        List<Integer> one = (List<Integer>) seen.get(3);
        assertEquals(List.of(one.get(0) * 2, one.get(1) * 2), seen.get(5));
        assertEquals(new Rectangle2D(-40, -40, 680, 580), seen.get(6));
    }

    @Test
    void aPictureTooLargeIsMadeSmallerNotRefused() throws Exception {
        assumeFx();
        List<Integer> seen = onFx(() -> {
            Fixture f = new Fixture("""
                    {"nodes":[{"id":"w","type":"text","x":0,"y":0,"width":20000,"height":100,"text":"Wide"}],"edges":[]}""");
            WritableImage image = f.view.exportImage(new CanvasExport.Options(true, 2.0, false));
            CanvasExport.Size said = f.view.exportSize(new CanvasExport.Options(true, 2.0, false));
            CanvasExport.Size small = new Fixture(DOC).view.exportSize(new CanvasExport.Options(true, 2.0, false));
            return List.of((int) image.getWidth(), (int) image.getHeight(), said.width(), said.height(),
                    said.reduced() ? 1 : 0, small.width(), small.height(), small.reduced() ? 1 : 0);
        });
        // 20080 x 180 at twice its size would be 40160 pixels wide; the dialog is told so.
        int height = (int) Math.round(180 * CanvasExport.MAX_SIDE / 20080.0);
        assertEquals(List.of(CanvasExport.MAX_SIDE, height, CanvasExport.MAX_SIDE, height, 1, 1360, 1160, 0), seen);
    }

    @Test
    void withTheTextHiddenTwoTextsOfTheSameShapeGiveTheSamePicture() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            CanvasExport.Options hidden = new CanvasExport.Options(true, 1.0, true);
            CanvasExport.Options shown = new CanvasExport.Options(true, 1.0, false);
            Fixture one = new Fixture(card("1234 5678"));
            Fixture two = new Fixture(card("8765 4321"));
            Fixture none = new Fixture(card(""));
            WritableImage before = one.view.exportImage(shown);
            boolean privateSame = samePixels(one.view.exportImage(hidden), two.view.exportImage(hidden));
            boolean shownSame = samePixels(before, two.view.exportImage(shown));
            boolean barsDrawn = !samePixels(one.view.exportImage(hidden), none.view.exportImage(hidden));
            boolean restored = samePixels(before, one.view.exportImage(shown));
            return List.of(privateSame, shownSame, barsDrawn, restored);
        });
        assertEquals(List.of(true, false, true, true), seen);
    }

    @Test
    void theLoadPageButtonOfALinkCardIsNotInThePicture() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture("""
                    {"nodes":[{"id":"l","type":"link","x":0,"y":0,"width":300,"height":200,"url":"https://example.org"}],"edges":[]}""");
            Node load = f.view.lookup(".canvas-link-load");
            load.setVisible(false);
            WritableImage without = f.view.exportImage(1.0);
            load.setVisible(true);
            WritableImage image = f.view.exportImage(1.0);
            return List.of(samePixels(without, image), load.isVisible());
        });
        assertEquals(List.of(true, true), seen);
    }

    @Test
    void theConnectionPointsOfTheCardUnderThePointerAreNotInThePicture() throws Exception {
        assumeFx();
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(DOC);
            // The tests load no style sheet: painted, as the app paints them.
            f.view.lookupAll(".canvas-connect-handle").forEach(h -> h.setStyle("-fx-background-color: red;"));
            WritableImage clean = f.view.exportImage(1.0);
            Bounds a = f.box("a").localToScene(f.box("a").getLayoutBounds());
            f.moveTo(new Point2D(a.getCenterX(), a.getCenterY()));
            boolean shown = f.handleVisible("a", "top");
            WritableImage image = f.view.exportImage(1.0);
            return List.of(shown, samePixels(clean, image), f.handleVisible("a", "top"));
        });
        assertEquals(List.of(true, true, true), seen);
    }

    private static String card(String text) {
        return "{\"nodes\":[{\"id\":\"t\",\"type\":\"text\",\"x\":0,\"y\":0,\"width\":300,\"height\":120,"
                + "\"text\":\"" + text + "\"}],\"edges\":[]}";
    }

    private static boolean samePixels(WritableImage a, WritableImage b) {
        if ((int) a.getWidth() != (int) b.getWidth() || (int) a.getHeight() != (int) b.getHeight()) {
            return false;
        }
        PixelReader pa = a.getPixelReader();
        PixelReader pb = b.getPixelReader();
        for (int y = 0; y < (int) a.getHeight(); y++) {
            for (int x = 0; x < (int) a.getWidth(); x++) {
                if (pa.getArgb(x, y) != pb.getArgb(x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Test
    void jumpingToAGroupBringsItIntoViewFillingIt() throws Exception {
        assumeFx();
        String doc = """
                {"nodes":[
                  {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
                  {"id":"far","type":"group","x":3000,"y":2000,"width":400,"height":300,"label":"Far away"}
                ],"edges":[]}""";
        List<Object> seen = onFx(() -> {
            Fixture f = new Fixture(doc);
            f.show();
            f.moreMenu();
            MenuItem jump = f.openMenuItem("canvas.group:far");
            boolean labelled = "Far away".equals(jump.getText());
            jump.fire();
            Bounds group = f.boxInScene("far");
            Bounds view = f.viewport.localToScene(f.viewport.getLayoutBounds());
            f.close();
            boolean centred = Math.abs(group.getCenterX() - view.getCenterX()) < 2
                    && Math.abs(group.getCenterY() - view.getCenterY()) < 2;
            boolean fills = group.getWidth() > view.getWidth() * 0.8 || group.getHeight() > view.getHeight() * 0.8;
            boolean inside = group.getWidth() <= view.getWidth() && group.getHeight() <= view.getHeight();
            return List.of(labelled, centred, fills, inside);
        });
        assertEquals(List.of(true, true, true, true), seen);
    }

    private final class Fixture {
        final CanvasModel.Document document;
        final CanvasView view;
        final Node viewport;

        Fixture(String json) {
            this(json, f -> null);
        }

        Fixture(String json, Function<String, Path> resolveFile) {
            document = CanvasModel.Document.parse(json);
            CanvasView.usePreferences(prefs);
            view = new CanvasView(document, f -> { }, resolveFile, f -> f, f -> f, List::of, List::of, s -> { },
                    () -> { }, k -> k);
            StackPane host = new StackPane(view);
            new Scene(host, 1000, 700);
            host.applyCss();
            host.layout();
            viewport = view.lookup(".canvas-viewport");
        }

        List<String> ids() {
            return document.nodes().stream().map(CanvasNode::id).toList();
        }

        /** {@code code} with Shift alone, as the key gives it ({@code "!"} for Shift+1). */
        void shiftOnly(KeyCode code, String text) {
            Event.fireEvent(view, new KeyEvent(KeyEvent.KEY_PRESSED, text, text, code, true, false, false, false));
        }

        void keyShift(KeyCode code) {
            Event.fireEvent(view, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, true, !MAC, false, MAC));
        }

        /** Drags from the connection point on {@code side} of a card to a point of the scene. */
        void dragFromHandle(String id, String side, Point2D to) {
            Node handle = null;
            for (Node node : view.lookupAll(".canvas-connect-handle")) {
                if ((id + ":" + side).equals(node.getProperties().get(CanvasView.CONNECT_HANDLE_KEY))) {
                    handle = node;
                }
            }
            assertTrue(handle != null && handle.isVisible(), "no visible connection point " + id + ":" + side);
            Bounds b = handle.localToScene(handle.getLayoutBounds());
            Point2D from = new Point2D(b.getCenterX(), b.getCenterY());
            Event.fireEvent(handle, mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.PRIMARY, false));
            Event.fireEvent(handle, mouse(MouseEvent.MOUSE_DRAGGED, from.midpoint(to), MouseButton.PRIMARY, false));
            Event.fireEvent(handle, mouse(MouseEvent.MOUSE_DRAGGED, to, MouseButton.PRIMARY, false));
            Event.fireEvent(handle, mouse(MouseEvent.MOUSE_RELEASED, to, MouseButton.PRIMARY, false));
        }

        /** Drags the resize grip {@code side} ("left", "top-right", ...) of the selected card. */
        void dragResize(String side, double dx, double dy) {
            Node grip = null;
            for (Node node : view.lookupAll(".canvas-resize-handle")) {
                if (side.equals(node.getProperties().get(CanvasView.RESIZE_HANDLE_KEY)) && node.isVisible()) {
                    grip = node;
                }
            }
            assertTrue(grip != null, "no visible resize grip " + side);
            Bounds b = grip.localToScene(grip.getLayoutBounds());
            Point2D from = new Point2D(b.getCenterX(), b.getCenterY());
            Point2D to = from.add(dx, dy);
            Event.fireEvent(grip, mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.PRIMARY, false));
            Event.fireEvent(grip, mouse(MouseEvent.MOUSE_DRAGGED, to, MouseButton.PRIMARY, false));
            Event.fireEvent(grip, mouse(MouseEvent.MOUSE_RELEASED, to, MouseButton.PRIMARY, false));
        }

        private Stage stage;

        void show() {
            stage = new Stage();
            stage.setScene(view.getScene());
            stage.show();
            view.getScene().getRoot().applyCss();
            view.getScene().getRoot().layout();
        }

        void close() {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof ContextMenu menu) {
                    menu.hide();
                }
            }
            stage.close();
        }

        /** The item of the menu that is open now with this key (also inside its submenus). */
        MenuItem openMenuItem(String key) {
            for (Window window : Window.getWindows()) {
                if (window instanceof ContextMenu menu && menu.isShowing()) {
                    MenuItem found = find(menu.getItems(), key);
                    if (found != null) {
                        return found;
                    }
                }
            }
            throw new AssertionError("no open menu with " + key);
        }

        private MenuItem find(List<MenuItem> items, String key) {
            for (MenuItem item : items) {
                if (key.equals(item.getUserData())) {
                    return item;
                }
                if (item instanceof Menu sub) {
                    MenuItem found = find(sub.getItems(), key);
                    if (found != null) {
                        return found;
                    }
                }
            }
            return null;
        }

        /** Opens the menu of a card, as a right click on it does. */
        /** Whether card {@code top} is drawn over card {@code under}. */
        boolean drawnAbove(String top, String under) {
            List<Node> drawn = box(top).getParent().getChildrenUnmodifiable();
            return drawn.indexOf(box(top)) > drawn.indexOf(box(under));
        }

        void closeMenus() {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof ContextMenu menu) {
                    menu.hide();
                }
            }
        }

        void cardMenu(String id) {
            Point2D p = sceneOf(id, 0.5, 0.5);
            Event.fireEvent(box(id), new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                    p.getX(), p.getY(), p.getX(), p.getY(), false, null));
        }

        /** Opens the toolbar's More menu. */
        void moreMenu() {
            Button more = (Button) view.lookup(".canvas-more");
            assertTrue(more != null, "no More button");
            more.fire();
        }

        /** Opens the menu of an edge, as a right click on its line does. */
        void edgeMenu(String edgeId) {
            for (Node node : view.lookupAll(".canvas-edge")) {
                if (edgeId.equals(node.getProperties().get(CanvasView.EDGE_ID_KEY))) {
                    Bounds b = node.localToScene(node.getLayoutBounds());
                    Event.fireEvent(node, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                            b.getCenterX(), b.getCenterY(), b.getCenterX(), b.getCenterY(), false, null));
                    return;
                }
            }
            throw new AssertionError("no edge " + edgeId);
        }

        /** Every text shown inside a card. */
        String textOf(String id) {
            StringBuilder out = new StringBuilder();
            for (Node node : box(id).lookupAll("*")) {
                if (node instanceof Labeled l && l.getText() != null) {
                    out.append(l.getText()).append('\n');
                } else if (node instanceof Text t && t.getText() != null) {
                    out.append(t.getText()).append('\n');
                }
            }
            return out.toString();
        }

        boolean handleVisible(String id, String side) {
            for (Node node : view.lookupAll(".canvas-connect-handle")) {
                if ((id + ":" + side).equals(node.getProperties().get(CanvasView.CONNECT_HANDLE_KEY))) {
                    return node.isVisible();
                }
            }
            throw new AssertionError("no connection point " + id + ":" + side);
        }

        void moveTo(Point2D p) {
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_MOVED, p, MouseButton.NONE, false));
        }

        Region box(String id) {
            for (Node node : view.lookupAll("*")) {
                if (id.equals(node.getProperties().get(CanvasView.NODE_ID_KEY)) && node instanceof Region region) {
                    return region;
                }
            }
            throw new AssertionError("no card " + id);
        }

        CanvasNode node(String id) {
            return document.nodes().stream().filter(n -> n.id().equals(id)).findFirst()
                    .orElseThrow(() -> new AssertionError("no node " + id));
        }

        Bounds boxInScene(String id) {
            Region box = box(id);
            return box.localToScene(box.getLayoutBounds());
        }

        double scale() {
            return boxInScene("a").getWidth() / box("a").getWidth();
        }

        /** A point relative to a card, in its own size (0..1 inside it). */
        Point2D sceneOf(String id, double fx, double fy) {
            Bounds b = boxInScene(id);
            return new Point2D(b.getMinX() + b.getWidth() * fx, b.getMinY() + b.getHeight() * fy);
        }

        List<String> selected() {
            return document.nodes().stream().map(CanvasNode::id)
                    .filter(id -> box(id).getStyleClass().contains("canvas-selected")).toList();
        }

        void click(String id, boolean shift) {
            Point2D p = sceneOf(id, 0.5, 0.5);
            Region box = box(id);
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_PRESSED, p, MouseButton.PRIMARY, shift));
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_RELEASED, p, MouseButton.PRIMARY, shift));
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_CLICKED, p, MouseButton.PRIMARY, shift));
        }

        void dragCard(String id, double dx, double dy) {
            Point2D p = sceneOf(id, 0.5, 0.5);
            Point2D q = p.add(dx, dy);
            Region box = box(id);
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_PRESSED, p, MouseButton.PRIMARY, false));
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_DRAGGED, p.midpoint(q), MouseButton.PRIMARY, false));
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_DRAGGED, q, MouseButton.PRIMARY, false));
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_RELEASED, q, MouseButton.PRIMARY, false));
            // JavaFX also sends a click when the button is released over the card it was pressed on.
            Event.fireEvent(box, mouse(MouseEvent.MOUSE_CLICKED, q, MouseButton.PRIMARY, false));
        }

        void dragOnBackground(Point2D from, Point2D to, MouseButton button) {
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_PRESSED, from, button, false));
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_DRAGGED, from.midpoint(to), button, false));
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_DRAGGED, to, button, false));
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_RELEASED, to, button, false));
        }

        /**
         * A right-button press, drag and release on the background, with the menu request
         * JavaFX sends: on press as on macOS ({@code requestOnPress}), or on release as on Windows.
         */
        void rightDrag(Point2D from, Point2D to, boolean requestOnPress) {
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.SECONDARY, false));
            if (requestOnPress) {
                requestMenu(from);
            }
            if (!from.equals(to)) {
                Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_DRAGGED, from.midpoint(to), MouseButton.SECONDARY, false));
                Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_DRAGGED, to, MouseButton.SECONDARY, false));
            }
            Event.fireEvent(viewport, mouse(MouseEvent.MOUSE_RELEASED, to, MouseButton.SECONDARY, false));
            if (!requestOnPress) {
                requestMenu(to);
            }
        }

        private void requestMenu(Point2D at) {
            Point2D local = viewport.sceneToLocal(at);
            Event.fireEvent(viewport, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                    local.getX(), local.getY(), at.getX(), at.getY(), false, null));
        }

        int openMenus() {
            int open = 0;
            for (Window window : Window.getWindows()) {
                if (window instanceof ContextMenu menu && menu.isShowing()) {
                    open++;
                }
            }
            return open;
        }

        void scrollShift(double dx, double dy) {
            Point2D p = viewport.localToScene(500, 350);
            Event.fireEvent(viewport, new ScrollEvent(ScrollEvent.SCROLL, p.getX(), p.getY(), p.getX(), p.getY(),
                    true, false, false, false, false, false, dx, dy, dx, dy,
                    ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0,
                    null));
        }

        void key(KeyCode code, boolean shortcut) {
            Event.fireEvent(view, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false,
                    shortcut && !MAC, false, shortcut && MAC));
        }

        void scroll(double dx, double dy, boolean shortcut) {
            Point2D p = viewport.localToScene(500, 350);
            Event.fireEvent(viewport, new ScrollEvent(ScrollEvent.SCROLL, p.getX(), p.getY(), p.getX(), p.getY(),
                    false, shortcut && !MAC, false, shortcut && MAC, false, false, dx, dy, dx, dy,
                    ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0,
                    null));
        }

        CheckMenuItem setting(String key) {
            Button settings = (Button) view.lookup(".canvas-settings");
            for (MenuItem item : settings.getContextMenu().getItems()) {
                if (key.equals(item.getUserData()) && item instanceof CheckMenuItem check) {
                    return check;
                }
            }
            throw new AssertionError("no setting " + key);
        }

        private MouseEvent mouse(EventType<MouseEvent> type, Point2D p, MouseButton button,
                boolean shift) {
            boolean down = type != MouseEvent.MOUSE_RELEASED && type != MouseEvent.MOUSE_CLICKED;
            return new MouseEvent(type, p.getX(), p.getY(), p.getX(), p.getY(), button, 1, shift, false, false,
                    false, down && button == MouseButton.PRIMARY, down && button == MouseButton.MIDDLE,
                    down && button == MouseButton.SECONDARY, false, false, false, null);
        }
    }

    private static void assumeFx() {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
    }
}
