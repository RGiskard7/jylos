package com.example.jylos.ui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.example.jylos.tests.FxTestSupport.onFx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;
import com.example.jylos.util.CanvasModel;
import com.example.jylos.workspace.CanvasViewStore.View;

/**
 * A canvas opens where it was left: the view it is given ({@link CanvasView#showView}) instead
 * of the whole canvas fitted, and it tells where it is being looked at once the user stops
 * moving it.
 */
class CanvasViewKeepsItsViewTest {

    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");

    /** a at the origin, b to its right. */
    private static final String DOC = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
              {"id":"b","type":"text","x":400,"y":0,"width":200,"height":100,"text":"B"}
            ]}""";

    private Preferences prefs;

    @BeforeEach
    void freshPreferences() {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        prefs = Preferences.userRoot().node("/com/example/jylos/test/" + UUID.randomUUID());
        CanvasView.usePreferences(prefs);
    }

    @AfterEach
    void dropPreferences() throws Exception {
        CanvasView.usePreferences(null);
        prefs.removeNode();
    }

    @Test
    void aCanvasGivenAViewOpensThereInsteadOfFitted() throws Exception {
        List<Object> seen = onFx(() -> {
            CanvasView view = canvas();
            view.showView(new View(400, 50, 2));
            Node viewport = layOut(view);
            Bounds b = box(view, "b");
            Bounds seenArea = viewport.localToScene(viewport.getLayoutBounds());
            // The point 400,50 of the canvas, b's left side halfway down, at the centre of the view.
            return List.of(round(b.getMinX() - seenArea.getCenterX()), round(b.getCenterY() - seenArea.getCenterY()),
                    round(b.getWidth()), rounded(view.currentView()));
        });
        assertEquals(List.of(0.0, 0.0, 400.0, new View(400, 50, 2)), seen);
    }

    @Test
    void anOpenCanvasMovesToTheViewItIsGiven() throws Exception {
        List<Object> seen = onFx(() -> {
            CanvasView view = canvas();
            Node viewport = layOut(view);
            view.showView(new View(0, 0, 1));
            Bounds a = box(view, "a");
            Bounds seenArea = viewport.localToScene(viewport.getLayoutBounds());
            return List.of(round(a.getMinX() - seenArea.getCenterX()), round(a.getMinY() - seenArea.getCenterY()),
                    round(a.getWidth()), rounded(view.currentView()));
        });
        assertEquals(List.of(0.0, 0.0, 200.0, new View(0, 0, 1)), seen);
    }

    @Test
    void aViewBeyondTheZoomsTheCanvasHasIsBroughtWithinThemAndOneThatCannotBeShownIsIgnored() throws Exception {
        List<View> seen = onFx(() -> {
            CanvasView view = canvas();
            layOut(view);
            List<View> views = new ArrayList<>();
            view.showView(new View(10, 20, 50));
            views.add(rounded(view.currentView()));
            view.showView(new View(10, 20, 0.001));
            views.add(rounded(view.currentView()));
            view.showView(new View(Double.NaN, 20, 1));
            views.add(rounded(view.currentView()));
            return views;
        });
        assertEquals(List.of(new View(10, 20, 4), new View(10, 20, 0.1), new View(10, 20, 0.1)), seen);
    }

    @Test
    void itTellsWhereItIsLookedAtOnceTheUserStopsMovingIt() throws Exception {
        List<View> told = new ArrayList<>();
        CanvasView[] holder = new CanvasView[1];
        View opened = onFx(() -> {
            CanvasView view = canvas();
            view.setOnViewChanged(told::add);
            view.showView(new View(100, 100, 1));
            layOut(view);
            holder[0] = view;
            return rounded(view.currentView());
        });
        Thread.sleep(800);
        List<View> afterOpening = onFx(() -> List.copyOf(told));

        onFx(() -> {
            scroll(holder[0], 0, -100, false);
            scroll(holder[0], 0, -100, false);
            scroll(holder[0], -50, 0, false);
            return null;
        });
        Thread.sleep(800);
        List<View> afterPanning = onFx(() -> told.stream().map(CanvasViewKeepsItsViewTest::rounded).toList());

        onFx(() -> {
            scroll(holder[0], 0, 100, true);
            return null;
        });
        Thread.sleep(800);
        List<Object> afterZooming = onFx(() -> Arrays.asList(told.size(),
                told.isEmpty() ? null : rounded(told.get(told.size() - 1)), rounded(holder[0].currentView())));

        assertEquals(List.of(new View(100, 100, 1), List.of()), List.of(opened, afterOpening),
                "opening where it was left is not a change");
        assertEquals(List.of(new View(150, 300, 1)), afterPanning, "one word for a whole move, where it ended");
        assertEquals(2, afterZooming.get(0));
        assertEquals(afterZooming.get(2), afterZooming.get(1));
        assertEquals(true, ((View) afterZooming.get(2)).zoom() > 1, "Cmd/Ctrl + wheel up zooms in: " + afterZooming);
    }

    private static CanvasView canvas() {
        return new CanvasView(CanvasModel.Document.parse(DOC), f -> { }, f -> null, f -> f, f -> f, List::of,
                List::of, s -> { }, () -> { }, k -> k);
    }

    private static Node layOut(CanvasView view) {
        StackPane host = new StackPane(view);
        new Scene(host, 1000, 700);
        host.applyCss();
        host.layout();
        return view.lookup(".canvas-viewport");
    }

    private static Bounds box(CanvasView view, String id) {
        for (Node node : view.lookupAll("*")) {
            if (id.equals(node.getProperties().get(CanvasView.NODE_ID_KEY)) && node instanceof Region region) {
                return region.localToScene(region.getLayoutBounds());
            }
        }
        throw new AssertionError("no card " + id);
    }

    private static void scroll(CanvasView view, double dx, double dy, boolean shortcut) {
        Node viewport = view.lookup(".canvas-viewport");
        Point2D p = viewport.localToScene(500, 350);
        Event.fireEvent(viewport, new ScrollEvent(ScrollEvent.SCROLL, p.getX(), p.getY(), p.getX(), p.getY(),
                false, shortcut && !MAC, false, shortcut && MAC, false, false, dx, dy, dx, dy,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0,
                null));
    }

    private static double round(double value) {
        return Math.round(value * 1000) / 1000.0 + 0.0;
    }

    private static View rounded(View view) {
        return view == null ? null : new View(round(view.x()), round(view.y()), round(view.zoom()));
    }
}
