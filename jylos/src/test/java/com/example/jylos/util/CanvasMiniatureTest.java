package com.example.jylos.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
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

    /**
     * A group's background image goes behind it, filling it as its {@code backgroundStyle}
     * says: {@code cover} (also when it says nothing) fills it and crops, {@code ratio} fits
     * it whole, {@code repeat} tiles it at its own size. The page puts the image in later.
     */
    @Test
    void aGroupWithABackgroundHasItsImageBehindItFillingItAsItSays() {
        String svg = CanvasMiniature.toSvg(CanvasModel.parse("""
                {"nodes":[
                  {"id":"a","type":"group","x":0,"y":0,"width":300,"height":200,"background":"Imgs/a b.png"},
                  {"id":"b","type":"group","x":400,"y":0,"width":300,"height":200,"background":"b.jpg","backgroundStyle":"ratio"},
                  {"id":"c","type":"group","x":0,"y":300,"width":300,"height":200,"background":"c.png","backgroundStyle":"repeat"},
                  {"id":"d","type":"group","x":400,"y":300,"width":300,"height":200,"background":"d.png","backgroundStyle":"cover"},
                  {"id":"e","type":"group","x":800,"y":0,"width":100,"height":100,"label":"plain"},
                  {"id":"t","type":"text","x":20,"y":20,"width":100,"height":50,"text":"in a"}
                ],"edges":[]}"""));
        Document page = Jsoup.parseBodyFragment(svg);

        List<String> backgrounds = page.select("foreignObject.canvas-mini-background").stream()
                .map(box -> {
                    Element image = box.selectFirst("[data-canvas-background]");
                    String style = image == null ? "" : image.attr("style");
                    return box.attr("x") + "," + box.attr("y") + " " + box.attr("width") + "x" + box.attr("height")
                            + " " + (image == null ? "-" : image.attr("data-canvas-background"))
                            + " " + property(style, "background-size") + " " + property(style, "background-repeat");
                })
                .toList();

        assertEquals(List.of("0,0 300x200 Imgs/a b.png cover no-repeat",
                "400,0 300x200 b.jpg contain no-repeat",
                "0,300 300x200 c.png auto repeat",
                "400,300 300x200 d.png cover no-repeat"), backgrounds);
        // Behind its group's frame and before every card, so the cards stay on top.
        assertTrue(svg.indexOf("canvas-mini-background") < svg.indexOf("canvas-mini-group"), svg);
        assertTrue(svg.lastIndexOf("canvas-mini-background") < svg.indexOf("canvas-mini-card"), svg);
    }

    /**
     * The cards are solid, as on the canvas, so their text reads over a group's picture: under
     * each one goes a box of the page's paper, light or dark as the page is.
     */
    @Test
    void eachCardIsSolidInThePagesOwnPaper() {
        for (boolean dark : new boolean[] {false, true}) {
            String svg = CanvasMiniature.toSvg(CanvasModel.parse(DOC), dark);
            Document page = Jsoup.parseBodyFragment(svg);

            List<String> bases = page.select("rect.canvas-mini-card-base").stream()
                    .map(r -> r.attr("x") + "," + r.attr("y") + " " + r.attr("fill") + " "
                            + (r.hasAttr("fill-opacity") ? r.attr("fill-opacity") : "1"))
                    .toList();
            String paper = dark ? "#26272d" : "#ffffff";
            assertEquals(List.of("0,0 " + paper + " 1", "400,0 " + paper + " 1", "0,200 " + paper + " 1",
                    "400,200 " + paper + " 1"), bases, "dark=" + dark);
            // Each base right under its card's frame.
            List<Element> rects = page.select("rect.canvas-mini-card-base, rect.canvas-mini-card");
            for (int i = 0; i < rects.size(); i += 2) {
                assertEquals("canvas-mini-card-base", rects.get(i).className(), svg);
                assertEquals("canvas-mini-card", rects.get(i + 1).className(), svg);
                assertEquals(rects.get(i).attr("x") + rects.get(i).attr("y"),
                        rects.get(i + 1).attr("x") + rects.get(i + 1).attr("y"), svg);
            }
        }
        assertEquals(CanvasMiniature.toSvg(CanvasModel.parse(DOC), false), CanvasMiniature.toSvg(CanvasModel.parse(DOC)));
    }

    @Test
    void aBackgroundPathCannotBreakOutOfThePicture() {
        String svg = CanvasMiniature.toSvg(CanvasModel.parse("""
                {"nodes":[{"id":"a","type":"group","x":0,"y":0,"width":300,"height":200,
                  "background":"x\\"><script>alert(1)</script>.png"}],"edges":[]}"""));

        assertFalse(svg.contains("<script>"), svg);
        assertEquals("x\"><script>alert(1)</script>.png",
                Jsoup.parseBodyFragment(svg).selectFirst("[data-canvas-background]").attr("data-canvas-background"));
    }

    private static String property(String style, String name) {
        Matcher m = Pattern.compile("(?:^|;)\\s*" + Pattern.quote(name) + "\\s*:\\s*([^;]+)").matcher(style);
        return m.find() ? m.group(1).strip() : "?";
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
