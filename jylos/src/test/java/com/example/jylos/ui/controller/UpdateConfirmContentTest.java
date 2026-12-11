package com.example.jylos.ui.controller;

import static com.example.jylos.tests.FxTestSupport.onFx;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.example.jylos.service.UpdateChecker;
import com.example.jylos.tests.FxTestSupport;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.web.WebView;

/**
 * Before an update downloads, the dialog says what will happen and links to the version's
 * notes on its release page, instead of showing all of them (a long list filled the screen);
 * its text wraps instead of running off the dialog.
 */
class UpdateConfirmContentTest {

    private static final UpdateChecker.AssetInfo ASSET =
            new UpdateChecker.AssetInfo("jylos-macos-arm64.dmg", "https://example.org/dmg", 10, "sha256:x");

    private static void collect(Node node, List<Node> into) {
        into.add(node);
        if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collect(child, into));
        }
    }

    private static List<String> seen(UpdateInstallSupport updates, UpdateChecker.ReleaseInfo release) throws Exception {
        return onFx(() -> {
            List<Node> nodes = new ArrayList<>();
            collect(updates.confirmContent(release, ASSET), nodes);
            List<String> out = new ArrayList<>();
            for (Node node : nodes) {
                if (node instanceof WebView) {
                    out.add("web view");
                } else if (node instanceof Hyperlink link) {
                    out.add("link " + link.getText());
                    link.fire();
                } else if (node instanceof Label label) {
                    out.add("text " + (label.isWrapText() ? "wrapped" : "in one line"));
                }
            }
            return out;
        });
    }

    @Test
    void theNotesAreALinkToTheReleaseNotTheWholeList() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        List<String> opened = new CopyOnWriteArrayList<>();
        UpdateInstallSupport updates = new UpdateInstallSupport();
        updates.wire(key -> key, status -> { }, opened::add, () -> true, () -> { });
        UpdateChecker.ReleaseInfo release = new UpdateChecker.ReleaseInfo("v2.8.0",
                "https://github.com/RGiskard7/jylos/releases/tag/v2.8.0", List.of(ASSET),
                "- Dataview: muchas cosas\n".repeat(80));

        assertEquals(List.of("text wrapped", "link update.install.release_notes_link"), seen(updates, release));
        assertEquals(List.of("https://github.com/RGiskard7/jylos/releases/tag/v2.8.0"), opened);
    }

    @Test
    void withoutAReleasePageThereIsNoLink() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        List<String> opened = new CopyOnWriteArrayList<>();
        UpdateInstallSupport updates = new UpdateInstallSupport();
        updates.wire(key -> key, status -> { }, opened::add, () -> true, () -> { });

        assertEquals(List.of("text wrapped"),
                seen(updates, new UpdateChecker.ReleaseInfo("v2.8.0", " ", List.of(ASSET), "- algo")));
        assertEquals(List.of(), opened);
    }
}
