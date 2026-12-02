package com.example.jylos.plugin.builtin.bases;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.service.NoteService;

/**
 * The Bases index over a real vault on disk: each note's path, properties (typed), tags from
 * its properties and its text, links from its text and its properties, backlinks, and a note
 * read again after it changes.
 */
public final class BasesIndexTest {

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

    private static void write(Path vault, String path, String text) throws Exception {
        Path file = vault.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static BasesFile named(BasesIndex index, String basename) {
        for (BasesFile file : index.files()) {
            if (file.basename().equals(basename)) {
                return file;
            }
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        Path vault = Files.createTempDirectory("bases-vault-");
        write(vault, "Libros/Dune.md", """
                ---
                tags: [libro]
                paginas: 600
                autor: "[[Herbert]]"
                leido: 2024-03-01
                ---
                Un clásico #favorito que cita [[Hobbit]].
                """);
        write(vault, "Libros/Hobbit.md", """
                ---
                paginas: 300
                ---
                Sin etiquetas.
                """);
        write(vault, "Herbert.md", "Autor de [[Dune]].\n");

        NoteService notes = new NoteService(new NoteDAOFileSystem(vault.toString()),
                new FolderDAOFileSystem(vault.toString()));
        BasesIndex index = new BasesIndex(notes);

        checkEquals("every note of the vault", 3, index.files().size());
        BasesFile dune = named(index, "Dune");
        check("the note is there", dune != null);
        if (dune != null) {
            checkEquals("its path from the vault's root", "Libros/Dune.md", dune.path());
            checkEquals("its folder", "Libros", dune.folder());
            checkEquals("a number property is a number", 600.0, dune.property("paginas"));
            checkEquals("a date property is a date", LocalDateTime.of(2024, 3, 1, 0, 0), dune.property("leido"));
            check("a [[link]] property is a link",
                    dune.property("autor") instanceof BasesLink link && link.target().equals("Herbert"));
            check("tags from its properties", dune.hasTag("libro"));
            check("tags from its text", dune.hasTag("favorito"));
            check("links from its text", dune.links().stream().anyMatch(l -> l.target().equals("Hobbit")));
            check("links from its properties", dune.links().stream().anyMatch(l -> l.target().equals("Herbert")));
            check("a file has a size", dune.size() > 0);
            List<String> backlinks = index.backlinks(dune).stream().map(BasesFile::basename).toList();
            checkEquals("backlinks", List.of("Herbert"), backlinks);
            BasesFile herbert = named(index, "Herbert");
            checkEquals("a link resolves to its file", dune, index.resolve(new BasesLink("Dune", null, false), herbert));
        }
        BasesFile hobbit = named(index, "Hobbit");
        check("a note without tags has none", hobbit != null && hobbit.tags().isEmpty());

        String html = BasesRunner.render("filters: file.hasTag(\"favorito\")\nviews:\n  - type: table\n    order: [file.name, paginas]\n",
                index, null, null);
        check("a base over the vault", html.contains(">Dune</a>") && !html.contains(">Hobbit</a>") && html.contains(">600<"));

        Note herbertNote = notes.getAllNotes().stream().filter(n -> "Herbert".equals(n.getTitle())).findFirst().orElse(null);
        String withThis = BasesRunner.render("filters: file.hasLink(this.file)\n", index, index.fileFor(herbertNote), null);
        check("this is the note showing the base", withThis.contains(">Dune</a>") && !withThis.contains(">Herbert</a>"));

        // A note that changes on disk is read again once the app has seen it and the index is told.
        write(vault, "Libros/Hobbit.md", """
                ---
                paginas: 310
                ---
                Ahora #fantasia.
                """);
        notes.applyExternalChanges(List.of(vault.resolve("Libros/Hobbit.md")));
        Note hobbitNote = notes.getAllNotes().stream().filter(n -> "Hobbit".equals(n.getTitle())).findFirst().orElseThrow();
        index.invalidate(hobbitNote.getId());
        BasesFile changed = named(index, "Hobbit");
        checkEquals("a changed note is read again", 310.0, changed == null ? null : changed.property("paginas"));
        check("with its new tags", changed != null && changed.hasTag("fantasia"));

        // Editing a property from a cell: the rest of the note's file as it was written.
        String written = """
                ---
                tags: [libro]
                autor: Herbert   # el autor
                paginas: 600
                lista:
                  - a: 1
                ---
                Texto con [[Dune]].
                """;
        write(vault, "Editar.md", written);
        notes.applyExternalChanges(List.of(vault.resolve("Editar.md")));
        Note editada = notes.getNoteById("Editar.md").orElseThrow();
        checkEquals("a property is edited as the note spells it", "autor",
                BasesPlugin.textKey(editada, notes.properties(editada), "Autor"));
        checkEquals("a new property is added", "nuevo", BasesPlugin.textKey(editada, notes.properties(editada), "nuevo"));
        checkEquals("a property that is not plain text is not", null,
                BasesPlugin.textKey(editada, notes.properties(editada), "lista"));
        BasesPlugin.setProperty(notes, editada, "paginas", "610");
        // As the properties panel writes it: the other properties keep their values and the text
        // stays, but the properties block is written again (a comment in it goes, tags: [a] becomes
        // a list a line) as soon as one of them changes.
        String after = Files.readString(vault.resolve("Editar.md"), StandardCharsets.UTF_8);
        Map<String, Object> reread = notes.properties(notes.getNoteById("Editar.md").orElseThrow());
        checkEquals("the edited property reads back as a number", 610.0, BasesValues.fromProperty(reread.get("paginas")));
        checkEquals("the others keep their values", List.of("Herbert", List.of(Map.of("a", 1))),
                List.of(reread.get("autor"), reread.get("lista")));
        check("its tags stay", after.contains("libro"));
        check("and its text", after.endsWith("---\nTexto con [[Dune]].\n"));

        System.out.println("\n-- Bases index --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
