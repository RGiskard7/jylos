package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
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
import netscape.javascript.JSObject;

/**
 * In the real reading view, a click on an element a plugin marked with
 * {@code data-jylos-action} hands the action's link to the app ({@code javaApp.pluginAction}),
 * and a checkbox still ticks.
 */
class ReadingViewPluginActionTest {

    /** Stands in for the app's bridge; public so the page can call it. */
    public static final class Recorder {
        final List<String> actions = new ArrayList<>();

        public void pluginAction(String link) {
            actions.add(link);
        }
    }

    @Test
    void aClickOnAMarkedElementReachesTheApp() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        String html = MarkdownPreview.buildPreviewHtml(
                "Before <input type=\"checkbox\" id=\"box\" data-jylos-action=\"jylos://plugin/dataview/toggle?line=3\">"
                        + " and <span id=\"plain\">text</span>", false, null);
        Recorder recorder = new Recorder();
        Object[] checked = {null};
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            Stage stage = new Stage();
            WebView view = new WebView();
            stage.setScene(new Scene(view, 600, 400));
            stage.show();
            view.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
                if (newState == Worker.State.SUCCEEDED) {
                    ((JSObject) view.getEngine().executeScript("window")).setMember("javaApp", recorder);
                    view.getEngine().executeScript("document.getElementById('plain').click();");
                    view.getEngine().executeScript("document.getElementById('box').click();");
                    checked[0] = view.getEngine().executeScript("document.getElementById('box').checked");
                    stage.close();
                    done.countDown();
                }
            });
            view.getEngine().loadContent(html, "text/html");
        });
        assertTrue(done.await(30, TimeUnit.SECONDS), "the page never loaded");
        assertEquals(List.of("jylos://plugin/dataview/toggle?line=3"), recorder.actions);
        assertEquals(Boolean.TRUE, checked[0], "the checkbox ticks as it is clicked");
    }
}
