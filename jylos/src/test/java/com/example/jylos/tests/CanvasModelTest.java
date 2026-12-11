package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.jylos.util.CanvasModel;
import com.example.jylos.util.CanvasModel.CanvasDoc;
import com.example.jylos.util.CanvasModel.CanvasNode;

class CanvasModelTest {

    @Test
    void parsesNodesAndEdges() {
        String json = """
                {
                  "nodes": [
                    {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"Hello"},
                    {"id":"b","type":"file","x":300,"y":50,"width":250,"height":120,"file":"Folder/Note.md","color":"4"},
                    {"id":"g","type":"group","x":-20,"y":-20,"width":600,"height":300,"label":"My group"}
                  ],
                  "edges": [
                    {"id":"e1","fromNode":"a","toNode":"b","fromSide":"right","toSide":"left","label":"links to"}
                  ]
                }""";
        CanvasDoc doc = CanvasModel.parse(json);

        assertEquals(3, doc.nodes().size());
        assertEquals(1, doc.edges().size());

        CanvasNode a = doc.nodes().get(0);
        assertEquals("a", a.id());
        assertEquals("text", a.type());
        assertEquals(200, a.width());
        assertEquals("Hello", a.text());

        CanvasNode b = doc.nodes().get(1);
        assertEquals("file", b.type());
        assertEquals("Folder/Note.md", b.file());
        assertEquals("4", b.color());

        var e = doc.edges().get(0);
        assertEquals("a", e.fromNode());
        assertEquals("b", e.toNode());
        assertEquals("right", e.fromSide());
        assertEquals("links to", e.label());
    }

    @Test
    void emptyOrInvalidInputYieldsEmptyDoc() {
        assertTrue(CanvasModel.parse(null).isEmpty());
        assertTrue(CanvasModel.parse("").isEmpty());
        assertTrue(CanvasModel.parse("not json").isEmpty());
        assertTrue(CanvasModel.parse("[]").isEmpty(), "a JSON array (not an object) is not a canvas");
    }

    @Test
    void skipsMalformedEntriesButKeepsValidOnes() {
        String json = """
                {
                  "nodes": [
                    {"type":"text","x":0,"y":0},
                    {"id":"ok","type":"text","x":1,"y":2,"width":10,"height":20,"text":"keep"},
                    "garbage"
                  ],
                  "edges": [
                    {"id":"bad"},
                    {"id":"e","fromNode":"ok","toNode":"ok"}
                  ]
                }""";
        CanvasDoc doc = CanvasModel.parse(json);
        assertEquals(1, doc.nodes().size(), "node without id is dropped, non-object is dropped");
        assertEquals("ok", doc.nodes().get(0).id());
        assertEquals(1, doc.edges().size(), "edge without from/to is dropped");
    }

    @Test
    void missingNumericFieldsDefaultToZero() {
        CanvasDoc doc = CanvasModel.parse("{\"nodes\":[{\"id\":\"a\",\"type\":\"text\"}]}");
        assertEquals(1, doc.nodes().size());
        assertEquals(0, doc.nodes().get(0).x());
        assertEquals(0, doc.nodes().get(0).width());
    }

    @Test
    void documentMoveNodeUpdatesPositionAndPreservesUnknownFields() {
        // Includes a field this app does not model ("styleAttributes") to verify round-trip.
        String json = """
                {"nodes":[
                  {"id":"a","type":"text","x":0,"y":0,"width":200,"height":100,"text":"Hi",
                   "styleAttributes":{"shape":"pill"}}
                ],"edges":[]}""";
        CanvasModel.Document doc = CanvasModel.Document.parse(json);
        doc.moveNode("a", 333.7, 90.2);

        // The in-memory view reflects the move (rounded to integers).
        assertEquals(334, doc.nodes().get(0).x());
        assertEquals(90, doc.nodes().get(0).y());

        // The serialized JSON keeps the unknown field and the new coordinates.
        String out = doc.toJson();
        assertTrue(out.contains("styleAttributes"), out);
        assertTrue(out.contains("pill"));
        assertTrue(out.contains("334"));
    }

    @Test
    void documentParseAddsEmptyArraysAndSerializesEmptyCanvas() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        assertTrue(doc.isEmpty());
        String out = doc.toJson();
        assertTrue(out.contains("\"nodes\""));
        assertTrue(out.contains("\"edges\""));
    }

    @Test
    void documentAddTextNodeCreatesNodeWithGeneratedId() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String id = doc.addTextNode(10.4, 20.6, 250, 120, "Nueva nota");

        assertEquals(1, doc.nodes().size());
        CanvasNode n = doc.nodes().get(0);
        assertEquals(id, n.id());
        assertEquals("text", n.type());
        assertEquals(10, n.x());
        assertEquals(21, n.y());
        assertEquals(250, n.width());
        assertEquals("Nueva nota", n.text());

        // The new node survives serialization.
        String out = doc.toJson();
        assertTrue(out.contains(id), out);
        assertTrue(out.contains("Nueva nota"));
    }

    @Test
    void documentSetNodeTextUpdatesExistingNode() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String id = doc.addTextNode(0, 0, 200, 100, "old");
        doc.setNodeText(id, "updated body");

        assertEquals("updated body", doc.nodes().get(0).text());
        assertTrue(doc.toJson().contains("updated body"));
    }

    @Test
    void documentAddEdgeConnectsNodesAndOmitsBlankSides() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String a = doc.addTextNode(0, 0, 100, 50, "A");
        String b = doc.addTextNode(200, 0, 100, 50, "B");
        String edgeId = doc.addEdge(a, "right", b, "left");

        assertEquals(1, doc.edges().size());
        CanvasModel.CanvasEdge e = doc.edges().get(0);
        assertEquals(edgeId, e.id());
        assertEquals(a, e.fromNode());
        assertEquals(b, e.toNode());
        assertEquals("right", e.fromSide());
        assertEquals("left", e.toSide());

        // A blank side is omitted from the JSON (Obsidian auto-anchors).
        String noSideId = doc.addEdge(a, "", b, "");
        String out = doc.toJson();
        assertTrue(out.contains(noSideId), out);
        CanvasModel.CanvasEdge e2 = doc.edges().stream()
                .filter(x -> noSideId.equals(x.id())).findFirst().orElseThrow();
        assertTrue(e2.fromSide().isEmpty());
        assertTrue(e2.toSide().isEmpty());
    }

    @Test
    void documentSetEdgeLabelSetsAndClears() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String a = doc.addTextNode(0, 0, 100, 50, "A");
        String b = doc.addTextNode(200, 0, 100, 50, "B");
        String edgeId = doc.addEdge(a, "right", b, "left");

        doc.setEdgeLabel(edgeId, "depends on");
        assertEquals("depends on", doc.edges().get(0).label());

        doc.setEdgeLabel(edgeId, " ");
        assertTrue(doc.edges().get(0).label().isEmpty());
        assertTrue(!doc.toJson().contains("depends on"));
    }

    @Test
    void documentAddLinkAndGroupNodes() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String link = doc.addLinkNode(0, 0, 250, 80, "https://example.com");
        String group = doc.addGroupNode(10, 10, 400, 300, "Area");

        assertEquals(2, doc.nodes().size());
        CanvasNode l = doc.nodes().stream().filter(n -> link.equals(n.id())).findFirst().orElseThrow();
        assertEquals("link", l.type());
        assertEquals("https://example.com", l.url());
        CanvasNode g = doc.nodes().stream().filter(n -> group.equals(n.id())).findFirst().orElseThrow();
        assertEquals("group", g.type());
        assertEquals("Area", g.label());
    }

    @Test
    void documentAddFileNodeStoresVaultReference() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String file = doc.addFileNode(15, 25, 320, 240, "Projects/Plan.md");

        assertEquals(1, doc.nodes().size());
        CanvasNode node = doc.nodes().stream().filter(n -> file.equals(n.id())).findFirst().orElseThrow();
        assertEquals("file", node.type());
        assertEquals("Projects/Plan.md", node.file());
        assertTrue(doc.toJson().contains("\"file\": \"Projects/Plan.md\""));
    }

    @Test
    void documentSetNodeLabelSetsAndClears() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String g = doc.addGroupNode(0, 0, 400, 300, "");
        doc.setNodeLabel(g, "Sprint 1");
        assertEquals("Sprint 1", doc.nodes().get(0).label());

        doc.setNodeLabel(g, "  ");
        assertTrue(doc.nodes().get(0).label().isEmpty(), "blank label is cleared");
        assertTrue(!doc.toJson().contains("Sprint 1"));
    }

    @Test
    void documentResizeNodeUpdatesSizeRounded() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String id = doc.addTextNode(0, 0, 200, 100, "x");
        doc.resizeNode(id, 333.6, 90.2);
        CanvasNode n = doc.nodes().get(0);
        assertEquals(334, n.width());
        assertEquals(90, n.height());
    }

    @Test
    void documentSetAndClearColors() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String a = doc.addTextNode(0, 0, 100, 50, "A");
        String b = doc.addTextNode(120, 0, 100, 50, "B");
        String e = doc.addEdge(a, "right", b, "left");

        doc.setNodeColor(a, "4");
        doc.setEdgeColor(e, "#ff0000");
        assertEquals("4", doc.nodes().get(0).color());
        assertEquals("#ff0000", doc.edges().get(0).color());

        // Clearing removes the color field entirely.
        doc.setNodeColor(a, null);
        doc.setEdgeColor(e, "");
        assertTrue(doc.nodes().get(0).color().isEmpty());
        assertTrue(doc.edges().get(0).color().isEmpty());
        assertTrue(!doc.toJson().contains("#ff0000"), "cleared edge color must not remain in JSON");
    }

    @Test
    void documentRemoveEdgeDropsOnlyThatEdge() {
        CanvasModel.Document doc = CanvasModel.Document.parse(null);
        String a = doc.addTextNode(0, 0, 100, 50, "A");
        String b = doc.addTextNode(200, 0, 100, 50, "B");
        String e1 = doc.addEdge(a, "right", b, "left");
        String e2 = doc.addEdge(b, "left", a, "right");

        doc.removeEdge(e1);

        assertEquals(1, doc.edges().size());
        assertEquals(e2, doc.edges().get(0).id());
        assertEquals(2, doc.nodes().size(), "removing an edge must not touch the nodes");
    }

    @Test
    void documentRemoveNodeAlsoRemovesAttachedEdges() {
        String json = """
                {"nodes":[
                  {"id":"a","type":"text","x":0,"y":0,"width":100,"height":50,"text":"A"},
                  {"id":"b","type":"text","x":200,"y":0,"width":100,"height":50,"text":"B"}
                ],"edges":[
                  {"id":"e1","fromNode":"a","toNode":"b"},
                  {"id":"e2","fromNode":"b","toNode":"a"}
                ]}""";
        CanvasModel.Document doc = CanvasModel.Document.parse(json);
        doc.removeNode("a");

        assertEquals(1, doc.nodes().size());
        assertEquals("b", doc.nodes().get(0).id());
        assertEquals(0, doc.edges().size(), "edges touching the removed node are dropped");

        String out = doc.toJson();
        assertTrue(out.contains("\"b\""));
        assertTrue(!out.contains("e1") && !out.contains("e2"), out);
    }

    private static final String THREE_CARDS = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":100,"height":50,"text":"A","color":"2","extra":"kept"},
              {"id":"b","type":"file","x":200,"y":0,"width":100,"height":50,"file":"Notas/B.md"},
              {"id":"c","type":"text","x":400,"y":0,"width":100,"height":50,"text":"C"}
            ],"edges":[
              {"id":"ab","fromNode":"a","fromSide":"right","toNode":"b","toSide":"left","label":"sigue"},
              {"id":"bc","fromNode":"b","toNode":"c"}
            ]}""";

    @Test
    void copyingCardsTakesThemWithTheEdgesBetweenThemOnly() {
        CanvasModel.Document doc = CanvasModel.Document.parse(THREE_CARDS);
        CanvasModel.Document copied = CanvasModel.Document.parse(doc.copyFragment(List.of("a", "b")));

        assertEquals(List.of("a", "b"), copied.nodes().stream().map(CanvasNode::id).toList());
        assertEquals(List.of("ab"), copied.edges().stream().map(CanvasModel.CanvasEdge::id).toList(),
                "bc leaves the copy: c was not copied");
        assertEquals(3, doc.nodes().size(), "copying leaves the canvas as it was");
    }

    @Test
    void pastingAddsNewCardsWithNewIdsMovedAndConnectedAmongThemselves() {
        CanvasModel.Document source = CanvasModel.Document.parse(THREE_CARDS);
        String fragment = source.copyFragment(List.of("a", "b"));
        CanvasModel.Document target = CanvasModel.Document.parse(THREE_CARDS);

        java.util.List<String> pasted = target.pasteFragment(fragment, 30, 40);

        assertEquals(2, pasted.size());
        assertTrue(Collections.disjoint(pasted, List.of("a", "b", "c")), "new ids: " + pasted);
        assertEquals(5, target.nodes().size());
        CanvasNode a2 = target.nodes().stream().filter(n -> n.id().equals(pasted.get(0))).findFirst().orElseThrow();
        CanvasNode b2 = target.nodes().stream().filter(n -> n.id().equals(pasted.get(1))).findFirst().orElseThrow();
        assertEquals(30, a2.x());
        assertEquals(40, a2.y());
        assertEquals(230, b2.x());
        assertEquals("A", a2.text());
        assertEquals("2", a2.color());
        assertEquals("Notas/B.md", b2.file());
        assertEquals(2, target.toJson().split("\"extra\"", -1).length - 1,
                "unknown fields travel too: the original card and its copy");

        CanvasModel.CanvasEdge copy = target.edges().stream()
                .filter(e -> e.fromNode().equals(a2.id())).findFirst().orElseThrow();
        assertEquals(b2.id(), copy.toNode());
        assertEquals("right", copy.fromSide());
        assertEquals("sigue", copy.label());
        assertTrue(!copy.id().equals("ab"), "the edge gets a new id too");
        assertEquals(3, target.edges().size());
    }

    @Test
    void pastingSomethingThatIsNotACanvasFragmentChangesNothing() {
        CanvasModel.Document doc = CanvasModel.Document.parse(THREE_CARDS);
        String before = doc.toJson();
        for (String junk : new String[] {null, "", "hola", "{\"nodes\":[]}", "[1,2]"}) {
            assertEquals(List.of(), doc.pasteFragment(junk, 30, 30), "pasting " + junk);
        }
        assertEquals(before, doc.toJson());
    }
    @Test
    void anEdgeHasAnArrowAtItsEndUnlessItSaysNoneAndAtItsStartOnlyIfItSaysArrow() {
        CanvasDoc doc = CanvasModel.parse("""
                {"nodes":[],"edges":[
                  {"id":"plain","fromNode":"a","toNode":"b"},
                  {"id":"none","fromNode":"a","toNode":"b","toEnd":"none"},
                  {"id":"both","fromNode":"a","toNode":"b","fromEnd":"arrow","toEnd":"arrow"},
                  {"id":"back","fromNode":"a","toNode":"b","fromEnd":"arrow","toEnd":"none"}
                ]}""");
        assertEquals(List.of("plain:-+", "none:--", "both:++", "back:+-"), doc.edges().stream()
                .map(e -> e.id() + ":" + (e.arrowAtStart() ? "+" : "-") + (e.arrowAtEnd() ? "+" : "-"))
                .toList());
    }

    @Test
    void settingTheDirectionOfAnEdgeWritesOnlyWhatDiffersFromTheDefaultAndKeepsTheRest() {
        CanvasModel.Document doc = CanvasModel.Document.parse("""
                {"nodes":[],"edges":[{"id":"e","fromNode":"a","toNode":"b","toEnd":"arrow","x-mine":1}]}""");
        doc.setEdgeEnds("e", false, false);
        assertEquals("--", ends(doc));
        assertTrue(doc.toJson().contains("\"toEnd\": \"none\""), doc.toJson());
        assertFalse(doc.toJson().contains("fromEnd"), doc.toJson());

        doc.setEdgeEnds("e", true, true);
        assertEquals("++", ends(doc));
        assertTrue(doc.toJson().contains("\"fromEnd\": \"arrow\""), doc.toJson());
        assertFalse(doc.toJson().contains("toEnd"), doc.toJson());

        doc.setEdgeEnds("e", false, true);
        assertEquals("-+", ends(doc));
        assertFalse(doc.toJson().contains("fromEnd") || doc.toJson().contains("toEnd"), doc.toJson());
        assertTrue(doc.toJson().contains("x-mine"), doc.toJson());
    }

    private static String ends(CanvasModel.Document doc) {
        CanvasModel.CanvasEdge e = doc.edges().get(0);
        return (e.arrowAtStart() ? "+" : "-") + (e.arrowAtEnd() ? "+" : "-");
    }

    @Test
    void aFileCardKeepsItsSubpathAndAGroupItsBackground() {
        CanvasDoc doc = CanvasModel.parse("""
                {"nodes":[
                  {"id":"f","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Plan.md","subpath":"#Second"},
                  {"id":"g","type":"group","x":0,"y":0,"width":10,"height":10,"background":"img/b.png","backgroundStyle":"repeat"},
                  {"id":"h","type":"group","x":0,"y":0,"width":10,"height":10}
                ],"edges":[]}""");
        assertEquals("#Second", doc.nodes().get(0).subpath());
        assertEquals("img/b.png", doc.nodes().get(1).background());
        assertEquals("repeat", doc.nodes().get(1).backgroundStyle());
        assertEquals("", doc.nodes().get(2).background());
        assertEquals("", doc.nodes().get(0).background());
        assertEquals("", doc.nodes().get(2).subpath());
    }
    @Test
    void aFileCardsSubpathAndAGroupsBackgroundAreSetAndClearedKeepingTheRest() {
        CanvasModel.Document doc = CanvasModel.Document.parse("""
                {"nodes":[
                  {"id":"f","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Plan.md","x-mine":1},
                  {"id":"g","type":"group","x":0,"y":0,"width":10,"height":10,"label":"G"}
                ],"edges":[]}""");
        doc.setNodeSubpath("f", "#Second");
        doc.setGroupBackground("g", "img/b.png", "ratio");
        assertEquals("#Second", doc.nodes().get(0).subpath());
        assertEquals(List.of("img/b.png", "ratio", "G"), List.of(doc.nodes().get(1).background(),
                doc.nodes().get(1).backgroundStyle(), doc.nodes().get(1).label()));

        doc.setGroupBackground("g", "img/c.png", null);
        assertEquals(List.of("img/c.png", ""), List.of(doc.nodes().get(1).background(),
                doc.nodes().get(1).backgroundStyle()));

        doc.setNodeSubpath("f", "");
        doc.setGroupBackground("g", "", "repeat");
        assertFalse(doc.toJson().contains("subpath") || doc.toJson().contains("background"), doc.toJson());
        assertTrue(doc.toJson().contains("x-mine") && doc.toJson().contains("Plan.md"), doc.toJson());
    }
    @Test
    void aTextCardBecomesAFileCardKeepingItsIdPlaceSizeColourAndConnections() {
        CanvasModel.Document doc = CanvasModel.Document.parse("""
                {"nodes":[
                  {"id":"t","type":"text","x":10,"y":20,"width":300,"height":150,"text":"# Idea","color":"2","x-mine":1},
                  {"id":"o","type":"text","x":500,"y":20,"width":100,"height":100,"text":"Other"}
                ],"edges":[{"id":"e","fromNode":"o","toNode":"t"}]}""");
        assertTrue(doc.convertToFile("t", "Ideas/Idea.md"));
        CanvasNode card = doc.nodes().get(0);
        assertEquals(List.of("t", "file", "Ideas/Idea.md", "", "2"),
                List.of(card.id(), card.type(), card.file(), card.text(), card.color()));
        assertEquals(List.of(10.0, 20.0, 300.0, 150.0), List.of(card.x(), card.y(), card.width(), card.height()));
        assertEquals("t", doc.edges().get(0).toNode());
        assertTrue(doc.toJson().contains("x-mine") && !doc.toJson().contains("# Idea"), doc.toJson());

        assertFalse(doc.convertToFile("t", "Other.md"), "a file card is not converted");
        assertFalse(doc.convertToFile("nobody", "Other.md"));
        assertEquals("Ideas/Idea.md", doc.nodes().get(0).file());
    }

    @Test
    void aCanvasLinksToTheNotesOfItsCardsAndTheFilesOfItsCardsAndGroupBackgrounds() {
        String json = """
                {"nodes":[
                  {"id":"n","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Plans/Plan.md","subpath":"#Second"},
                  {"id":"p","type":"file","x":0,"y":0,"width":10,"height":10,"file":"doc.pdf"},
                  {"id":"o","type":"file","x":0,"y":0,"width":10,"height":10,"file":"Other.canvas"},
                  {"id":"t","type":"text","x":0,"y":0,"width":10,"height":10,
                   "text":"See [[Idea]] and [[Folder/Note#H|this]], ![[photo.png]] and `[[not a link]]`"},
                  {"id":"g","type":"group","x":0,"y":0,"width":10,"height":10,"background":"img/back.jpg"},
                  {"id":"l","type":"link","x":0,"y":0,"width":10,"height":10,"url":"https://example.com"},
                  {"id":"e","type":"file","x":0,"y":0,"width":10,"height":10,"file":""}
                ],"edges":[]}""";

        CanvasModel.Links links = CanvasModel.linksOf(json);

        assertEquals(List.of("Plans/Plan.md#Second", "Idea", "Folder/Note"), links.notes());
        assertEquals(List.of("doc.pdf", "Other.canvas", "photo.png", "img/back.jpg"), links.files());
    }

    @Test
    void aCanvasThatIsEmptyOrNotACanvasLinksToNothing() {
        for (String json : new String[] {null, "", "not json", "[]", "{\"nodes\":[]}"}) {
            CanvasModel.Links links = CanvasModel.linksOf(json);
            assertEquals(List.of(), links.notes(), String.valueOf(json));
            assertEquals(List.of(), links.files(), String.valueOf(json));
        }
    }

    /** a, b, c, d in this order (each with a field of its own), and an edge a -> d. */
    private static final String STACK = """
            {"nodes":[
              {"id":"a","type":"text","x":0,"y":0,"width":10,"height":10,"text":"A","color":"1"},
              {"id":"b","type":"text","x":0,"y":0,"width":10,"height":10,"text":"B"},
              {"id":"c","type":"group","x":0,"y":0,"width":10,"height":10,"label":"C","extra":{"k":1}},
              {"id":"d","type":"file","x":0,"y":0,"width":10,"height":10,"file":"D.md"}
            ],"edges":[{"id":"ad","fromNode":"a","toNode":"d"}]}""";

    private static List<String> order(CanvasModel.Document doc) {
        return doc.nodes().stream().map(CanvasNode::id).toList();
    }

    @Test
    void bringingCardsToTheFrontPutsThemLastInTheFileInTheirOrder() {
        CanvasModel.Document doc = CanvasModel.Document.parse(STACK);
        String before = doc.toJson();

        boolean moved = doc.bringToFront(List.of("c", "a"));

        assertEquals(List.of(true, List.of("b", "d", "a", "c")), List.of(moved, order(doc)));
        // Each card moves whole, with every field, and the edges stay as they were.
        assertEquals(CanvasModel.Document.parse(before).toJson().length(), doc.toJson().length());
        assertTrue(doc.toJson().replaceAll("\\s", "").contains("\"label\":\"C\",\"extra\":{\"k\":1}"),
                doc.toJson());
        assertEquals(List.of("ad"), doc.edges().stream().map(CanvasModel.CanvasEdge::id).toList());
    }

    @Test
    void sendingCardsToTheBackPutsThemFirstInTheFileInTheirOrder() {
        CanvasModel.Document doc = CanvasModel.Document.parse(STACK);

        boolean moved = doc.sendToBack(List.of("d", "b"));

        assertEquals(List.of(true, List.of("b", "d", "a", "c")), List.of(moved, order(doc)));
    }

    @Test
    void cardsAlreadyThereOrUnknownChangeNothing() {
        CanvasModel.Document doc = CanvasModel.Document.parse(STACK);
        String before = doc.toJson();

        List<Boolean> moved = List.of(doc.bringToFront(List.of("d")), doc.sendToBack(List.of("a")),
                doc.bringToFront(List.of("c", "d")), doc.sendToBack(List.of("a", "b")),
                doc.bringToFront(List.of("zz")), doc.sendToBack(List.of()));

        assertEquals(List.of(false, false, false, false, false, false), moved);
        assertEquals(before, doc.toJson());
    }
}
