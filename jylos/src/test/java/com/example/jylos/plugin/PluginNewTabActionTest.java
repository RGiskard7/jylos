package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@link PluginContext#registerNewTabAction}: a plugin offers an action in an empty tab (such as
 * a new base), with its label and icon, in the order offered; offered again with the same id it
 * replaces the one before; it goes when the plugin does, and those of another plugin stay.
 */
class PluginNewTabActionTest {

    @AfterEach
    void forget() {
        NewTabActions.unregisterAll("tab-a");
        NewTabActions.unregisterAll("tab-b");
    }

    private static PluginContext context(String id) {
        return new PluginContext(id, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private static List<String> shown() {
        List<String> out = new ArrayList<>();
        for (NewTabActions.Action action : NewTabActions.all()) {
            out.add(action.pluginId() + "/" + action.id() + " " + action.label() + " " + action.iconLiteral());
        }
        return out;
    }

    @Test
    void aPluginsActionsAreOfferedInTheOrderGiven() {
        List<String> ran = new ArrayList<>();
        context("tab-a").registerNewTabAction("new-base", "Nueva base", "fth-database", () -> ran.add("base"));
        context("tab-b").registerNewTabAction("new-board", "Nuevo tablero", null, () -> ran.add("board"));

        assertEquals(List.of("tab-a/new-base Nueva base fth-database", "tab-b/new-board Nuevo tablero null"), shown());
        NewTabActions.all().forEach(action -> action.action().run());
        assertEquals(List.of("base", "board"), ran);
    }

    @Test
    void offeredAgainItReplacesTheOneBeforeWhereItWas() {
        PluginContext a = context("tab-a");
        a.registerNewTabAction("new-base", "Nueva base", "fth-database", () -> { });
        context("tab-b").registerNewTabAction("new-board", "Nuevo tablero", null, () -> { });
        a.registerNewTabAction("new-base", "Crear base", "fth-database", () -> { });

        assertEquals(List.of("tab-a/new-base Crear base fth-database", "tab-b/new-board Nuevo tablero null"), shown());
    }

    @Test
    void theyGoWithThePluginAndAnotherPluginsStay() {
        PluginContext a = context("tab-a");
        a.registerNewTabAction("new-base", "Nueva base", "fth-database", () -> { });
        a.registerNewTabAction("other", "Otra", null, () -> { });
        context("tab-b").registerNewTabAction("new-board", "Nuevo tablero", null, () -> { });

        a.unregisterNewTabActions();

        assertEquals(List.of("tab-b/new-board Nuevo tablero null"), shown());
    }

    @Test
    void withoutALabelOrAnActionThereIsNothingToOffer() {
        PluginContext a = context("tab-a");
        a.registerNewTabAction("blank", " ", null, () -> { });
        a.registerNewTabAction("none", "Nada", null, null);

        assertEquals(List.of(), shown());
    }

    @Test
    void aChangeIsHeard() {
        AtomicInteger changes = new AtomicInteger();
        Runnable listener = changes::incrementAndGet;
        NewTabActions.addListener(listener);
        try {
            PluginContext a = context("tab-a");
            a.registerNewTabAction("new-base", "Nueva base", null, () -> { });
            a.unregisterNewTabActions();
            a.unregisterNewTabActions(); // nothing left: nothing changes
        } finally {
            NewTabActions.removeListener(listener);
        }
        assertEquals(2, changes.get());
    }
}
