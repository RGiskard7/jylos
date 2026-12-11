package com.example.jylos.ui.controller;

import static com.example.jylos.tests.FxTestSupport.onFx;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.service.NoteService;
import com.example.jylos.tests.FxTestSupport;
import com.example.jylos.ui.components.CanvasView;
import com.example.jylos.workspace.CanvasViewStore;
import com.example.jylos.workspace.CanvasViewStore.View;

/**
 * A canvas opens in the editor where it was left, kept in the app's data, and where it is
 * left after moving it is kept: also when another canvas was opened in between.
 */
class CanvasOpensWhereItWasLeftTest {

    private static final String DOC = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"A"},
              {"id":"b","type":"text","x":600,"y":300,"width":200,"height":100,"text":"B"}
            ],"edges":[]}""";

    @TempDir
    Path dir;

    @Test
    void aCanvasOpensWhereItWasLeftAndKeepsWhereItIsLeftAgain() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        Path vault = Files.createDirectories(dir.resolve("vault"));
        Files.writeString(vault.resolve("Mapa.canvas"), DOC, StandardCharsets.UTF_8);
        Files.writeString(vault.resolve("Otro.canvas"), DOC, StandardCharsets.UTF_8);
        NoteService notes = new NoteService(new NoteDAOFileSystem(vault.toString()),
                new FolderDAOFileSystem(vault.toString()));
        CanvasViewStore store = new CanvasViewStore(dir.resolve("canvas-views.json"));
        store.put(vault.resolve("Mapa.canvas"), new View(300, 50, 2));

        EditorController[] editor = new EditorController[1];
        View opened = onFx(() -> {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/jylos/ui/view/EditorView.fxml"),
                    ResourceBundle.getBundle("com.example.jylos.i18n.messages", Locale.forLanguageTag("es")));
            Pane root = new Pane((Parent) loader.load());
            new Scene(root, 900, 600);
            editor[0] = loader.getController();
            set(editor[0], "noteService", notes);
            editor[0].setCanvasViewStore(store);
            editor[0].loadNote(notes.getNoteById("Mapa.canvas").orElseThrow());
            root.applyCss();
            root.layout();
            View view = canvas(editor[0]).currentView();
            // Moved by the user: the wheel pans 100 down the canvas, at zoom 2.
            scroll(canvas(editor[0]), 0, -200);
            return rounded(view);
        });
        Thread.sleep(800);
        Optional<View> kept = new CanvasViewStore(dir.resolve("canvas-views.json")).get(vault.resolve("Mapa.canvas"))
                .map(CanvasOpensWhereItWasLeftTest::rounded);

        View back = onFx(() -> {
            editor[0].loadNote(notes.getNoteById("Otro.canvas").orElseThrow());
            editor[0].loadNote(notes.getNoteById("Mapa.canvas").orElseThrow());
            return rounded(canvas(editor[0]).currentView());
        });

        assertEquals(List.of(new View(300, 50, 2), Optional.of(new View(300, 150, 2)), new View(300, 150, 2)),
                List.of(opened, kept, back));
    }

    private static CanvasView canvas(EditorController editor) throws Exception {
        Field field = EditorController.class.getDeclaredField("currentCanvasView");
        field.setAccessible(true);
        return (CanvasView) field.get(editor);
    }

    private static void scroll(CanvasView view, double dx, double dy) {
        Node viewport = view.lookup(".canvas-viewport");
        Point2D p = viewport.localToScene(100, 100);
        Event.fireEvent(viewport, new ScrollEvent(ScrollEvent.SCROLL, p.getX(), p.getY(), p.getX(), p.getY(),
                false, false, false, false, false, false, dx, dy, dx, dy,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
    }

    private static View rounded(View view) {
        return new View(Math.round(view.x() * 1000) / 1000.0 + 0.0, Math.round(view.y() * 1000) / 1000.0 + 0.0,
                Math.round(view.zoom() * 1000) / 1000.0 + 0.0);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = EditorController.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
