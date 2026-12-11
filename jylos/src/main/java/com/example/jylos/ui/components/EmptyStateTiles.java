package com.example.jylos.ui.components;

import java.util.List;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import com.example.jylos.plugin.NewTabActions;

/**
 * The tiles of the editor's empty state (a new tab, or no note open): the app's, then those the
 * plugins offer ({@link NewTabActions}, such as a new base). As many across as the window has
 * room for, in even rows: the four of the app four across, two by two or one under another
 * (never three and one); five, five across, three and two, two a row or one. A tile's {@code .empty-state-shortcut} label, whose user data is a
 * {@link KeyCombination} such as {@code Shortcut+O}, shows it as this platform writes it.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.6.0
 */
public class EmptyStateTiles extends TilePane {

    /** Marks a tile a plugin offers, in its properties. */
    private static final String PLUGIN_TILE = "jylos.plugin-tile";

    private final ChangeListener<Number> widthListener = (obs, old, width) -> fitColumns();
    private final Runnable pluginsChanged = () -> {
        if (Platform.isFxApplicationThread()) {
            showPluginTiles(NewTabActions.all());
        } else {
            Platform.runLater(() -> showPluginTiles(NewTabActions.all()));
        }
    };

    public EmptyStateTiles() {
        // FXML adds the tiles first and then this pane to its container.
        parentProperty().addListener((obs, oldParent, newParent) -> {
            if (oldParent instanceof Region old) {
                old.widthProperty().removeListener(widthListener);
                NewTabActions.removeListener(pluginsChanged);
            }
            if (newParent instanceof Region container) {
                showShortcuts();
                container.widthProperty().addListener(widthListener);
                NewTabActions.addListener(pluginsChanged);
                showPluginTiles(NewTabActions.all());
            }
        });
    }

    /** A tile's label lives in its button's graphic, which is not a child until the button has a skin. */
    private void showShortcuts() {
        for (Node tile : getChildren()) {
            if (!(tile instanceof Labeled labeled) || labeled.getGraphic() == null) {
                continue;
            }
            for (Node node : labeled.getGraphic().lookupAll(".empty-state-shortcut")) {
                if (node instanceof Label label && label.getUserData() instanceof String shortcut) {
                    label.setText(KeyCombination.valueOf(shortcut).getDisplayText());
                }
            }
        }
    }

    private void fitColumns() {
        Parent parent = getParent();
        if (parent instanceof Region container) {
            double width = container.getWidth() - container.snappedLeftInset() - container.snappedRightInset();
            setPrefColumns(columnsFor(width));
        }
    }

    /** Shows the plugins' {@code actions} as tiles after the app's own, in place of those shown before. */
    public void showPluginTiles(List<NewTabActions.Action> actions) {
        getChildren().removeIf(tile -> tile.getProperties().containsKey(PLUGIN_TILE));
        for (NewTabActions.Action action : actions) {
            getChildren().add(tile(action));
        }
        fitColumns();
    }

    /** A tile as the app's are: its icon over its label. */
    private static Button tile(NewTabActions.Action action) {
        Label label = new Label(action.label());
        label.getStyleClass().add("empty-state-tile-label");
        VBox content = new VBox(6);
        content.setAlignment(Pos.TOP_CENTER);
        if (action.iconLiteral() != null && !action.iconLiteral().isBlank()) {
            FontIcon icon = new FontIcon(action.iconLiteral());
            icon.getStyleClass().add("feather-icon");
            content.getChildren().add(icon);
        }
        content.getChildren().add(label);
        Button tile = new Button(action.label(), content);
        tile.getStyleClass().addAll("empty-state-btn-secondary", "empty-state-tile");
        tile.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        tile.setAlignment(Pos.TOP_CENTER);
        tile.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        tile.setId("plugin-tile-" + action.pluginId() + "-" + action.id());
        tile.getProperties().put(PLUGIN_TILE, Boolean.TRUE);
        tile.setOnAction(event -> action.action().run());
        return tile;
    }

    /**
     * The most columns that fit in {@code width} with rows as even as can be: for 4 tiles 4, 2
     * or 1; for 5, 5, 3, 2 or 1.
     */
    private int columnsFor(double width) {
        int tiles = Math.max(1, getChildren().size());
        for (int rows = 1; rows <= tiles; rows++) {
            int columns = (tiles + rows - 1) / rows;
            if (columns * getPrefTileWidth() + (columns - 1) * getHgap() <= width) {
                return columns;
            }
        }
        return 1;
    }
}
