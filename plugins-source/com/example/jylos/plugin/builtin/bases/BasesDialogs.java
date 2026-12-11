package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * The dialogs of a base's bar and of editing a cell: what the reader chooses, nothing written
 * yet. Shown through the plugin's context, so they take the app's theme.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesDialogs {

    /** A sort chosen: a property and its direction, or none ({@code property} null). */
    record SortChoice(String property, boolean descending) {
    }

    /** A new view: its name and its type. */
    record ViewChoice(String name, String type) {
    }

    private final Function<Dialog<?>, Optional<?>> show;

    /** @param show shows a dialog themed as the app and waits for it */
    BasesDialogs(Function<Dialog<?>, Optional<?>> show) {
        this.show = show;
    }

    private <T> Optional<T> ask(Dialog<T> dialog) {
        dialog.setTitle(BasesPlugin.tr("title", "Bases"));
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        @SuppressWarnings("unchecked")
        Optional<T> answer = (Optional<T>) show.apply(dialog);
        return answer;
    }

    /** The sort of a view: the property first sorted by and its direction, or none. */
    Optional<SortChoice> sort(List<String> properties, BaseSpec.View view) {
        String none = BasesPlugin.tr("sort.none", "(no sort)");
        ComboBox<String> property = new ComboBox<>();
        property.getItems().add(none);
        property.getItems().addAll(properties);
        ComboBox<String> direction = new ComboBox<>();
        String ascending = BasesPlugin.tr("sort.ascending", "Ascending");
        String descending = BasesPlugin.tr("sort.descending", "Descending");
        direction.getItems().setAll(ascending, descending);
        BaseSpec.Sort first = view.sort().isEmpty() ? null : view.sort().get(0);
        property.setValue(first == null ? none : first.property());
        direction.setValue(first != null && first.descending() ? descending : ascending);
        GridPane grid = grid();
        grid.addRow(0, new Label(BasesPlugin.tr("sort.property", "Sort by")), property);
        grid.addRow(1, new Label(BasesPlugin.tr("sort.direction", "Direction")), direction);
        Dialog<SortChoice> dialog = new Dialog<>();
        dialog.setHeaderText(BasesPlugin.tr("sort.header", "How the view sorts its files:"));
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new SortChoice(none.equals(property.getValue()) ? null : property.getValue(),
                        descending.equals(direction.getValue()))
                : null);
        return ask(dialog);
    }

    /** A view's own filter, a condition a line, all of which must hold. */
    Optional<List<String>> filter(List<String> lines) {
        TextArea text = new TextArea(String.join("\n", lines));
        text.setPrefRowCount(6);
        text.setPrefColumnCount(48);
        text.setPromptText("file.hasTag(\"book\")\nstatus != \"done\"");
        VBox box = new VBox(8, new Label(BasesPlugin.tr("filter.help",
                "One condition a line; the view shows the files for which all of them hold.")), text);
        Dialog<List<String>> dialog = new Dialog<>();
        dialog.setHeaderText(BasesPlugin.tr("filter.header", "The view's filter:"));
        dialog.getDialogPane().setContent(box);
        dialog.setResultConverter(button -> button == ButtonType.OK ? List.of(text.getText().split("\n")) : null);
        return ask(dialog);
    }

    /** The properties a view shows, in the order given, among {@code candidates}. */
    Optional<List<String>> properties(List<String> candidates, List<String> shown) {
        VBox boxes = new VBox(6);
        List<CheckBox> checks = new ArrayList<>();
        for (String candidate : candidates) {
            CheckBox check = new CheckBox(candidate);
            check.setSelected(shown.contains(candidate));
            checks.add(check);
            boxes.getChildren().add(check);
        }
        boxes.setPadding(new Insets(4));
        ScrollPane scroll = new ScrollPane(boxes);
        scroll.setPrefSize(320, 360);
        scroll.setFitToWidth(true);
        Dialog<List<String>> dialog = new Dialog<>();
        dialog.setHeaderText(BasesPlugin.tr("properties.header", "The properties the view shows:"));
        dialog.getDialogPane().setContent(scroll);
        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            List<String> chosen = new ArrayList<>();
            for (CheckBox check : checks) {
                if (check.isSelected()) {
                    chosen.add(check.getText());
                }
            }
            return chosen;
        });
        return ask(dialog);
    }

    /** A new view: its name and its type. */
    Optional<ViewChoice> newView() {
        TextField name = new TextField();
        name.setPromptText(BasesPlugin.tr("view.untitled", "View"));
        ComboBox<String> type = new ComboBox<>();
        type.getItems().setAll("table", "list", "cards");
        type.setValue("table");
        GridPane grid = grid();
        grid.addRow(0, new Label(BasesPlugin.tr("newView.name", "Name")), name);
        grid.addRow(1, new Label(BasesPlugin.tr("newView.type", "Type")), type);
        Dialog<ViewChoice> dialog = new Dialog<>();
        dialog.setHeaderText(BasesPlugin.tr("newView.header", "A new view of the base:"));
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(button -> button == ButtonType.OK ? new ViewChoice(name.getText(), type.getValue())
                : null);
        return ask(dialog);
    }

    /** A note's property, as text: a list as {@code [a, b]}, as the properties panel shows it. */
    Optional<String> value(String note, String property, String current) {
        TextField value = new TextField(current);
        value.setPrefColumnCount(36);
        VBox box = new VBox(8, new Label(BasesPlugin.tr("edit.help", "A list is written as [a, b].")), value);
        Dialog<String> dialog = new Dialog<>();
        dialog.setHeaderText(BasesPlugin.tr("edit.header", "{0} of {1}:").replace("{0}", property).replace("{1}", note));
        dialog.getDialogPane().setContent(box);
        dialog.setResultConverter(button -> button == ButtonType.OK ? value.getText() : null);
        return ask(dialog);
    }

    private static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        return grid;
    }
}
