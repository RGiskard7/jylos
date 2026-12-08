package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.jylos.service.LinkUpdates;
import com.example.jylos.util.CanvasModel;

/**
 * What a note or a canvas says after the files it links to were renamed or moved: each link
 * that no longer reaches the file it reached points to it again, written as it was (a name, a
 * path, a relative path, with or without {@code .md}, with its section and its text).
 */
class LinkUpdatesTest {

    /** The vault after the moves, and what moved (old path to new path). */
    private static LinkUpdates.Vault vault(List<String> pathsAfter, Map<String, String> moves) {
        return LinkUpdates.Vault.of(pathsAfter, Map.of(), moves);
    }

    @Test
    void aRenamedNotesLinksTakeItsNewNameKeepingSectionTextAndEmbed() {
        LinkUpdates.Vault v = vault(List.of("Plan v2.md", "Ref.md", "Other.md"), Map.of("Plan.md", "Plan v2.md"));

        String text = "See [[Plan]], [[Plan#Second|the second]], ![[Plan#^b1]] and [[Other]].";

        assertEquals("See [[Plan v2]], [[Plan v2#Second|the second]], ![[Plan v2#^b1]] and [[Other]].",
                LinkUpdates.rewriteMarkdown(text, "Ref.md", v));
    }

    @Test
    void aLinkWrittenAsAPathStaysAPathAndKeepsItsExtension() {
        LinkUpdates.Vault v = vault(List.of("Projects/Plan v2.md", "Notes/Ref.md"),
                Map.of("Projects/Plan.md", "Projects/Plan v2.md"));

        assertEquals("[[Projects/Plan v2]] [[Projects/Plan v2.md|plan]]",
                LinkUpdates.rewriteMarkdown("[[Projects/Plan]] [[Projects/Plan.md|plan]]", "Notes/Ref.md", v));
    }

    @Test
    void aLinkByNameThatStillReachesTheMovedNoteIsLeftAsItIs() {
        LinkUpdates.Vault v = vault(List.of("Archive/Plan.md", "Ref.md"), Map.of("Plan.md", "Archive/Plan.md"));
        String text = "[[Plan]] and [[Plan.md]]";

        assertSame(text, LinkUpdates.rewriteMarkdown(text, "Ref.md", v));
    }

    /** A link to a file that stayed where it was is not changed, though a moved file now has its name nearer. */
    @Test
    void aLinkToAFileThatDidNotMoveIsLeftEvenWhenAMovedFileNowTakesItsName() {
        LinkUpdates.Vault v = vault(List.of("A/Ref.md", "Notes/Ref.md", "Notes/X.md"), Map.of("B/Ref.md", "Notes/Ref.md"));
        String text = "[[Ref]]";

        assertSame(text, LinkUpdates.rewriteMarkdown(text, "Notes/X.md", v));
    }

    @Test
    void aNameAnotherNoteAlsoHasIsWrittenWithItsFolder() {
        LinkUpdates.Vault v = vault(List.of("A/Plan.md", "B/Plan.md", "Ref.md"), Map.of("B/Other.md", "B/Plan.md"));

        assertEquals("[[B/Plan]]", LinkUpdates.rewriteMarkdown("[[Other]]", "Ref.md", v));
    }

    @Test
    void markdownLinksKeepTheirFormEncodedOrBetweenAngleBrackets() {
        LinkUpdates.Vault v = vault(List.of("Plan v2.md", "Ref.md"), Map.of("Plan.md", "Plan v2.md"));

        assertEquals("[see](Plan%20v2.md#Second) and [too](<Plan v2.md>) and [web](https://x.org/Plan.md)",
                LinkUpdates.rewriteMarkdown("[see](Plan.md#Second) and [too](<Plan.md>) and [web](https://x.org/Plan.md)",
                        "Ref.md", v));
    }

    @Test
    void linksToAMovedFileTakeItsNewPlace() {
        LinkUpdates.Vault v = vault(List.of("img/back.png", "Ref.md", "A/Other.png", "B/Other.png"),
                Map.of("banner.png", "img/back.png", "A/pic.png", "B/Other.png"));

        assertEquals("![[back.png]] ![](back.png) ![[B/Other.png]]",
                LinkUpdates.rewriteMarkdown("![[banner.png]] ![](banner.png) ![[pic.png]]", "Ref.md", v));
    }

    @Test
    void relativeLinksAreWrittenFromTheNoteEvenWhenTheNoteItselfMoved() {
        LinkUpdates.Vault moved = vault(List.of("Archive/Plan.md", "Notes/Ref.md"), Map.of("Plan.md", "Archive/Plan.md"));
        assertEquals("[x](../Archive/Plan.md)", LinkUpdates.rewriteMarkdown("[x](../Plan.md)", "Notes/Ref.md", moved));

        LinkUpdates.Vault itself = vault(List.of("Notes/Sister.md", "Other/Sub/Ref.md"),
                Map.of("Notes/Ref.md", "Other/Sub/Ref.md"));
        assertEquals("[x](../../Notes/Sister.md)",
                LinkUpdates.rewriteMarkdown("[x](./Sister.md)", "Other/Sub/Ref.md", itself));
    }

    @Test
    void linksInCodeUnresolvedLinksAndAliasesAreLeftAlone() {
        LinkUpdates.Vault v = LinkUpdates.Vault.of(List.of("Plan v2.md", "Ref.md"), Map.of("Planning", "Plan v2.md"),
                Map.of("Plan.md", "Plan v2.md"));
        String text = "`[[Plan]]`\n```\n[[Plan]]\n```\n[[Missing]] [[Planning]] [[#Local]]";

        assertSame(text, LinkUpdates.rewriteMarkdown(text, "Ref.md", v));
    }

    @Test
    void aCanvasPointsItsCardsBackgroundsAndTextLinksToWhereTheFilesWent() {
        LinkUpdates.Vault v = vault(List.of("Plan v2.md", "img/back.png", "Board.canvas", "Other.md"),
                Map.of("Plan.md", "Plan v2.md", "banner.png", "img/back.png"));
        String json = """
                {"nodes":[
                  {"id":"f","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Plan.md","subpath":"#Second","mine":1},
                  {"id":"o","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Other.md"},
                  {"id":"g","type":"group","x":0,"y":0,"width":10,"height":10,"background":"banner.png"},
                  {"id":"t","type":"text","x":0,"y":0,"width":10,"height":10,"text":"See [[Plan]]"}
                ],"edges":[]}""";

        String updated = LinkUpdates.rewriteCanvas(json, "Board.canvas", v);

        List<CanvasModel.CanvasNode> nodes = CanvasModel.parse(updated).nodes();
        assertEquals(List.of("Plan v2.md#Second", "Other.md", "img/back.png", "See [[Plan v2]]"),
                List.of(nodes.get(0).file() + nodes.get(0).subpath(), nodes.get(1).file(), nodes.get(2).background(),
                        nodes.get(3).text()));
        assertEquals(true, updated.contains("\"mine\""), "what the app does not know is kept");
        String untouched = "{\"nodes\":[{\"id\":\"o\",\"type\":\"file\",\"file\":\"Other.md\"}]}";
        assertSame(untouched, LinkUpdates.rewriteCanvas(untouched, "Board.canvas", v));
    }
}
