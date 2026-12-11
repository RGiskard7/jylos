package com.example.jylos.ui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.example.jylos.tests.FxTestSupport.onFx;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;

import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;

/**
 * Exporting a canvas as a picture: the whole canvas or what is in view, at the scale asked
 * but never larger than a picture the app can hold, with its text hidden when asked.
 */
class CanvasExportTest {

    @Test
    void theScaleAskedIsKeptWhenThePictureFitsAndLoweredWhenItWouldNot() {
        assertEquals(2.0, CanvasExport.fitScale(680, 580, 2.0), 1e-9);
        assertEquals(4.0, CanvasExport.fitScale(680, 580, 4.0), 1e-9);
        // A side never goes past MAX_SIDE pixels.
        double wide = CanvasExport.fitScale(20000, 100, 2.0);
        assertEquals(CanvasExport.MAX_SIDE / 20000.0, wide, 1e-9);
        // Nor the whole picture past MAX_PIXELS.
        double big = CanvasExport.fitScale(8000, 8000, 2.0);
        assertEquals(Math.sqrt(CanvasExport.MAX_PIXELS / 64_000_000.0), big, 1e-9);
        double pixels = 8000 * big * 8000 * big;
        assertEquals(true, pixels <= CanvasExport.MAX_PIXELS * (1 + 1e-9) && pixels > CanvasExport.MAX_PIXELS * 0.99,
                "as large as allowed, not smaller: " + pixels);
    }

    @Test
    void theDialogOffersTheWholeCanvasAtTwiceItsSizeAndSaysHowLargeThePictureIs() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        List<Object> seen = onFx(() -> {
            Dialog<CanvasExport.Options> dialog = CanvasExport.dialog(
                    o -> o.scale() > 3
                            ? new CanvasExport.Size(2000, 1000, true)
                            : new CanvasExport.Size((int) (o.wholeCanvas() ? 680 * o.scale() : 500 * o.scale()),
                                    (int) (o.wholeCanvas() ? 580 * o.scale() : 300 * o.scale()), false),
                    (key, fallback) -> fallback);
            Node content = dialog.getDialogPane().getContent();
            RadioButton whole = (RadioButton) content.lookup("#export-area-whole");
            RadioButton view = (RadioButton) content.lookup("#export-area-view");
            @SuppressWarnings("unchecked")
            ComboBox<Double> scale = (ComboBox<Double>) content.lookup("#export-scale");
            CheckBox hide = (CheckBox) content.lookup("#export-hide-text");
            Label size = (Label) content.lookup("#export-size");
            List<Object> out = new ArrayList<>();
            out.add(whole.isSelected());
            out.add(scale.getValue());
            out.add(hide.isSelected());
            out.add(size.getText());
            out.add(dialog.getResultConverter().call(ok(dialog)));

            view.setSelected(true);
            scale.setValue(1.0);
            out.add(size.getText());
            scale.setValue(4.0);
            hide.setSelected(true);
            out.add(size.getText());
            out.add(dialog.getResultConverter().call(ok(dialog)));
            out.add(dialog.getResultConverter().call(ButtonType.CANCEL));
            return out;
        });
        assertEquals(List.of(true, 2.0, false, "1360 × 1160 px",
                new CanvasExport.Options(true, 2.0, false),
                "500 × 300 px",
                "2000 × 1000 px — reduced so the picture is not too large",
                new CanvasExport.Options(false, 4.0, true)), seen.subList(0, 8));
        assertEquals(null, seen.get(8));
    }

    private static ButtonType ok(Dialog<?> dialog) {
        return dialog.getDialogPane().getButtonTypes().stream()
                .filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).findFirst().orElseThrow();
    }
}
