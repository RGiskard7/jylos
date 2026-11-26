package com.example.jylos.ui.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kordamp.ikonli.javafx.FontIcon;

import com.example.jylos.data.models.Note;
import com.example.jylos.tests.FxTestSupport;
import com.example.jylos.ui.components.FileViewer;
import com.example.jylos.ui.components.SideDock;
import com.example.jylos.ui.controller.EditorController;
import com.example.jylos.util.AttachmentType;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.Background;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Paint;

/**
 * The editor's bars line up with the rest of the window: its header is as tall as the side
 * panel's header and the notes list's header next to it, all three compact (little margin
 * above and below their buttons, as Obsidian's; the right panel's row of tabs too, and so is the side panel's filter row under its
 * header), and the format bar rests on the bottom edge
 * with no gap below. The graph view's header is the editor's: as tall, on the same background.
 * The image and PDF viewers' bars under it are equally tall.
 */
class EditorChromeAlignmentTest {

    @Test
    void theHeadersAreCompactAndEquallyTallAndTheFormatBarReachesTheBottom() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        for (String theme : new String[] {"modern-theme.css", "dark-theme.css"}) {
            List<Double> m = measure(theme);
            double editorHeader = m.get(0), sideHeader = m.get(1), formatBottom = m.get(2), editorBottom = m.get(3);
            double notesHeader = m.get(4);
            assertTrue(sideHeader > 30, theme + ": side panel header not laid out: " + sideHeader);
            assertTrue(sideHeader <= 38, theme + ": side panel header too tall: " + sideHeader);
            assertEquals(sideHeader, editorHeader, theme + ": editor header vs side panel header");
            assertEquals(sideHeader, notesHeader, theme + ": notes list header vs side panel header");
            assertEquals(sideHeader, m.get(6), theme + ": right panel tabs row vs side panel header");
            assertEquals(sideHeader, m.get(7), theme + ": graph view header vs side panel header");
            double filterRow = m.get(5);
            assertTrue(filterRow > 30 && filterRow <= 38, theme + ": side panel filter row not compact: " + filterRow);
            assertTrue(formatBottom > editorBottom - 100, theme + ": format bar not at the bottom: " + formatBottom);
            assertEquals(editorBottom, formatBottom, theme + ": gap under the format bar");
        }
    }

    /**
     * The note's title follows the content's font size, but the editor's header stays as tall as
     * the side panel's at every size: from 16 on, the title made it a pixel taller and its bottom
     * line no longer met the side panels'.
     */
    @Test
    void theEditorHeaderKeepsItsHeightAtEveryContentFontSize() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        for (String theme : new String[] {"modern-theme.css", "dark-theme.css"}) {
            for (int size : new int[] {10, 14, 16, 18, 24}) {
                AtomicReference<List<Double>> result = new AtomicReference<>();
                AtomicReference<Throwable> failure = new AtomicReference<>();
                CountDownLatch done = new CountDownLatch(1);
                Platform.runLater(() -> {
                    try {
                        ResourceBundle bundle = ResourceBundle.getBundle("com.example.jylos.i18n.messages",
                                Locale.forLanguageTag("es"));
                        FXMLLoader editorLoader = new FXMLLoader(EditorChromeAlignmentTest.class
                                .getResource("/com/example/jylos/ui/view/EditorView.fxml"), bundle);
                        Parent editor = editorLoader.load();
                        EditorController controller = editorLoader.getController();
                        controller.loadNote(new Note("Carpeta/Nota.md", "Nota con jg", "texto"));
                        controller.applyEditorZoom(size);
                        Parent sidebar = new FXMLLoader(EditorChromeAlignmentTest.class
                                .getResource("/com/example/jylos/ui/view/SidebarView.fxml"), bundle).load();
                        HBox window = new HBox(sidebar, editor);
                        HBox.setHgrow(editor, Priority.ALWAYS);
                        Scene scene = new Scene(window, 1400, 900);
                        scene.getStylesheets().add(EditorChromeAlignmentTest.class
                                .getResource("/com/example/jylos/ui/css/" + theme).toExternalForm());
                        window.applyCss();
                        window.layout();
                        TextField title = (TextField) editor.lookup(".title-field");
                        result.set(List.of(editor.lookup(".editor-header").getLayoutBounds().getHeight(),
                                sidebar.lookup(".sidebar-nav-bar").getLayoutBounds().getHeight(),
                                title.getFont().getSize()));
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
                String at = theme + ", content " + size + "px: ";
                double sideHeader = result.get().get(1);
                assertTrue(sideHeader > 30 && sideHeader <= 38, at + "side panel header: " + sideHeader);
                assertEquals(sideHeader, result.get().get(0), at + "editor header vs side panel header");
                double titleFont = result.get().get(2);
                assertTrue(titleFont >= Math.min(size + 2, 20) - 0.01 && titleFont <= 20.01,
                        at + "title font " + titleFont);
            }
        }
    }

    @Test
    void theGraphViewsHeaderHasTheEditorHeadersBackground() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        for (String theme : new String[] {"modern-theme.css", "dark-theme.css"}) {
            AtomicReference<List<Paint>> result = new AtomicReference<>();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            CountDownLatch done = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    ResourceBundle bundle = ResourceBundle.getBundle("com.example.jylos.i18n.messages",
                            Locale.forLanguageTag("es"));
                    Parent editor = new FXMLLoader(EditorChromeAlignmentTest.class
                            .getResource("/com/example/jylos/ui/view/EditorView.fxml"), bundle).load();
                    Parent graph = new FXMLLoader(EditorChromeAlignmentTest.class
                            .getResource("/com/example/jylos/ui/view/GraphView.fxml"), bundle).load();
                    HBox window = new HBox(editor, graph);
                    Scene scene = new Scene(window, 1400, 900);
                    scene.getStylesheets().add(EditorChromeAlignmentTest.class
                            .getResource("/com/example/jylos/ui/css/" + theme).toExternalForm());
                    window.applyCss();
                    result.set(List.of(background(editor.lookup(".editor-header")),
                            background(graph.lookup(".graph-toolbar"))));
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
            Paint editorHeader = result.get().get(0);
            assertNotNull(editorHeader, theme + ": editor header has no background");
            assertEquals(editorHeader, result.get().get(1), theme + ": graph view header vs editor header");
        }
    }

    @TempDir
    Path tempDir;

    @Test
    void theImageAndPdfViewersBarsAreEquallyTall() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        Path pdf = tempDir.resolve("doc.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(pdf.toFile());
        }
        Path png = tempDir.resolve("img.png");
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", png.toFile());
        for (String theme : new String[] {"modern-theme.css", "dark-theme.css"}) {
            AtomicReference<List<Double>> result = new AtomicReference<>();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            CountDownLatch done = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    ResourceBundle bundle = ResourceBundle.getBundle("com.example.jylos.i18n.messages",
                            Locale.forLanguageTag("es"));
                    Region image = FileViewer.forAttachment(png, AttachmentType.IMAGE, bundle);
                    Region document = FileViewer.forAttachment(pdf, AttachmentType.PDF, bundle);
                    HBox window = new HBox(image, document);
                    Scene scene = new Scene(window, 1400, 900);
                    scene.getStylesheets().add(EditorChromeAlignmentTest.class
                            .getResource("/com/example/jylos/ui/css/" + theme).toExternalForm());
                    window.applyCss();
                    window.layout();
                    result.set(List.of(image.lookup(".viewer-toolbar").getLayoutBounds().getHeight(),
                            document.lookup(".viewer-toolbar").getLayoutBounds().getHeight()));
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
            double imageBar = result.get().get(0), pdfBar = result.get().get(1);
            assertTrue(imageBar > 24 && imageBar <= 38, theme + ": image viewer bar not compact: " + imageBar);
            assertEquals(imageBar, pdfBar, theme + ": PDF viewer bar vs image viewer bar");
        }
    }

    private static Paint background(Node node) {
        Background background = ((Region) node).getBackground();
        return background == null || background.getFills().isEmpty() ? null : background.getFills().get(0).getFill();
    }

    /** [editor header height, side panel header height, format bar bottom, editor bottom, notes list header height, side panel filter row height, right panel tabs row height, graph view header height]. */
    private static List<Double> measure(String theme) throws Exception {
        AtomicReference<List<Double>> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                ResourceBundle bundle = ResourceBundle.getBundle("com.example.jylos.i18n.messages",
                        Locale.forLanguageTag("es"));
                FXMLLoader editorLoader = new FXMLLoader(
                        EditorChromeAlignmentTest.class.getResource("/com/example/jylos/ui/view/EditorView.fxml"), bundle);
                Parent editor = editorLoader.load();
                ((EditorController) editorLoader.getController()).loadNote(new Note("Carpeta/Nota.md", "Nota", "texto"));
                Parent sidebar = new FXMLLoader(
                        EditorChromeAlignmentTest.class.getResource("/com/example/jylos/ui/view/SidebarView.fxml"), bundle)
                        .load();
                Parent notes = new FXMLLoader(
                        EditorChromeAlignmentTest.class.getResource("/com/example/jylos/ui/view/NotesListView.fxml"), bundle)
                        .load();
                SideDock right = new SideDock();
                right.addView("links", "Links", new FontIcon("fth-link"), new Label("links"));
                Parent graph = new FXMLLoader(
                        EditorChromeAlignmentTest.class.getResource("/com/example/jylos/ui/view/GraphView.fxml"), bundle)
                        .load();
                HBox window = new HBox(sidebar, notes, editor, right, graph);
                HBox.setHgrow(editor, Priority.ALWAYS);
                Scene scene = new Scene(window, 1400, 900);
                scene.getStylesheets().add(EditorChromeAlignmentTest.class
                        .getResource("/com/example/jylos/ui/css/" + theme).toExternalForm());
                window.applyCss();
                window.layout();
                List<Double> out = new ArrayList<>();
                out.add(editor.lookup(".editor-header").getLayoutBounds().getHeight());
                out.add(sidebar.lookup(".sidebar-nav-bar").getLayoutBounds().getHeight());
                Node format = editor.lookup(".format-toolbar-container");
                out.add(sceneBounds(format).getMaxY());
                out.add(sceneBounds(editor).getMaxY());
                out.add(notes.lookup(".notes-header").getLayoutBounds().getHeight());
                out.add(sidebar.lookup(".sidebar-toolbar").getLayoutBounds().getHeight());
                out.add(right.lookup(".side-dock-tabs").getLayoutBounds().getHeight());
                out.add(graph.lookup(".graph-toolbar").getLayoutBounds().getHeight());
                result.set(out);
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

    private static Bounds sceneBounds(Node node) {
        return node.localToScene(node.getLayoutBounds());
    }
}
