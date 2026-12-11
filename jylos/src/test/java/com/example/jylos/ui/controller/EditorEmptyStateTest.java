package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.example.jylos.tests.FxTestSupport.onFx;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.kordamp.ikonli.javafx.FontIcon;

import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.SystemActionEvent;
import com.example.jylos.plugin.PluginContext;
import com.example.jylos.tests.FxTestSupport;

import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * With no note open (or in a new tab), the editor offers what Obsidian does, in its words: new
 * note, new canvas, go to file; and the graph and the Kanban board.
 */
class EditorEmptyStateTest {

    @Test
    void theEmptyTabOffersANewNoteANewCanvasGoToFileTheGraphAndKanban() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        List<String> asked = new CopyOnWriteArrayList<>();
        EventBus.Subscription subscription = EventBus.getInstance().subscribe(SystemActionEvent.class,
                event -> asked.add(event.getActionType().name()));
        try {
            List<String> labels = onFx(() -> {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                        ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
                Parent root = loader.load();
                EditorController controller = loader.getController();
                Field bus = EditorController.class.getDeclaredField("eventBus");
                bus.setAccessible(true);
                bus.set(controller, EventBus.getInstance());
                // The empty tab sits in a scroll pane, whose content joins the scene graph with its skin.
                new Scene(root);
                root.applyCss();
                List<Button> buttons = new ArrayList<>();
                for (Node node : root.lookup(".editor-empty-state").lookupAll(".button")) {
                    if (node instanceof Button button) {
                        buttons.add(button);
                    }
                }
                buttons.forEach(Button::fire);
                return buttons.stream().map(Button::getText).toList();
            });
            assertEquals(List.of("Nueva nota", "Nuevo lienzo", "Ir a archivo", "Vista de grafo", "Tablero Kanban"), labels);
            assertEquals(List.of("NEW_NOTE", "NEW_CANVAS", "QUICK_SWITCHER", "GRAPH_VIEW", "KANBAN_VIEW"), asked);
        } finally {
            subscription.cancel();
        }
    }

    /** As in Obsidian, a new tab still has back and forward: it can go back to what it showed. */
    /**
     * "New note" on its own, and the other four as tiles: four in a row when there is room,
     * two by two in a narrower window, one under another in a narrow one. Tiles with a
     * shortcut show it.
     */
    @Test
    void theTilesFollowTheWidthFourTwoOrOneAcross() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        List<String> seen = onFx(() -> {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                    ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
            Parent root = loader.load();
            new Scene(root, 1000, 700);
            List<String> out = new ArrayList<>();
            for (double width : new double[] {1000, 520, 260}) {
                root.resize(width, 700);
                root.applyCss();
                root.layout();
                TilePane tiles = (TilePane) root.lookup("#emptyStateTiles");
                out.add((int) width + ": " + tiles.getPrefColumns() + " across, " + tiles.getChildren().size() + " tiles");
                if (width == 1000) {
                    List<String> shortcuts = new ArrayList<>();
                    for (Node tile : tiles.getChildren()) {
                        for (Node label : ((Button) tile).getGraphic().lookupAll(".empty-state-shortcut")) {
                            shortcuts.add(((Label) label).getText());
                        }
                    }
                    out.add("shortcuts " + shortcuts.equals(List.of(
                            KeyCombination.valueOf("Shortcut+O").getDisplayText(),
                            KeyCombination.valueOf("Shortcut+G").getDisplayText(),
                            KeyCombination.valueOf("Shortcut+K").getDisplayText())) + " " + shortcuts.size());
                }
            }
            return out;
        });
        assertEquals(List.of("1000: 4 across, 4 tiles", "shortcuts true 3", "520: 2 across, 4 tiles", "260: 1 across, 4 tiles"), seen);
    }

    /**
     * A plugin's action (such as "New base") is one more tile, after the app's, with its label
     * and icon, and does what the plugin says. The rows stay even: five across, three and two,
     * two a row, or one under another. It goes with the plugin.
     */
    @Test
    void aPluginsActionIsOneMoreTileAndTheRowsStayEven() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        PluginContext plugin = new PluginContext("tab-test", null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null);
        List<String> ran = new CopyOnWriteArrayList<>();
        plugin.registerNewTabAction("new-base", "Nueva base", "fth-database", () -> ran.add("base"));
        AtomicReference<TilePane> shown = new AtomicReference<>();
        try {
            List<String> seen = onFx(() -> {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                        ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
                Parent root = loader.load();
                new Scene(root, 1000, 700);
                root.applyCss(); // the tiles are in a scroll pane, in the scene graph with its skin
                TilePane tiles = (TilePane) root.lookup("#emptyStateTiles");
                shown.set(tiles);
                List<String> out = new ArrayList<>();
                for (double width : new double[] {1000, 640, 400, 260}) {
                    root.resize(width, 700);
                    root.applyCss();
                    root.layout();
                    out.add((int) width + ": " + tiles.getPrefColumns() + " across, " + tiles.getChildren().size() + " tiles");
                }
                Button last = (Button) tiles.getChildren().get(tiles.getChildren().size() - 1);
                Node icon = ((VBox) last.getGraphic()).getChildren().get(0);
                out.add(last.getText() + " " + (icon instanceof FontIcon font ? font.getIconLiteral() : "no icon"));
                last.fire();
                return out;
            });
            assertEquals(List.of("1000: 5 across, 5 tiles", "640: 3 across, 5 tiles", "400: 2 across, 5 tiles",
                    "260: 1 across, 5 tiles", "Nueva base fth-database"), seen);
            assertEquals(List.of("base"), ran);
        } finally {
            plugin.unregisterNewTabActions();
        }
        assertEquals(4, (int) onFx(() -> shown.get().getChildren().size()), "the tile goes with the plugin");
    }

    /**
     * In a window too short for everything (or with a large interface font) the empty tab
     * scrolls, so the last tiles can still be reached instead of being cut off at the bottom.
     */
    @Test
    void whenTheTilesDoNotFitTheEmptyTabScrollsToThem() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        String seen = onFx(() -> {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                    ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
            Parent root = loader.load();
            Scene scene = new Scene(root, 520, 320);
            scene.getStylesheets().add(getClass().getResource("/com/example/jylos/ui/css/dark-theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();
            root.applyCss();
            root.layout();
            ScrollPane scroll = null;
            for (Node n = root.lookup(".editor-empty-state"); n != null; n = n.getParent()) {
                if (n instanceof ScrollPane s) {
                    scroll = s;
                    break;
                }
            }
            if (scroll == null) {
                stage.close();
                return "no scrolling";
            }
            scroll.setVvalue(scroll.getVmax());
            root.layout();
            TilePane tiles = (TilePane) root.lookup("#emptyStateTiles");
            Node last = tiles.getChildren().get(tiles.getChildren().size() - 1);
            double bottom = last.localToScene(last.getLayoutBounds()).getMaxY();
            Bounds viewport = scroll.localToScene(scroll.getLayoutBounds());
            stage.close();
            return bottom <= viewport.getMaxY() + 0.5 && bottom > viewport.getMinY()
                    ? "last tile reachable" : "last tile at " + bottom + ", viewport ends at " + viewport.getMaxY();
        });
        assertEquals("last tile reachable", seen);
    }

    @Test
    void theEmptyTabKeepsBackAndForward() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());

        List<String> seen = onFx(() -> {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                    ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
            Parent root = loader.load();
            EditorController controller = loader.getController();
            controller.updateNavigationState(true, false);
            Node back = (Node) loader.getNamespace().get("navBackBtn");
            Node title = (Node) loader.getNamespace().get("noteTitleField");
            return List.of("back shown " + shown(back, root) + " enabled " + !back.isDisabled(),
                    "title shown " + shown(title, root));
        });

        assertEquals(List.of("back shown true enabled true", "title shown false"), seen);
    }

    /** Whether {@code node} and every parent up to {@code root} are visible. */
    private static boolean shown(Node node, Parent root) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (!current.isVisible()) {
                return false;
            }
            if (current == root) {
                return true;
            }
        }
        return false;
    }
}
