package com.example.jylos.ui.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;
import com.example.jylos.ui.components.MarkdownMini;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Text;

/**
 * The built-in themes give every product colour of docs/BRAND.md its value in the guide's table,
 * as JavaFX resolves it (a later rule in the same stylesheet wins over an earlier one), and the
 * small Markdown renderer of canvas cards draws inline code in the text colour, not in a colour of
 * its own.
 */
class BuiltinThemeTokensTest {

    /** token -> {light, dark}, as in the "Product colours" table of docs/BRAND.md. */
    private static final Map<String, String[]> GUIDE = new LinkedHashMap<>();
    static {
        GUIDE.put("base-bg", new String[] {"#fafafa", "#18191d"});
        GUIDE.put("sidebar-bg", new String[] {"#eef0f2", "#1d1e23"});
        GUIDE.put("header-bg", new String[] {"#e8eaed", "#222329"});
        GUIDE.put("hover-bg", new String[] {"#e2e5e9", "#2c2e35"});
        GUIDE.put("fn-border-color", new String[] {"#c6c9ce", "#33353d"});
        GUIDE.put("text-main", new String[] {"#1f2024", "#e3e4e8"});
        GUIDE.put("text-muted", new String[] {"#4a4d52", "#a4a7b0"});
        GUIDE.put("text-faint", new String[] {"#6b6e74", "#868a94"});
        GUIDE.put("accent", new String[] {"#5563d6", "#8ea0ff"});
        GUIDE.put("accent-hover", new String[] {"#4755c2", "#a3b3ff"});
        GUIDE.put("accent-pressed", new String[] {"#3946ad", "#7889f0"});
        GUIDE.put("selected-bg", new String[] {"#5563d6", "#5563d6"});
        GUIDE.put("selected-text", new String[] {"#ffffff", "#ffffff"});
        GUIDE.put("accent-contrast", new String[] {"#ffffff", "#18191d"});
        GUIDE.put("success", new String[] {"#10b981", "#34d399"});
        GUIDE.put("warning", new String[] {"#f59e0b", "#fbbf24"});
        GUIDE.put("danger", new String[] {"#ef4444", "#f87171"});
    }

    @Test
    void everyProductColourResolvesToTheGuidesValue() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        String[] themes = {"modern-theme.css", "dark-theme.css"};
        for (int t = 0; t < themes.length; t++) {
            int column = t;
            List<String> wrong = onFx(() -> {
                List<Region> probes = new ArrayList<>();
                VBox root = new VBox();
                for (String token : GUIDE.keySet()) {
                    Region probe = new Region();
                    probe.setStyle("-fx-background-color: -fx-" + token + ";");
                    probes.add(probe);
                    root.getChildren().add(probe);
                }
                layout(root, themes[column]);
                List<String> out = new ArrayList<>();
                int i = 0;
                for (Map.Entry<String, String[]> e : GUIDE.entrySet()) {
                    Region probe = probes.get(i++);
                    Paint fill = probe.getBackground() == null || probe.getBackground().getFills().isEmpty()
                            ? null : probe.getBackground().getFills().get(0).getFill();
                    String expected = e.getValue()[column];
                    if (!(fill instanceof Color c) || !c.equals(Color.web(expected))) {
                        out.add(e.getKey() + "=" + (fill instanceof Color c ? hex(c) : String.valueOf(fill))
                                + " (guide " + expected + ")");
                    }
                }
                out.add(0, "checked " + i);
                return out;
            });
            assertEquals(List.of("checked " + GUIDE.size()), wrong, themes[t]);
        }
    }

    @Test
    void canvasCardsDrawInlineCodeInTheTextColour() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        String[][] cases = {{"modern-theme.css", "#1f2024"}, {"dark-theme.css", "#e3e4e8"}};
        for (String[] c : cases) {
            List<String> fills = onFx(() -> {
                Region card = MarkdownMini.render("Run `cargo build` first");
                VBox root = new VBox(card);
                layout(root, c[0]);
                List<String> out = new ArrayList<>();
                for (Node n : card.lookupAll(".md-mini-inline-code")) {
                    if (n instanceof Text text && text.getFill() instanceof Color col) {
                        out.add(hex(col));
                    }
                }
                return out;
            });
            assertTrue(!fills.isEmpty(), c[0] + ": no inline code rendered");
            for (String fill : fills) {
                assertEquals(c[1], fill, c[0] + ": inline code colour");
            }
        }
    }

    private static void layout(Parent root, String theme) {
        Scene scene = new Scene(root, 400, 400);
        scene.getStylesheets().add(BuiltinThemeTokensTest.class
                .getResource("/com/example/jylos/ui/css/" + theme).toExternalForm());
        root.applyCss();
        root.layout();
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                Math.round(c.getBlue() * 255));
    }

    private interface FxWork<T> {
        T run() throws Exception;
    }

    private static <T> T onFx(FxWork<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                result.set(work.run());
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(30, TimeUnit.SECONDS), "never completed on the FX thread");
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
        return result.get();
    }
}
