package com.example.jylos.ui.components;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.scene.transform.NonInvertibleTransformException;
import javafx.scene.transform.Transform;
import javafx.util.StringConverter;

/**
 * Exporting a canvas as a picture: what to take (the whole canvas or what is in view), how
 * large, and whether its text is hidden; never larger than a picture the app can hold.
 */
public final class CanvasExport {

    /** No side of a picture goes past this many pixels. */
    static final int MAX_SIDE = 16384;
    /** Nor the picture past this many pixels (about 128 MB in memory). */
    static final long MAX_PIXELS = 32_000_000L;

    /** What to export: the whole canvas or what is in view, how many times its size, with its text or not. */
    public record Options(boolean wholeCanvas, double scale, boolean hideText) {
    }

    /** How large the picture comes out, and whether it was made smaller than asked. */
    public record Size(int width, int height, boolean reduced) {
    }

    private CanvasExport() {
    }

    /**
     * The scale to draw {@code width} x {@code height} canvas units at: {@code scale}, or less,
     * so no side passes {@link #MAX_SIDE} and the picture does not pass {@link #MAX_PIXELS}.
     */
    static double fitScale(double width, double height, double scale) {
        double s = scale;
        if (width > 0) {
            s = Math.min(s, MAX_SIDE / width);
        }
        if (height > 0) {
            s = Math.min(s, MAX_SIDE / height);
        }
        if (width > 0 && height > 0) {
            s = Math.min(s, Math.sqrt(MAX_PIXELS / (width * height)));
        }
        return s;
    }

    /**
     * Asks what to export: the area, the scale and whether to hide the text, saying how large
     * the picture comes out ({@code sizeOf}); empty result when cancelled.
     */
    static Dialog<Options> dialog(Function<Options, Size> sizeOf, BiFunction<String, String, String> tr) {
        RadioButton whole = new RadioButton(tr.apply("canvas.export_whole", "The whole canvas"));
        whole.setId("export-area-whole");
        RadioButton view = new RadioButton(tr.apply("canvas.export_view", "What is in view"));
        view.setId("export-area-view");
        ToggleGroup area = new ToggleGroup();
        whole.setToggleGroup(area);
        view.setToggleGroup(area);
        whole.setSelected(true);

        ComboBox<Double> scale = new ComboBox<>(FXCollections.observableArrayList(1.0, 2.0, 3.0, 4.0));
        scale.setId("export-scale");
        scale.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double value) {
                return value == null ? "" : Math.round(value) + "×";
            }

            @Override
            public Double fromString(String text) {
                return Double.valueOf(text.replace("×", "").strip());
            }
        });
        scale.setValue(2.0);

        CheckBox hide = new CheckBox(tr.apply("canvas.export_hide_text", "Hide the text"));
        hide.setId("export-hide-text");
        Label hideNote = new Label(tr.apply("canvas.export_hide_text_desc",
                "Each line of text becomes a bar; web pages and PDF pages are left out."));
        hideNote.getStyleClass().add("muted-label");
        hideNote.setWrapText(true);

        Label size = new Label();
        size.setId("export-size");

        Function<Void, Options> chosen = v -> new Options(whole.isSelected(),
                scale.getValue() == null ? 2.0 : scale.getValue(), hide.isSelected());
        Runnable update = () -> {
            Size s = sizeOf.apply(chosen.apply(null));
            size.setText(s.width() + " × " + s.height() + " px" + (s.reduced()
                    ? " — " + tr.apply("canvas.export_reduced", "reduced so the picture is not too large")
                    : ""));
        };
        area.selectedToggleProperty().addListener((o, a, b) -> update.run());
        scale.valueProperty().addListener((o, a, b) -> update.run());
        update.run();

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(10, 4, 4, 4));
        grid.addRow(0, new Label(tr.apply("canvas.export_area", "Export")), new HBox(14, whole, view));
        grid.addRow(1, new Label(tr.apply("canvas.export_scale", "Size")), scale);
        grid.add(hide, 1, 2);
        grid.add(hideNote, 1, 3);
        grid.addRow(4, new Label(tr.apply("canvas.export_picture", "Picture")), size);

        Dialog<Options> dialog = new Dialog<>();
        dialog.setTitle(tr.apply("canvas.export_image", "Export as image"));
        dialog.setHeaderText(null);
        ButtonType save = new ButtonType(tr.apply("canvas.export_save", "Export…"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(save, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setMinWidth(460);
        dialog.setResultConverter(button -> button == save ? chosen.apply(null) : null);
        return dialog;
    }

    /**
     * Hides the text drawn inside {@code world}: each line becomes a bar of its own length,
     * and web pages and PDF pages are left out. Returns what puts everything back.
     */
    static Runnable hideText(Pane world) {
        Pane bars = new Pane();
        bars.setManaged(false);
        bars.setMouseTransparent(true);
        List<Runnable> undo = new ArrayList<>();
        Transform toWorld;
        try {
            toWorld = world.getLocalToSceneTransform().createInverse();
        } catch (NonInvertibleTransformException e) {
            return () -> { };
        }
        hide(world, toWorld, bars, undo);
        world.getChildren().add(bars);
        return () -> {
            world.getChildren().remove(bars);
            undo.forEach(Runnable::run);
        };
    }

    private static void hide(Parent parent, Transform toWorld, Pane bars, List<Runnable> undo) {
        for (Node node : parent.getChildrenUnmodifiable()) {
            if (!node.isVisible() || node == bars) {
                continue;
            }
            if (node.isCache()) {
                // A cached picture of it would still show the text.
                node.setCache(false);
                undo.add(() -> node.setCache(true));
            }
            if (node.getStyleClass().contains("canvas-node-web") || node.getStyleClass().contains("canvas-node-pdf-page")) {
                node.setVisible(false);
                undo.add(() -> node.setVisible(true));
            } else if (node instanceof TextFlow flow) {
                int length = 0;
                Paint fill = null;
                for (Node child : flow.getChildren()) {
                    if (child instanceof Text text) {
                        length += text.getText() == null ? 0 : text.getText().length();
                        fill = fill == null ? text.getFill() : fill;
                        clear(text, undo);
                    } else {
                        length++;
                    }
                }
                if (length > 0) {
                    bars.getChildren().add(bar(flow.rangeShape(0, length), flow, toWorld, fill));
                }
            } else if (node instanceof Text text) {
                String value = text.getText();
                if (value != null && !value.isBlank()) {
                    bars.getChildren().add(bar(text.rangeShape(0, value.length()), text, toWorld, text.getFill()));
                }
                clear(text, undo);
            } else if (node instanceof Parent inner) {
                hide(inner, toWorld, bars, undo);
            }
        }
    }

    private static void clear(Text text, List<Runnable> undo) {
        double opacity = text.getOpacity();
        text.setOpacity(0);
        undo.add(() -> text.setOpacity(opacity));
    }

    /** The lines of {@code shape}, drawn in {@code from}, as bars in the world. */
    private static Path bar(PathElement[] shape, Node from, Transform toWorld, Paint fill) {
        Path path = new Path(shape);
        path.setStroke(null);
        Color color = fill instanceof Color c ? c : Color.GRAY;
        path.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), 0.35));
        path.getTransforms().add(toWorld.createConcatenation(from.getLocalToSceneTransform()));
        return path;
    }
}
