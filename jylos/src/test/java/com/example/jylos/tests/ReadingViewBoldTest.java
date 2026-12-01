package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.example.jylos.util.MarkdownPreview;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

/**
 * In the real WebKit, bold text and headings in the reading view are drawn in a bold face: a
 * word in {@code <strong>} or a heading measures differently from the same words in regular
 * weight (in the system font the bold face is narrower, so not necessarily wider). A weight
 * the font does not have falls back to the regular face, and then both measure exactly the same.
 */
class ReadingViewBoldTest {

    @Test
    void boldTextAndHeadingsAreDrawnBoldInBothThemes() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        for (boolean dark : new boolean[] {false, true}) {
            String html = MarkdownPreview.buildPreviewHtml(
                    "<span id=\"plain\">Weighted words here</span>\n\n**Weighted words here**\n\n"
                            + "<span id=\"big\" style=\"font-size: 1.5em\">Weighted words here</span>\n\n"
                            + "## Weighted words here", dark, null);
            double[] widths = measure(html);
            String theme = dark ? "dark" : "light";
            assertTrue(widths[0] > 0 && widths[2] > 0, "the plain words were laid out: " + widths[0] + ", " + widths[2]);
            assertTrue(Math.abs(widths[1] - widths[0]) > widths[0] * 0.02,
                    theme + ": bold " + widths[1] + " should not measure as regular " + widths[0]);
            assertTrue(Math.abs(widths[3] - widths[2]) > widths[2] * 0.02,
                    theme + ": a heading " + widths[3] + " should not measure as regular text its size " + widths[2]);
        }
    }

    private static double[] measure(String html) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        double[] widths = {-1, -1, -1, -1};
        Platform.runLater(() -> {
            Stage stage = new Stage();
            WebView view = new WebView();
            stage.setScene(new Scene(view, 800, 600));
            stage.show();
            view.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
                if (newState == Worker.State.SUCCEEDED) {
                    widths[0] = number(view.getEngine().executeScript(
                            "document.getElementById('plain').getBoundingClientRect().width"));
                    widths[1] = number(view.getEngine().executeScript(
                            "document.querySelector('strong').getBoundingClientRect().width"));
                    widths[2] = number(view.getEngine().executeScript(
                            "document.getElementById('big').getBoundingClientRect().width"));
                    // The heading's text, not its full-width block.
                    widths[3] = number(view.getEngine().executeScript(
                            "(function(){var r=document.createRange();r.selectNodeContents(document.querySelector('h2'));"
                                    + "return r.getBoundingClientRect().width;})()"));
                    stage.close();
                    done.countDown();
                }
            });
            view.getEngine().loadContent(html, "text/html");
        });
        assertTrue(done.await(30, TimeUnit.SECONDS), "the page never loaded");
        return widths;
    }

    private static double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : -1;
    }
}
