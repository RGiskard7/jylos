package com.example.jylos.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.example.jylos.util.CanvasGeometry.Curve;
import com.example.jylos.util.CanvasGeometry.Point;
import com.example.jylos.util.CanvasGeometry.Rect;
import com.example.jylos.util.CanvasModel.CanvasDoc;
import com.example.jylos.util.CanvasModel.CanvasEdge;
import com.example.jylos.util.CanvasModel.CanvasNode;

/**
 * A read-only picture of a canvas: where its groups, cards and connections go, and the same
 * picture as SVG. It shows a canvas inside another one and inside a note.
 */
public final class CanvasMiniature {

    /** Room around the cards, in canvas units. */
    private static final double PADDING = 20;
    /** The paper of a card in a light page and in a dark one. */
    private static final String LIGHT_PAPER = "#ffffff";
    private static final String DARK_PAPER = "#26272d";
    /** Font size of a card's title, in canvas units. */
    private static final double TITLE_SIZE = 16;

    private CanvasMiniature() {
    }

    /**
     * A card or a group as the picture shows it.
     *
     * @param id its id in the canvas
     * @param type its type: {@code text}, {@code file}, {@code link} or {@code group}
     * @param rect where it is, in canvas units
     * @param title the line it is shown with
     * @param color its colour as {@code #rrggbb}, or empty
     */
    public record Card(String id, String type, Rect rect, String title, String color) {
    }

    /**
     * A connection as the picture shows it.
     *
     * @param id its id in the canvas
     * @param curve its curve between the two cards
     * @param arrowAtStart whether it has an arrow where it leaves
     * @param arrowAtEnd whether it has an arrow where it arrives
     * @param color its colour as {@code #rrggbb}, or empty
     */
    public record Line(String id, Curve curve, boolean arrowAtStart, boolean arrowAtEnd, String color) {

        /** The arrowheads to draw, each as its three corners (tip first). */
        public List<List<Point>> arrows() {
            List<List<Point>> out = new ArrayList<>();
            if (arrowAtStart) {
                List<Point> head = CanvasGeometry.arrowHead(curve.start(), curve.startDirection());
                if (!head.isEmpty()) {
                    out.add(head);
                }
            }
            if (arrowAtEnd) {
                List<Point> head = CanvasGeometry.arrowHead(curve.end(), curve.endDirection());
                if (!head.isEmpty()) {
                    out.add(head);
                }
            }
            return out;
        }
    }

    /**
     * The whole picture.
     *
     * @param bounds the area every card and group takes, in canvas units
     * @param groups the groups, drawn first
     * @param cards the other cards
     * @param lines the connections whose two cards are there
     */
    public record Layout(Rect bounds, List<Card> groups, List<Card> cards, List<Line> lines) {

        /** Whether there is anything to draw. */
        public boolean hasCards() {
            return !groups.isEmpty() || !cards.isEmpty();
        }
    }

    /** Where everything of {@code doc} goes. */
    public static Layout layout(CanvasDoc doc) {
        List<Card> groups = new ArrayList<>();
        List<Card> cards = new ArrayList<>();
        Map<String, Rect> rects = new HashMap<>();
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (CanvasNode node : doc.nodes()) {
            Rect rect = new Rect(node.x(), node.y(), node.width() > 0 ? node.width() : 200,
                    node.height() > 0 ? node.height() : 100);
            rects.put(node.id(), rect);
            minX = Math.min(minX, rect.x());
            minY = Math.min(minY, rect.y());
            maxX = Math.max(maxX, rect.x() + rect.width());
            maxY = Math.max(maxY, rect.y() + rect.height());
            Card card = new Card(node.id(), node.type(), rect, title(node), colorOf(node.color()));
            ("group".equals(node.type()) ? groups : cards).add(card);
        }
        List<Line> lines = new ArrayList<>();
        for (CanvasEdge edge : doc.edges()) {
            Rect from = rects.get(edge.fromNode());
            Rect to = rects.get(edge.toNode());
            if (from == null || to == null) {
                continue;
            }
            Curve curve = CanvasGeometry.edgeCurve(anchor(from, edge.fromSide()), side(edge.fromSide()),
                    anchor(to, edge.toSide()), side(edge.toSide()));
            lines.add(new Line(edge.id(), curve, edge.arrowAtStart(), edge.arrowAtEnd(), colorOf(edge.color())));
        }
        Rect bounds = rects.isEmpty() ? new Rect(0, 0, 0, 0) : new Rect(minX, minY, maxX - minX, maxY - minY);
        return new Layout(bounds, groups, cards, lines);
    }

    /** The picture of {@code doc} as SVG for a light page, or an empty string when it has no cards. */
    public static String toSvg(CanvasDoc doc) {
        return toSvg(doc, false);
    }

    /**
     * The picture of {@code doc} as SVG, or an empty string when it has no cards.
     *
     * @param dark whether the page it goes in is dark, for the paper of its cards
     */
    public static String toSvg(CanvasDoc doc, boolean dark) {
        Layout layout = layout(doc);
        if (!layout.hasCards()) {
            return "";
        }
        Map<String, CanvasNode> nodes = new HashMap<>();
        for (CanvasNode node : doc.nodes()) {
            nodes.put(node.id(), node);
        }
        Rect b = layout.bounds();
        StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"canvas-mini\" viewBox=\"")
                .append(num(b.x() - PADDING)).append(' ').append(num(b.y() - PADDING)).append(' ')
                .append(num(b.width() + 2 * PADDING)).append(' ').append(num(b.height() + 2 * PADDING))
                .append("\" preserveAspectRatio=\"xMidYMid meet\" font-family=\"sans-serif\">");
        for (Card group : layout.groups()) {
            Rect r = group.rect();
            CanvasNode node = nodes.get(group.id());
            if (node != null && !node.background().isBlank()) {
                svg.append(background(r, node.background(), node.backgroundStyle()));
            }
            String stroke = group.color().isEmpty() ? "currentColor" : group.color();
            svg.append("<rect class=\"canvas-mini-group\"").append(box(r))
                    .append(" rx=\"12\" fill=\"").append(stroke).append("\" fill-opacity=\"0.06\" stroke=\"")
                    .append(stroke).append("\" stroke-opacity=\"0.5\" stroke-width=\"2\"/>");
            if (!group.title().isEmpty()) {
                svg.append("<text class=\"canvas-mini-group-label\" x=\"").append(num(r.x() + 4))
                        .append("\" y=\"").append(num(r.y() - 6)).append("\" font-size=\"").append(num(TITLE_SIZE))
                        .append("\" fill=\"currentColor\">").append(escape(fit(group.title(), r.width())))
                        .append("</text>");
            }
        }
        for (Line line : layout.lines()) {
            Curve c = line.curve();
            String stroke = line.color().isEmpty() ? "currentColor" : line.color();
            svg.append("<path class=\"canvas-mini-edge\" d=\"M").append(point(c.start())).append(" C")
                    .append(point(c.control1())).append(' ').append(point(c.control2())).append(' ')
                    .append(point(c.end())).append("\" fill=\"none\" stroke=\"").append(stroke)
                    .append("\" stroke-opacity=\"0.7\" stroke-width=\"2\"/>");
            for (List<Point> head : line.arrows()) {
                svg.append("<polygon class=\"canvas-mini-arrow\" points=\"");
                for (int i = 0; i < head.size(); i++) {
                    svg.append(i > 0 ? " " : "").append(point(head.get(i)));
                }
                svg.append("\" fill=\"").append(stroke).append("\"/>");
            }
        }
        String paper = dark ? DARK_PAPER : LIGHT_PAPER;
        for (Card card : layout.cards()) {
            Rect r = card.rect();
            String stroke = card.color().isEmpty() ? "currentColor" : card.color();
            // Solid, as on the canvas: its text reads over a group's picture.
            svg.append("<rect class=\"canvas-mini-card-base\"").append(box(r)).append(" rx=\"8\" fill=\"")
                    .append(paper).append("\"/>");
            svg.append("<rect class=\"canvas-mini-card\"").append(box(r))
                    .append(" rx=\"8\" fill=\"").append(card.color().isEmpty() ? "currentColor" : card.color())
                    .append("\" fill-opacity=\"0.08\" stroke=\"").append(stroke)
                    .append("\" stroke-opacity=\"0.45\" stroke-width=\"2\"/>");
            if (!card.title().isEmpty()) {
                svg.append("<text class=\"canvas-mini-title\" x=\"").append(num(r.x() + 12)).append("\" y=\"")
                        .append(num(r.y() + 12 + TITLE_SIZE)).append("\" font-size=\"").append(num(TITLE_SIZE))
                        .append("\" fill=\"currentColor\">").append(escape(fit(card.title(), r.width() - 24)))
                        .append("</text>");
            }
        }
        return svg.append("</svg>").toString();
    }

    /**
     * A group's background image, behind it: {@code cover} (the default) fills the group and
     * crops, {@code ratio} fits it whole, {@code repeat} tiles it at its own size. It names the
     * image by its path in the vault ({@code data-canvas-background}); the page that shows the
     * picture reads the image and puts it in.
     */
    private static String background(Rect r, String path, String style) {
        String fill = switch (style == null ? "" : style) {
            case "ratio" -> "background-position:center;background-repeat:no-repeat;background-size:contain";
            case "repeat" -> "background-position:0 0;background-repeat:repeat;background-size:auto";
            default -> "background-position:center;background-repeat:no-repeat;background-size:cover";
        };
        return "<foreignObject class=\"canvas-mini-background\"" + box(r) + ">"
                + "<div xmlns=\"http://www.w3.org/1999/xhtml\" data-canvas-background=\"" + escape(path)
                + "\" style=\"width:100%;height:100%;border-radius:12px;" + fill + "\"></div></foreignObject>";
    }

    /**
     * The colour a canvas colour token stands for: {@code "1"}–{@code "6"} are the preset
     * colours, {@code #rrggbb} is itself; anything else is no colour (empty).
     */
    public static String colorOf(String token) {
        if (token == null || token.isBlank()) {
            return "";
        }
        return switch (token) {
            case "1" -> "#e93147";
            case "2" -> "#ec7500";
            case "3" -> "#e0ac00";
            case "4" -> "#08b94e";
            case "5" -> "#00bfbc";
            case "6" -> "#7852ee";
            default -> token.startsWith("#") ? token : "";
        };
    }

    /** The line a card is shown with: a text's first line, a file's name, a link's address, a group's label. */
    private static String title(CanvasNode node) {
        return switch (node.type()) {
            case "group" -> node.label();
            case "file" -> {
                String file = node.file();
                String name = file.substring(file.lastIndexOf('/') + 1);
                if (name.toLowerCase(Locale.ROOT).endsWith(".md")) {
                    name = name.substring(0, name.length() - 3);
                }
                String subpath = node.subpath().startsWith("#") ? node.subpath().substring(1) : node.subpath();
                yield subpath.isBlank() ? name : name + " › " + subpath;
            }
            case "link" -> node.url();
            default -> {
                for (String line : node.text().split("\n")) {
                    String shown = line.strip().replaceFirst("^#{1,6}\\s+", "").strip();
                    if (!shown.isEmpty()) {
                        yield shown;
                    }
                }
                yield "";
            }
        };
    }

    private static Point anchor(Rect r, String side) {
        return switch (side == null ? "" : side) {
            case "top" -> new Point(r.x() + r.width() / 2, r.y());
            case "bottom" -> new Point(r.x() + r.width() / 2, r.y() + r.height());
            case "left" -> new Point(r.x(), r.y() + r.height() / 2);
            case "right" -> new Point(r.x() + r.width(), r.y() + r.height() / 2);
            default -> new Point(r.x() + r.width() / 2, r.y() + r.height() / 2);
        };
    }

    /** A side as the curve takes it: null when there is none, so that end does not bend. */
    private static String side(String side) {
        return side == null || side.isBlank() ? null : side;
    }

    /** {@code text} cut with an ellipsis to about what fits in {@code width} canvas units. */
    private static String fit(String text, double width) {
        int max = Math.max(4, (int) (width / (TITLE_SIZE * 0.55)));
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    private static String box(Rect r) {
        return " x=\"" + num(r.x()) + "\" y=\"" + num(r.y()) + "\" width=\"" + num(r.width())
                + "\" height=\"" + num(r.height()) + "\"";
    }

    private static String point(Point p) {
        return num(p.x()) + "," + num(p.y());
    }

    private static String num(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
