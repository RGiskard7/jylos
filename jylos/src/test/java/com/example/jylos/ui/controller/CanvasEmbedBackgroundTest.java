package com.example.jylos.ui.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.NoteService;
import com.example.jylos.ui.web.HtmlView;
import com.example.jylos.util.NoteMarkdown;

/**
 * A canvas embedded in a note shows its groups' background images, in the reading view and in
 * Live Preview: the image is read from the vault (its path starts at the vault's root, wherever
 * the note is) and put in the page, as the page's other images are. Nothing outside the vault,
 * and nothing that is not an image, is read into the page.
 */
class CanvasEmbedBackgroundTest {

    private static final byte[] BANNER = "banner-image-bytes".getBytes(StandardCharsets.UTF_8);
    private static final byte[] SECRET = "outside-secret-bytes".getBytes(StandardCharsets.UTF_8);
    private static final byte[] DECOY = "same-path-from-the-note-folder".getBytes(StandardCharsets.UTF_8);
    private static final byte[] NOTE_TEXT = "a note that is not an image".getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path sandbox;

    private NoteService notes;
    private Note note;

    @BeforeEach
    void setUp() throws Exception {
        Path vault = Files.createDirectories(sandbox.resolve("vault"));
        Files.createDirectories(vault.resolve("Imgs"));
        Files.createDirectories(vault.resolve("Sub"));
        Files.write(vault.resolve("Imgs/ban ner.png"), BANNER);
        // The same path from the note's folder is another image: the canvas means the one at the root.
        Files.createDirectories(vault.resolve("Sub/Imgs"));
        Files.write(vault.resolve("Sub/Imgs/ban ner.png"), DECOY);
        Files.write(sandbox.resolve("secret.png"), SECRET);
        Files.write(vault.resolve("Imgs/notes.png.md"), NOTE_TEXT);
        Files.writeString(vault.resolve("Board.canvas"), """
                {"nodes":[
                  {"id":"a","type":"group","x":0,"y":0,"width":300,"height":200,"background":"Imgs/ban ner.png"},
                  {"id":"b","type":"group","x":400,"y":0,"width":300,"height":200,"background":"../secret.png"},
                  {"id":"c","type":"group","x":0,"y":300,"width":300,"height":200,"background":"Imgs/notes.png.md"},
                  {"id":"t","type":"text","x":20,"y":20,"width":100,"height":50,"text":"card"}
                ],"edges":[]}""", StandardCharsets.UTF_8);
        // The note is in a folder; the background's path starts at the vault's root.
        Files.writeString(vault.resolve("Sub/Otra.md"), "# Otra\n\n![[Board.canvas]]\n", StandardCharsets.UTF_8);
        Files.write(vault.resolve("Imgs/foto.png"), BANNER);
        Files.writeString(vault.resolve("Sub/Con imagen.md"), "Texto\n\n![[foto.png]]\n", StandardCharsets.UTF_8);
        notes = new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
        note = notes.getNoteById("Sub/Otra.md").orElseThrow();
    }

    @Test
    void theReadingViewShowsTheGroupBackgroundAndNothingElseOfTheDisk() {
        String html = NoteMarkdown.renderBody(notes, note.getContent(), note, false);

        assertEquals(List.of("Imgs/ban ner.png=" + dataUri(BANNER), "../secret.png=none", "Imgs/notes.png.md=none"),
                backgrounds(html));
        assertFalse(html.contains(encoded(SECRET)) || html.contains(encoded(NOTE_TEXT)), html);
    }

    @Test
    void livePreviewShowsTheGroupBackgroundToo() {
        String html = livePreview().renderEditorEmbed("Board.canvas");

        assertEquals(List.of("Imgs/ban ner.png=" + dataUri(BANNER), "../secret.png=none", "Imgs/notes.png.md=none"),
                backgrounds(html));
        assertFalse(html.contains(encoded(SECRET)) || html.contains(encoded(NOTE_TEXT)), html);
    }

    /** The cards are solid in the page's paper: light in a light page, dark in a dark one. */
    @Test
    void theCardsAreInThePapersColourOfEachView() {
        EditorPreviewSupport live = livePreview();
        live.setDarkTheme(true);

        assertEquals(List.of("#ffffff", "#26272d", "#ffffff", "#26272d"), List.of(
                cardPaper(NoteMarkdown.renderBody(notes, note.getContent(), note, false)),
                cardPaper(NoteMarkdown.renderBody(notes, note.getContent(), note, true)),
                cardPaper(livePreview().renderEditorEmbed("Board.canvas")),
                cardPaper(live.renderEditorEmbed("Board.canvas"))));
    }

    private static String cardPaper(String html) {
        return String.join(",", Jsoup.parseBodyFragment(html).select("rect.canvas-mini-card-base").eachAttr("fill"));
    }

    /** An image inside an embedded note is in the page in Live Preview, as in the reading view. */
    @Test
    void livePreviewShowsTheImagesOfAnEmbeddedNote() {
        Document page = Jsoup.parseBodyFragment(livePreview().renderEditorEmbed("Con imagen"));

        assertEquals(List.of(dataUri(BANNER)), page.select("img:not(.emoji)").eachAttr("src"));
        assertTrue(page.text().contains("Texto"), page.html());
    }

    /** Each group's background as {@code path=its image}, or {@code path=none} when it has none. */
    private static List<String> backgrounds(String html) {
        Document page = Jsoup.parseBodyFragment(html);
        return page.select("[data-canvas-background]").stream()
                .map(image -> {
                    String style = image.attr("style");
                    int at = style.indexOf("url('");
                    String src = at < 0 ? "none" : style.substring(at + 5, style.indexOf("')", at));
                    return image.attr("data-canvas-background") + "=" + src;
                })
                .toList();
    }

    private static String dataUri(byte[] bytes) {
        return "data:image/png;base64," + encoded(bytes);
    }

    private static String encoded(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    private EditorPreviewSupport livePreview() {
        return new EditorPreviewSupport(new EditorPreviewSupport.Host() {
            @Override
            public HtmlView previewWebView() {
                return null;
            }

            @Override
            public boolean previewShown() {
                return false;
            }

            @Override
            public Note currentNote() {
                return note;
            }

            @Override
            public String liveContent() {
                return note.getContent();
            }

            @Override
            public NoteService noteService() {
                return notes;
            }

            @Override
            public boolean readableLineLength() {
                return false;
            }

            @Override
            public double contentFontSize() {
                return 0;
            }

            @Override
            public void openLink(String link, boolean newTab) {
            }

            @Override
            public void openTag(String tag) {
            }
        });
    }
}
