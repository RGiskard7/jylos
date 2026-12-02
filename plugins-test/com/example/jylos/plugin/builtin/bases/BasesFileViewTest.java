package com.example.jylos.plugin.builtin.bases;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.jylos.data.models.Note;
import com.example.jylos.plugin.FileViewRequest;

/**
 * A base in its own file ({@code .base}): drawn in its tab and where a note embeds it, one
 * view when the embed names it ({@code ![[Libros.base#Por leer]]}), the view last chosen in its
 * tab, and its table copied as text separated by tabs.
 */
public final class BasesFileViewTest {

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

    private static final BasesFile DUNE = new BasesFile("Libros/Dune.md", "Libros/Dune.md",
            props("autor", "Frank\tHerbert", "paginas", 600, "estado", "leído"), List.of("libro"), List.of(),
            null, null, 10);
    private static final BasesFile HOBBIT = new BasesFile("Libros/Hobbit.md", "Libros/Hobbit.md",
            props("autor", "Tolkien\nJ.R.R.", "paginas", 300, "estado", "leyendo"), List.of("libro"), List.of(),
            null, null, 10);
    private static final BasesFile LECTURAS = new BasesFile("Lecturas.md", "Lecturas.md", props(), List.of(),
            List.of(new BasesLink("Dune", null, false)), null, null, 10);
    private static final BasesFile BASE = new BasesFile("Libros.base", "Libros.base", props(), List.of(),
            List.of(), null, null, 10);
    private static final List<BasesFile> FILES = List.of(DUNE, HOBBIT, LECTURAS, BASE);

    private static final BasesSource VAULT = new BasesSource() {
        @Override
        public List<BasesFile> files() {
            return FILES;
        }

        @Override
        public BasesFile resolve(BasesLink link, BasesFile from) {
            for (BasesFile file : FILES) {
                if (file.isNamed(link.target())) {
                    return file;
                }
            }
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

    private static final String YAML = """
            filters: file.hasTag("libro")
            views:
              - type: table
                name: Todos
                order: [file.name, autor, paginas]
              - type: table
                name: Por leer
                filters: 'estado != "leído"'
                order: [file.name, estado]
              - type: list
                name: Leídos
                filters: 'estado == "leído"'
            """;

    private static Note note(String id) {
        Note note = new Note(id, "");
        note.setId(id);
        return note;
    }

    private static BasesFile fileOf(Note note) {
        if (note == null) {
            return null;
        }
        for (BasesFile file : FILES) {
            if (file.id().equals(note.getId())) {
                return file;
            }
        }
        return null;
    }

    public static void main(String[] args) {
        // One view, named as the embed names it.
        String one = BasesRunner.render(YAML, VAULT, null, null, BasesRunner.Show.view("por leer"));
        check("the named view is drawn", one.contains(">Hobbit</a>") && !one.contains(">Dune</a>"));
        check("without the others' tabs", !one.contains("class=\"bases-tab ") && !one.contains("type=\"radio\""));
        check("with its name", one.contains(">Por leer<"));
        String none = BasesRunner.render(YAML, VAULT, null, null, BasesRunner.Show.view("Archivados"));
        check("a view that is not there says so", none.contains("bases-error") && none.contains("Archivados"));

        // Every view, the chosen one shown first.
        String all = BasesRunner.render(YAML, VAULT, null, null, BasesRunner.Show.ALL);
        checkEquals("every view by default, the first one chosen", 1, count(all, " checked"));
        check("the first is the one checked", all.contains("bases-pick-0\" name=") && checked(all, 0));
        String third = BasesRunner.render(YAML, VAULT, null, null, new BasesRunner.Show(null, 2, null));
        check("the view chosen is the one checked", checked(third, 2) && !checked(third, 0));
        String beyond = BasesRunner.render(YAML, VAULT, null, null, new BasesRunner.Show(null, 7, null));
        check("a choice past the last view is the first", checked(beyond, 0));
        String told = BasesRunner.render(YAML, VAULT, null, null,
                new BasesRunner.Show(null, 0, i -> "jylos://plugin/bases/view?index=" + i));
        check("each tab tells the plugin it was chosen",
                told.contains("data-jylos-action=\"jylos://plugin/bases/view?index=1\"")
                        && told.contains("data-jylos-action=\"jylos://plugin/bases/view?index=2\""));
        check("a block's tabs tell nothing", !all.contains("data-jylos-action"));

        // The file's view, in its tab and embedded.
        BasesSelection chosen = new BasesSelection();
        BasesFileView view = new BasesFileView(VAULT, BasesFileViewTest::fileOf, (source, dark) -> null, chosen,
                (file, index) -> "jylos://plugin/bases/view?file=" + file + "&index=" + index);
        String tab = view.render(new FileViewRequest("Libros.base", YAML, null, note("Libros.base"), true));
        check("in its tab: its styles, dark", tab.contains("<style>") && tab.contains("#1d1e23"));
        check("in its tab: every view", tab.contains(">Todos<") && tab.contains(">Leídos<"));
        check("in its tab: its tabs tell the plugin",
                tab.contains("data-jylos-action=\"jylos://plugin/bases/view?file=Libros.base&amp;index=1\""));
        chosen.choose("Libros.base", 1);
        String again = view.render(new FileViewRequest("Libros.base", YAML, null, note("Libros.base"), false));
        check("in its tab: the view last chosen", checked(again, 1) && !checked(again, 0));
        String embedded = view.render(new FileViewRequest("Libros.base", YAML, null, note("Lecturas.md"), false));
        check("embedded: the first view, as written", checked(embedded, 0));
        check("embedded: its tabs tell nothing", !embedded.contains("data-jylos-action"));
        String embeddedView = view.render(new FileViewRequest("Libros.base", YAML, "Leídos", note("Lecturas.md"), false));
        check("embedded with #view: that view", embeddedView.contains(">Dune</a>") && !embeddedView.contains(">Hobbit</a>"));
        String thisBase = view.render(new FileViewRequest("Libros.base",
                "filters: this.file.hasLink(file)\nviews:\n  - type: table\n", null, note("Lecturas.md"), false));
        check("embedded: this is the note embedding it", thisBase.contains(">Dune</a>"));
        String broken = view.render(new FileViewRequest("Libros.base", "views: [", null, note("Libros.base"), false));
        check("a base that does not read is an error box", broken.contains("bases-error"));

        // Its bar and its edit marks: in its own tab only.
        BasesRenderer.Actions acts = new BasesRenderer.Actions() {
            @Override
            public String tool(String tool, int index) {
                return "tool:" + tool + ":" + index;
            }

            @Override
            public String edit(BasesFile file, String property) {
                return "edit:" + file.path() + ":" + property;
            }
        };
        BasesFileView editable = new BasesFileView(VAULT, BasesFileViewTest::fileOf, (source, dark) -> null,
                new BasesSelection(), (file, index) -> "tab", file -> acts);
        String own = editable.render(new FileViewRequest("Libros.base", YAML, null, note("Libros.base"), false));
        check("in its tab: a bar for each view and edit marks", own.contains("tool:sort:2")
                && own.contains("edit:Libros/Dune.md:autor"));
        String inNote = editable.render(new FileViewRequest("Libros.base", YAML, null, note("Lecturas.md"), false));
        check("embedded: no bar, no edit marks", !inNote.contains("\"tool:") && !inNote.contains("\"edit:"));

        // Its table as text, tabs between the cells.
        String tsv = BasesTable.tsv(YAML, VAULT, null, 0);
        checkEquals("the table as text", "file name\tautor\tpaginas\nDune\tFrank Herbert\t600\nHobbit\tTolkien J.R.R.\t300\n",
                tsv);
        checkEquals("of the view chosen", "file name\testado\nHobbit\tleyendo\n", BasesTable.tsv(YAML, VAULT, null, 1));
        checkEquals("the views' names", List.of("Todos", "Por leer", "Leídos"), BasesTable.viewNames(YAML));
        checkEquals("a base that does not read has none", List.of(), BasesTable.viewNames("views: ["));

        // A new base: in the open note's folder, with a view to start from.
        Note inFolder = BasesPlugin.newBase(note("Libros/Lecturas.md"), "Base sin título");
        checkEquals("a new base is a .base", "Base sin título.base", inFolder.getTitle());
        checkEquals("in the open note's folder", "Libros/", inFolder.getId());
        check("with a view to start from", inFolder.getContent().contains("views:")
                && !inFolder.getContent().contains("```") && !BasesTable.viewNames(inFolder.getContent()).isEmpty());
        checkEquals("at the root without a folder", null, BasesPlugin.newBase(note("Lecturas.md"), "B").getId());
        checkEquals("at the root without a note open", null, BasesPlugin.newBase(null, "B").getId());
        check("the open file is a base", BasesPlugin.isBase(note("Libros/Libros.BASE"))
                && !BasesPlugin.isBase(note("Lecturas.md")) && !BasesPlugin.isBase(null));

        System.out.println("\n-- Bases files --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static boolean checked(String html, int index) {
        int at = html.indexOf("bases-pick-" + index + "\"");
        if (at < 0) {
            return false;
        }
        int end = html.indexOf('>', at);
        return html.substring(at, end).contains(" checked");
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }
}
