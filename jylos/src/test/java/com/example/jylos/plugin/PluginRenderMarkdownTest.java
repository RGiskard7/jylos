package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.NoteService;

/**
 * {@link PluginContext#renderMarkdown} gives a plugin the HTML the reading view draws for a
 * piece of Markdown, written in a given note: formatting, links to the vault's notes,
 * embedded notes and images found from that note.
 */
class PluginRenderMarkdownTest {

    @TempDir
    Path vault;

    private NoteService notes() {
        return new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
    }

    private static PluginContext context(NoteService notes) {
        return new PluginContext("render-test", notes, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private void write(String path, String content) throws Exception {
        Path file = vault.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    @Test
    void drawsMarkdownAsTheReadingViewDoesFromTheNoteItIsIn() throws Exception {
        write("Folder/Source.md", "Source note");
        write("Other.md", "Other **body**");
        Files.createDirectories(vault.resolve("Folder"));
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", vault.resolve("Folder/pic.png").toFile());
        NoteService notes = notes();
        Note source = notes.getNoteById("Folder/Source.md").orElseThrow();

        String html = context(notes).renderMarkdown("**b** [[Other]]\n\n![[Other]]\n\n![[pic.png]]", source, false);

        assertTrue(html.contains("<strong>b</strong>"), html);
        assertTrue(html.contains("jylos://open-note/Other"), "a link to a note of the vault: " + html);
        assertTrue(html.contains("class=\"embed\"") && html.contains("<strong>body</strong>"),
                "the embedded note's text: " + html);
        assertTrue(html.contains("src=\"data:image/png;base64,"), "the image beside the note, inlined: " + html);
    }

    @Test
    void anEmbedThatLeadsBackStopsWithANotice() throws Exception {
        write("A.md", "A embeds ![[B]]");
        write("B.md", "B embeds ![[A]]");
        NoteService notes = notes();
        Note a = notes.getNoteById("A.md").orElseThrow();

        String html = context(notes).renderMarkdown("![[B]]", a, false);

        assertTrue(html.contains("B embeds"), html);
        assertTrue(html.contains("A embeds"), html);
        assertTrue(html.contains("embed-cycle") || html.contains("embed-too-deep"), html);
    }

    @Test
    void withoutANoteOrAVaultItStillDrawsTheMarkdown() {
        String html = context(null).renderMarkdown("*i* and `code`", null, true);
        assertTrue(html.contains("<em>i</em>") && html.contains("<code>code</code>"), html);
        assertEquals("", context(null).renderMarkdown(null, null, false));
    }
}
