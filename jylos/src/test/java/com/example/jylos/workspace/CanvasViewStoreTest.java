package com.example.jylos.workspace;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.workspace.CanvasViewStore.View;

/** Where each canvas was being looked at, kept in the app's data between runs. */
class CanvasViewStoreTest {

    @TempDir
    Path dir;

    private Path file() {
        return dir.resolve("canvas-views.json");
    }

    private Path vault(String path) {
        return dir.resolve("vault").resolve(path);
    }

    @Test
    void theViewOfEachCanvasIsThereAgainAfterARestart() {
        CanvasViewStore store = new CanvasViewStore(file());
        store.put(vault("Board.canvas"), new View(120.5, -40, 2.5));
        store.put(vault("Sub/Plan.canvas"), new View(-300, 800.25, 0.25));

        CanvasViewStore again = new CanvasViewStore(file());

        assertEquals(List.of(Optional.of(new View(120.5, -40, 2.5)), Optional.of(new View(-300, 800.25, 0.25)),
                Optional.empty()),
                List.of(again.get(vault("Board.canvas")), again.get(vault("Sub/Plan.canvas")),
                        again.get(vault("Other.canvas"))));
    }

    @Test
    void theLastViewOfACanvasReplacesTheOneBefore() {
        CanvasViewStore store = new CanvasViewStore(file());
        store.put(vault("Board.canvas"), new View(1, 2, 1));
        store.put(vault("Board.canvas"), new View(3, 4, 0.5));

        assertEquals(Optional.of(new View(3, 4, 0.5)), new CanvasViewStore(file()).get(vault("Board.canvas")));
    }

    @Test
    void theViewFollowsACanvasThatIsRenamedOrMoved() {
        CanvasViewStore store = new CanvasViewStore(file());
        store.put(vault("Board.canvas"), new View(1, 2, 1));

        store.moved(vault("Board.canvas"), vault("Archivo/Tablero.canvas"));

        CanvasViewStore again = new CanvasViewStore(file());
        assertEquals(List.of(Optional.empty(), Optional.of(new View(1, 2, 1))),
                List.of(again.get(vault("Board.canvas")), again.get(vault("Archivo/Tablero.canvas"))));
    }

    @Test
    void theViewsOfTheCanvasesInAMovedFolderFollowIt() {
        CanvasViewStore store = new CanvasViewStore(file());
        store.put(vault("Proj/A.canvas"), new View(1, 1, 1));
        store.put(vault("Proj/Deep/B.canvas"), new View(2, 2, 2));
        store.put(vault("Projects/C.canvas"), new View(3, 3, 3));

        store.moved(vault("Proj"), vault("Old/Proj"));

        CanvasViewStore again = new CanvasViewStore(file());
        assertEquals(List.of(Optional.empty(), Optional.empty(), Optional.of(new View(1, 1, 1)),
                Optional.of(new View(2, 2, 2)), Optional.of(new View(3, 3, 3))),
                List.of(again.get(vault("Proj/A.canvas")), again.get(vault("Proj/Deep/B.canvas")),
                        again.get(vault("Old/Proj/A.canvas")), again.get(vault("Old/Proj/Deep/B.canvas")),
                        again.get(vault("Projects/C.canvas"))));
    }

    @Test
    void onlyTheLastCanvasesLookedAtAreKept() {
        CanvasViewStore store = new CanvasViewStore(file());
        for (int i = 0; i <= CanvasViewStore.LIMIT; i++) {
            store.put(vault("c" + i + ".canvas"), new View(i, i, 1));
        }
        // Looking at the second one again keeps it among the last.
        store.put(vault("c1.canvas"), new View(-1, -1, 1));
        store.put(vault("new.canvas"), new View(0, 0, 1));

        for (CanvasViewStore seen : List.of(store, new CanvasViewStore(file()))) {
            List<String> kept = new ArrayList<>();
            for (int i = 0; i <= CanvasViewStore.LIMIT; i++) {
                if (seen.get(vault("c" + i + ".canvas")).isPresent()) {
                    kept.add("c" + i);
                }
            }
            assertEquals(CanvasViewStore.LIMIT - 1, kept.size());
            assertEquals(List.of("c1", "c3"), kept.subList(0, 2));
            assertEquals(List.of(Optional.of(new View(-1, -1, 1)), Optional.of(new View(0, 0, 1))),
                    List.of(seen.get(vault("c1.canvas")), seen.get(vault("new.canvas"))));
        }
    }

    @Test
    void aViewThatCannotBeShownIsNotKeptNorRead() throws IOException {
        CanvasViewStore store = new CanvasViewStore(file());
        store.put(vault("NaN.canvas"), new View(Double.NaN, 0, 1));
        store.put(vault("Zero.canvas"), new View(0, 0, 0));
        assertEquals(List.of(Optional.empty(), Optional.empty()),
                List.of(store.get(vault("NaN.canvas")), store.get(vault("Zero.canvas"))));

        String good = vault("Good.canvas").toString().replace("\\", "\\\\");
        String bad = vault("Bad.canvas").toString().replace("\\", "\\\\");
        Files.writeString(file(), "{\"" + good + "\":{\"x\":5,\"y\":6,\"zoom\":1.5},"
                + "\"" + bad + "\":{\"x\":5,\"y\":6,\"zoom\":-2},\"broken\":7}");
        CanvasViewStore read = new CanvasViewStore(file());
        assertEquals(List.of(Optional.of(new View(5, 6, 1.5)), Optional.empty()),
                List.of(read.get(vault("Good.canvas")), read.get(vault("Bad.canvas"))));

        Files.writeString(file(), "not json at all {");
        assertEquals(Optional.empty(), new CanvasViewStore(file()).get(vault("Good.canvas")));
    }
}
