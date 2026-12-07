package com.example.jylos.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.example.jylos.util.CanvasGeometry.Rect;
import com.example.jylos.util.CanvasMiniature.Layout;

/** The read-only picture of a canvas: where its cards, groups and connections go, and its SVG. */
class CanvasMiniatureTest {

    private static final String DOC = """
            {"nodes":[
              {"id":"g","type":"group","x":-50,"y":-50,"width":700,"height":400,"label":"Plan","color":"4"},
              {"id":"t","type":"text","x":0,"y":0,"width":200,"height":100,"text":"\\n## Idea <b>\\nMore text"},
              {"id":"f","type":"file","x":400,"y":0,"width":200,"height":100,"file":"Folder/Plan.md","subpath":"#Goals"},
              {"id":"l","type":"link","x":0,"y":200,"width":200,"height":100,"url":"https://example.org"},
              {"id":"i","type":"file","x":400,"y":200,"width":200,"height":100,"file":"pic.png","color":"#336699"}
            ],"edges":[
              {"id":"e1","fromNode":"t","fromSide":"right","toNode":"f","toSide":"left"},
              {"id":"e2","fromNode":"t","toNode":"l","fromEnd":"arrow","toEnd":"arrow","color":"1"},
              {"id":"e3","fromNode":"f","toNode":"i","toEnd":"none"},
              {"id":"gone","fromNode":"t","toNode":"nobody"}
            ]}""";

    @Test
    void itCoversEveryCardAndKeepsGroupsApartFromTheCards() {
        Layout layout = CanvasMiniature.layout(CanvasModel.parse(DOC));
        assertEquals(new Rect(-50, -50, 700, 400), layout.bounds());
        assertEquals(List.of("g"), layout.groups().stream().map(CanvasMiniature.Card::id).toList());
        assertEquals(List.of("t", "f", "l", "i"), layout.cards().stream().map(CanvasMiniature.Card::id).toList());
    }

    @Test
    void eachCardIsTitledByWhatItShows() {
        Layout layout = CanvasMiniature.layout(CanvasModel.parse(DOC));
        assertEquals(List.of("Plan", "Idea <b>", "Plan › Goals", "https://example.org", "pic.png"),
                Stream.concat(layout.groups().stream(), layout.cards().stream())
                        .map(CanvasMiniature.Card::title).toList());
        assertEquals(List.of("#08b94e", "", "", "", "#336699"),
                Stream.concat(layout.groups().stream(), layout.cards().stream())
                        .map(CanvasMiniature.Card::color).toList());
    }

    @Test
    void connectionsRunBetweenTheirCardsWithTheArrowsTheySay() {
        Layout layout = CanvasMiniature.layout(CanvasModel.parse(DOC));
        assertEquals(List.of("e1:-+", "e2:++", "e3:--"), layout.lines().stream()
                .map(l -> l.id() + ":" + (l.arrowAtStart() ? "+" : "-") + (l.arrowAtEnd() ? "+" : "-")).toList());
        CanvasMiniature.Line e1 = layout.lines().get(0);
        // From t's right side to f's left side; without sides, from centre to centre.
        assertEquals(new CanvasGeometry.Point(200, 50), e1.curve().start());
        assertEquals(new CanvasGeometry.Point(400, 50), e1.curve().end());
        CanvasMiniature.Line e2 = layout.lines().get(1);
        assertEquals(new CanvasGeometry.Point(100, 50), e2.curve().start());
        assertEquals(new CanvasGeometry.Point(100, 250), e2.curve().end());
        assertEquals("#e93147", e2.color());
    }

    @Test
    void theSvgDrawsEachCardGroupConnectionAndArrowAndEscapesTheText() {
        String svg = CanvasMiniature.toSvg(CanvasModel.parse(DOC));
        assertTrue(svg.startsWith("<svg") && svg.endsWith("</svg>"), svg);
        assertTrue(svg.contains("viewBox=\"-70 -70 740 440\""), svg);
        assertEquals(4, count(svg, "class=\"canvas-mini-card\""), svg);
        assertEquals(1, count(svg, "class=\"canvas-mini-group\""), svg);
        assertEquals(3, count(svg, "class=\"canvas-mini-edge\""), svg);
        assertEquals(3, count(svg, "class=\"canvas-mini-arrow\""), svg);
        assertTrue(svg.contains("Idea &lt;b&gt;") && !svg.contains("<b>"), svg);
        assertTrue(svg.contains("Plan › Goals") && svg.contains("https://example.org"), svg);
        assertTrue(svg.contains("#e93147") && svg.contains("#336699"), svg);
    }

    @Test
    void anEmptyCanvasHasNoPicture() {
        assertEquals("", CanvasMiniature.toSvg(CanvasModel.parse("{\"nodes\":[],\"edges\":[]}")));
        assertEquals("", CanvasMiniature.toSvg(CanvasModel.parse("not json")));
        assertFalse(CanvasMiniature.layout(CanvasModel.parse("")).hasCards());
    }

    private static int count(String text, String part) {
        Matcher m = Pattern.compile(Pattern.quote(part)).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }
}
