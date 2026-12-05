package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@link PluginContext#registerMcpResource}: a plugin offers agents a resource (a guide, for
 * one) that the MCP server serves. It keeps its address, name, description and type, and its
 * text is asked for when it is read; offered again it replaces the one before; an address
 * another plugin has, or one that is not {@code jylos://}, is refused; they go with their plugin.
 */
class PluginMcpResourceTest {

    @AfterEach
    void forget() {
        McpResources.unregisterAll("res-a");
        McpResources.unregisterAll("res-b");
    }

    private static PluginContext context(String id) {
        return new PluginContext(id, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private static List<String> shown() {
        List<String> out = new ArrayList<>();
        for (McpResources.Resource resource : McpResources.all()) {
            out.add(resource.pluginId() + " " + resource.uri() + " " + resource.name() + " (" + resource.mimeType()
                    + "): " + resource.description());
        }
        return out;
    }

    @Test
    void aPluginsResourcesAreOfferedAndReadWhenAsked() {
        AtomicInteger reads = new AtomicInteger();
        assertTrue(context("res-a").registerMcpResource("jylos://guides/bases", "Bases format", "How a base is written",
                "text/markdown", () -> "# Bases " + reads.incrementAndGet()));
        assertTrue(context("res-b").registerMcpResource("jylos://guides/boards", "Boards", "Boards", "text/plain",
                () -> "boards"));

        assertEquals(List.of("res-a jylos://guides/bases Bases format (text/markdown): How a base is written",
                "res-b jylos://guides/boards Boards (text/plain): Boards"), shown());
        assertEquals(0, reads.get(), "nothing read before it is asked for");
        McpResources.Resource bases = McpResources.all().get(0);
        assertEquals(List.of("# Bases 1", "# Bases 2"), List.of(bases.content().get(), bases.content().get()));
    }

    @Test
    void offeredAgainItReplacesTheOneBefore() {
        PluginContext a = context("res-a");
        a.registerMcpResource("jylos://guides/bases", "Old", "Old", "text/markdown", () -> "old");
        a.registerMcpResource("jylos://guides/bases", "New", "New", "text/markdown", () -> "new");

        assertEquals(List.of("res-a jylos://guides/bases New (text/markdown): New"), shown());
    }

    @Test
    void anAddressAnotherPluginHasOrABadOneIsRefused() {
        context("res-a").registerMcpResource("jylos://guides/bases", "Mine", "Mine", "text/markdown", () -> "");
        PluginContext b = context("res-b");

        assertFalse(b.registerMcpResource("jylos://guides/bases", "Theirs", "", "text/markdown", () -> ""));
        assertFalse(b.registerMcpResource("https://example.org/guide", "Web", "", "text/markdown", () -> ""));
        assertFalse(b.registerMcpResource("jylos://guides/with space", "Space", "", "text/markdown", () -> ""));
        assertFalse(b.registerMcpResource("jylos://", "Empty", "", "text/markdown", () -> ""));
        assertFalse(b.registerMcpResource("jylos://guides/none", "None", "", "text/markdown", null));
        assertTrue(b.registerMcpResource("jylos://guides/b", "B", "", null, () -> ""));

        assertEquals(List.of("res-a jylos://guides/bases Mine (text/markdown): Mine",
                "res-b jylos://guides/b B (text/plain): "), shown());
    }

    @Test
    void theyGoWithThePluginAndAnotherPluginsStay() {
        PluginContext a = context("res-a");
        a.registerMcpResource("jylos://guides/bases", "Bases", "", "text/markdown", () -> "");
        context("res-b").registerMcpResource("jylos://guides/boards", "Boards", "", "text/plain", () -> "");

        a.unregisterMcpResources();

        assertEquals(List.of("res-b jylos://guides/boards Boards (text/plain): "), shown());
    }

    @Test
    void aChangeIsHeard() {
        AtomicInteger changes = new AtomicInteger();
        Runnable listener = changes::incrementAndGet;
        McpResources.addListener(listener);
        try {
            PluginContext a = context("res-a");
            a.registerMcpResource("jylos://guides/bases", "Bases", "", "text/markdown", () -> "");
            a.registerMcpResource("jylos://guides/bases", "Bases again", "", "text/markdown", () -> "");
            a.unregisterMcpResources();
            a.unregisterMcpResources(); // nothing left: nothing changes
        } finally {
            McpResources.removeListener(listener);
        }
        assertEquals(3, changes.get());
    }
}
