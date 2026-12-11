package com.example.jylos.plugin.builtin.bases;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import com.example.jylos.data.dao.filesystem.FolderDAOFileSystem;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.service.NoteService;

/**
 * The first base drawn does not wait for the vault to be read: the index is built in the
 * background once the vault has a base file, and a base drawn while it is being built waits for
 * that build instead of starting another one.
 */
public final class BasesIndexWarmTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    private static Path vault(boolean withBase) throws Exception {
        Path vault = Files.createTempDirectory("bases-warm-");
        Files.createDirectories(vault.resolve("Libros"));
        for (int i = 0; i < 400; i++) {
            Files.writeString(vault.resolve("Libros/Libro " + i + ".md"),
                    "---\ntags: [libro]\npaginas: " + i + "\n---\nTexto con [[Libro " + (i + 1) + "]] y #tema.\n",
                    StandardCharsets.UTF_8);
        }
        if (withBase) {
            Files.writeString(vault.resolve("Libros.base"), "views:\n  - type: table\n", StandardCharsets.UTF_8);
        }
        return vault;
    }

    private static NoteService notes(Path vault) {
        return new NoteService(new NoteDAOFileSystem(vault.toString()), new FolderDAOFileSystem(vault.toString()));
    }

    public static void main(String[] args) throws Exception {
        NoteService withBase = notes(vault(true));

        BasesIndex warmed = new BasesIndex(withBase);
        Thread warming = warmed.warm();
        check("a vault with a base file is read in the background", warming != null);
        if (warming != null) {
            warming.join(30_000);
        }
        check("and the index is ready before a base is drawn", warmed.built());
        check("with every file", warmed.built() && warmed.files().size() == 401);

        BasesIndex none = new BasesIndex(notes(vault(false)));
        check("a vault without base files is not read for nothing", none.warm() == null && !none.built());

        // Two draws at once (the background build and a base opened meanwhile) build it once.
        boolean once = true;
        for (int round = 0; round < 5; round++) {
            BasesIndex index = new BasesIndex(withBase);
            CountDownLatch start = new CountDownLatch(1);
            AtomicReference<List<BasesFile>> first = new AtomicReference<>();
            AtomicReference<List<BasesFile>> second = new AtomicReference<>();
            Thread a = new Thread(() -> {
                await(start);
                first.set(index.files());
            });
            Thread b = new Thread(() -> {
                await(start);
                second.set(index.files());
            });
            a.start();
            b.start();
            start.countDown();
            a.join(30_000);
            b.join(30_000);
            once &= first.get() != null && first.get() == second.get();
        }
        check("a base drawn while the index is built waits for that build", once);

        System.out.println("\n-- Bases index warm-up --");
        System.out.println("  passed: " + passed + ", failed: " + failures.size());
        failures.forEach(f -> System.out.println("  FAIL  " + f));
        if (!failures.isEmpty()) {
            System.exit(1);
        }
        System.exit(0);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
