package com.example.jylos.ui.controller;

import static com.example.jylos.tests.FxTestSupport.onFx;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.control.SplitPane;
import javafx.scene.layout.Pane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;

/** A split pane's divider starts where it was left, and where it is dragged to is kept. */
class UiLayoutDividerTest {

    private Preferences prefs;

    @BeforeEach
    void setUp() {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        prefs = Preferences.userRoot().node("/com/example/jylos/test/" + UUID.randomUUID());
    }

    @AfterEach
    void tearDown() throws Exception {
        prefs.removeNode();
    }

    @Test
    void theDividerStartsWhereItWasLeftAndKeepsWhereItIsDragged() throws Exception {
        prefs.putDouble("split", 0.3);
        List<Double> seen = onFx(() -> {
            SplitPane kept = new SplitPane(new Pane(), new Pane());
            UiLayout.persistDivider(prefs, kept, "split", 0.5);
            double start = kept.getDividerPositions()[0];
            kept.setDividerPositions(0.7);
            SplitPane fresh = new SplitPane(new Pane(), new Pane());
            UiLayout.persistDivider(prefs, fresh, "other", 0.25);
            return List.of(start, prefs.getDouble("split", -1), fresh.getDividerPositions()[0],
                    prefs.getDouble("other", -1));
        });
        assertEquals(List.of(0.3, 0.7, 0.25, -1.0), seen);
    }

    @Test
    void aPaneWithoutDividersIsLeftAlone() throws Exception {
        String result = onFx(() -> {
            UiLayout.persistDivider(prefs, new SplitPane(new Pane()), "split", 0.5);
            UiLayout.persistDivider(prefs, null, "split", 0.5);
            return String.valueOf(prefs.getDouble("split", -1));
        });
        assertEquals("-1.0", result);
    }
}
