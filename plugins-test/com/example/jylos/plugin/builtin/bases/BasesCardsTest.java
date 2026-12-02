package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The cards view: a grid of cards, one a file, with a cover from a property (an image of the
 * vault, a web address or a colour), the card's width and the cover's shape and fit as the base
 * sets them, and the view's properties under each card's name.
 */
public final class BasesCardsTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    private static void checkEquals(String name, Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            passed++;
        } else {
            failures.add(name + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static Map<String, Object> props(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], BasesValues.fromProperty(keyValues[i + 1]));
        }
        return map;
    }

    private static BasesFile file(String path, Map<String, Object> properties) {
        return new BasesFile(path, path, properties, List.of("libro"), List.of(), null, null, 10);
    }

    private static final List<BasesFile> FILES = List.of(
            file("Libros/Dune.md", props("autor", "Herbert", "portada", "[[dune.png]]", "estado", "leído")),
            file("Libros/Hobbit.md", props("autor", "Tolkien <J.R.R.>", "portada", "https://example.com/h.jpg",
                    "estado", "leyendo")),
            file("Libros/Fundación.md", props("autor", "Asimov", "portada", "#336699", "estado", "leído")),
            file("Libros/Sin.md", props("autor", "Nadie", "estado", "leído")),
            file("Libros/Malo.md", props("autor", "X", "portada", "javascript:alert(1)", "estado", "leído")));

    private static final BasesSource VAULT = new BasesSource() {
        @Override
        public List<BasesFile> files() {
            return FILES;
        }

        @Override
        public BasesFile resolve(BasesLink link, BasesFile from) {
            return null;
        }

        @Override
        public List<BasesFile> backlinks(BasesFile file) {
            return List.of();
        }

        @Override
        public LocalDateTime now() {
            return LocalDateTime.of(2024, 6, 1, 12, 0);
        }

        @Override
        public boolean spanish() {
            return false;
        }
    };

    /** Draws an embedded image as the app does: inlined, in a paragraph. */
    private static final BasesRenderer.Cells CELLS = markdown -> "<p><img src=\"data:image/png;base64,QQ==\" alt=\""
            + BasesRenderer.escape(markdown) + "\"></p>";

    public static void main(String[] args) {
        String cards = BasesRunner.render("""
                views:
                  - type: cards
                    name: Galería
                    order: [file.name, autor]
                    image: note.portada
                    imageFit: contain
                    imageAspectRatio: 1.5
                    cardSize: 240
                """, VAULT, null, CELLS);
        checkEquals("one card a file", 5, count(cards, "class=\"bases-card\""));
        check("a grid of cards as wide as the base says", cards.contains("class=\"bases-cards\"")
                && cards.contains("minmax(240px, 1fr)"));
        check("not shown as a table", !cards.contains("<table") && !cards.contains("bases-note"));
        check("an image of the vault, inlined as the app draws it",
                cards.contains("src=\"data:image/png;base64,QQ==\" alt=\"![[dune.png]]\""));
        check("a web address", cards.contains("<img src=\"https://example.com/h.jpg\""));
        check("a colour", cards.contains("background: #336699"));
        checkEquals("a cover for each file with one it can show", 3, count(cards, "class=\"bases-card-cover\""));
        check("never a script address", !cards.contains("javascript:"));
        check("the cover's shape", cards.contains("padding-top: 150%"));
        check("the cover's fit", cards.contains("object-fit: contain"));
        check("each card has its file's name", cards.contains(">Dune</a>") && cards.contains(">Hobbit</a>"));
        check("and its properties", cards.contains(">autor<") && cards.contains(">Herbert<"));
        check("escaped", cards.contains("Tolkien &lt;J.R.R.&gt;") && !cards.contains("<J.R.R.>"));

        String plain = BasesRunner.render("""
                views:
                  - type: cards
                    order: [file.name]
                """, VAULT, null, CELLS);
        check("by default, cards 200 wide", plain.contains("minmax(200px, 1fr)"));
        checkEquals("no cover without an image property", 0, count(plain, "class=\"bases-card-cover\""));
        String covered = BasesRunner.render("""
                views:
                  - type: cards
                    image: portada
                    imageFit: ""
                """, VAULT, null, CELLS);
        check("a fit left empty covers the card, square by default",
                covered.contains("object-fit: cover") && covered.contains("padding-top: 100%"));
        String noCells = BasesRunner.render("views:\n  - type: cards\n    image: portada\n", VAULT, null, null);
        checkEquals("without the app to draw images, only addresses and colours", 2,
                count(noCells, "class=\"bases-card-cover\""));

        String grouped = BasesRunner.render("""
                views:
                  - type: cards
                    groupBy: estado
                    order: [file.name]
                """, VAULT, null, CELLS);
        check("cards in groups", count(grouped, "bases-group-header") == 2 && count(grouped, "class=\"bases-cards\"") == 2);

        check("the styles of the cards", BasesRenderer.styles(false).contains(".bases-card {"));

        System.out.println("\n-- Bases cards --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }
}
