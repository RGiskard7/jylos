package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.dao.filesystem.TagDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.event.EventBus;
import com.example.jylos.event.events.NoteEvents;
import com.example.jylos.graph.GraphBuilder;
import com.example.jylos.graph.GraphData;
import com.example.jylos.service.BacklinkService;
import com.example.jylos.service.LinkOccurrences;
import com.example.jylos.service.LinkOccurrences.Occurrence;
import com.example.jylos.service.NoteService;
import com.example.jylos.service.TagService;

/**
 * A canvas links to what its cards show and to what its text cards link: those notes list it
 * among their backlinks, and the graph joins it to them, as a note that links them.
 *
 * <pre>
 * Board.canvas: a card of Plan (its section Second), a text card with [[Idea]],
 *               a card of Other.canvas, a group with banner.png behind
 *               (saved again with a card of Later in place of the one of Plan)
 * Ref.md:       [[Plan]]
 * </pre>
 */
class CanvasLinksTest {

    @TempDir
    Path vault;
    private NoteService notes;
    private BacklinkService backlinks;
    private GraphBuilder graph;

    @BeforeEach
    void setUp() throws Exception {
        write("Plan.md", "# Plan\n\n## Second\n");
        write("Idea.md", "An idea");
        write("Later.md", "Shown later");
        write("Ref.md", "[[Plan]]");
        write("Other.canvas", "{\"nodes\":[],\"edges\":[]}");
        Files.write(vault.resolve("banner.png"), new byte[] {1});
        write("Board.canvas", board(true));
        NoteDAOFileSystem dao = new NoteDAOFileSystem(vault.toString());
        notes = new NoteService(dao, new FolderDAOFileSystem(vault.toString()));
        backlinks = new BacklinkService(notes, EventBus.getInstance());
        graph = new GraphBuilder(notes, new TagService(new TagDAOFileSystem(dao), dao));
    }

    @AfterEach
    void tearDown() {
        backlinks.shutdown();
        EventBus.getInstance().clear();
    }

    @Test
    void theNotesACanvasShowsOrLinksListItAmongTheirBacklinks() {
        assertEquals(List.of("Board.canvas", "Ref"), titles(backlinks.backlinksFor(note("Plan.md"))));
        assertEquals(List.of("Board.canvas"), titles(backlinks.backlinksFor(note("Idea.md"))));
        assertEquals(List.of(), titles(backlinks.backlinksFor(note("Ref.md"))));
    }

    @Test
    void theGraphJoinsACanvasToTheNotesAndFilesItShows() {
        GraphData plain = graph.buildGlobalGraph(new GraphBuilder.Options(false, false, true));
        GraphData withFiles = graph.buildGlobalGraph(new GraphBuilder.Options(false, false, true, true));

        assertEquals(Set.of("Board.canvas->Idea.md", "Board.canvas->Other.canvas", "Board.canvas->Plan.md",
                "Ref.md->Plan.md"), edges(plain));
        assertEquals(Set.of("Board.canvas->Idea.md", "Board.canvas->Other.canvas", "Board.canvas->Plan.md",
                "Board.canvas->banner.png", "Ref.md->Plan.md"), edges(withFiles));
    }

    @Test
    void aCanvasSavedLinksWhatItShowsThen() {
        assertEquals(List.of("Board.canvas", "Ref"), titles(backlinks.backlinksFor(note("Plan.md"))));

        assertEquals(List.of(), titles(backlinks.backlinksFor(note("Later.md"))));

        Note canvas = notes.getNoteById("Board.canvas").orElseThrow();
        canvas.setContent(board(false));
        notes.updateNote(canvas);
        EventBus.getInstance().publishSync(new NoteEvents.NoteSavedEvent(canvas));

        assertEquals(List.of("Ref"), titles(backlinks.backlinksFor(note("Plan.md"))));
        assertEquals(List.of("Board.canvas"), titles(backlinks.backlinksFor(note("Later.md"))));
        assertEquals(List.of("Board.canvas"), titles(backlinks.backlinksFor(note("Idea.md"))));
        assertEquals(Set.of("Board.canvas->Idea.md", "Board.canvas->Later.md", "Board.canvas->Other.canvas",
                "Ref.md->Plan.md"),
                edges(graph.buildGlobalGraph(new GraphBuilder.Options(false, false, true))));
    }

    @Test
    void theBacklinksPanelShowsEachCardOfACanvasThatLinksTheNote() {
        assertEquals(List.of("Board.canvas: Plan.md#Second | Plan.md#Second", "Ref: [[Plan]] | [[Plan]]"),
                places(backlinks.backlinkGroups(note("Plan.md"))));
        assertEquals(List.of("Board.canvas: See [[Idea]] | [[Idea]]"),
                places(backlinks.backlinkGroups(note("Idea.md"))));
    }

    @Test
    void twoCardsOfACanvasNeverShareALineInThePanel() {
        String json = "{\"nodes\":["
                + "{\"id\":\"a\",\"type\":\"file\",\"x\":0,\"y\":0,\"width\":1,\"height\":1,\"file\":\"Plan.md\"},"
                + "{\"id\":\"b\",\"type\":\"text\",\"x\":0,\"y\":0,\"width\":1,\"height\":1,"
                + "\"text\":\"[[Plan]]\\nmore\\n[[Plan|again]]\"},"
                + "{\"id\":\"c\",\"type\":\"text\",\"x\":0,\"y\":0,\"width\":1,\"height\":1,\"text\":\"[[Plan]]\"}"
                + "],\"edges\":[]}";

        List<Integer> lines = LinkOccurrences.canvasLinks(json).stream().map(Occurrence::line).toList();

        assertEquals(List.of(0, 1, 3, 4), lines);
    }

    @Test
    void anOpenCanvasLinksOutToTheNotesOfItsCards() {
        List<String> out = backlinks.outgoingLinks(note("Board.canvas")).stream()
                .map(link -> link.name() + " " + link.count() + (link.resolved() ? "" : "?")).toList();

        assertEquals(List.of("Plan 1", "Idea 1"), out);
    }

    /** Each place as "source: line | the part marked as the link". */
    private static List<String> places(List<BacklinkService.LinkGroup> groups) {
        List<String> out = new ArrayList<>();
        for (BacklinkService.LinkGroup group : groups) {
            for (Occurrence o : group.occurrences()) {
                out.add(group.note().getTitle() + ": " + o.lineText() + " | " + o.matched());
            }
        }
        return out;
    }

    /** The board: with its card of Plan, or with one of Later instead. */
    private static String board(boolean withPlan) {
        String plan = withPlan
                ? "{\"id\":\"p\",\"type\":\"file\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,"
                        + "\"file\":\"Plan.md\",\"subpath\":\"#Second\"},"
                : "{\"id\":\"l\",\"type\":\"file\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,"
                        + "\"file\":\"Later.md\"},";
        return "{\"nodes\":[" + plan
                + "{\"id\":\"t\",\"type\":\"text\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"text\":\"See [[Idea]]\"},"
                + "{\"id\":\"o\",\"type\":\"file\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"file\":\"Other.canvas\"},"
                + "{\"id\":\"g\",\"type\":\"group\",\"x\":0,\"y\":0,\"width\":10,\"height\":10,\"background\":\"banner.png\"}"
                + "],\"edges\":[]}";
    }

    private void write(String name, String text) throws Exception {
        Files.writeString(vault.resolve(name), text, StandardCharsets.UTF_8);
    }

    private Note note(String id) {
        return notes.getNoteById(id).orElseThrow();
    }

    private static List<String> titles(List<Note> found) {
        return found.stream().map(Note::getTitle).sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static Set<String> edges(GraphData data) {
        Set<String> edges = new TreeSet<>();
        data.edges().forEach(edge -> edges.add(edge.source() + "->" + edge.target()));
        return edges;
    }
}
