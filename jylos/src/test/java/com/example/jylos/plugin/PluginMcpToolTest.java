package com.example.jylos.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@link PluginContext#registerMcpTool}: a plugin offers agents a tool that the MCP server
 * serves, without either plugin seeing the other's code. The tool keeps its name, description,
 * arguments and whether it only reads; offered again it replaces the one before; a name
 * another plugin has is refused; the tools go with their plugin.
 */
class PluginMcpToolTest {

    private static final Map<String, Object> NO_ARGUMENTS = Map.of("type", "object", "properties", Map.of());

    @AfterEach
    void forget() {
        McpTools.unregisterAll("tools-a");
        McpTools.unregisterAll("tools-b");
    }

    private static PluginContext context(String id) {
        return new PluginContext(id, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
    }

    private static List<String> shown() {
        List<String> out = new ArrayList<>();
        for (McpTools.Tool tool : McpTools.all()) {
            McpToolHints hints = tool.hints();
            out.add(tool.pluginId() + "/" + tool.name() + " "
                    + (hints.readOnly() ? "reads" : "writes" + (hints.destructive() ? ", destroys" : "")
                            + (hints.idempotent() ? ", again the same" : ""))
                    + " " + tool.description());
        }
        return out;
    }

    @Test
    void aPluginsToolsAreOfferedWithWhatTheyAreAndWhatTheyDo() throws Exception {
        assertTrue(context("tools-a").registerMcpTool("query_base", "Rows of a base", NO_ARGUMENTS, McpToolHints.READS,
                arguments -> McpToolResult.of("filas de " + arguments.get("path"), Map.of("rows", 2))));
        assertTrue(context("tools-b").registerMcpTool("add_card", "Adds a card", NO_ARGUMENTS, McpToolHints.writes(false, false),
                arguments -> McpToolResult.of("ok")));

        assertEquals(List.of("tools-a/query_base reads Rows of a base", "tools-b/add_card writes Adds a card"), shown());
        McpTools.Tool query = McpTools.all().get(0);
        assertEquals(NO_ARGUMENTS, query.inputSchema());
        McpToolResult result = query.handler().call(Map.of("path", "Libros.base"));
        assertEquals(new McpToolResult("filas de Libros.base", Map.of("rows", 2), false), result);
    }

    /** What a tool does to the vault reaches the client; a tool that says nothing may remove content. */
    @Test
    void whatAToolDoesToTheVaultIsKept() {
        PluginContext a = context("tools-a");
        a.registerMcpTool("drop_card", "Removes a card", NO_ARGUMENTS, McpToolHints.writes(true, true),
                arguments -> McpToolResult.of(""));
        a.registerMcpTool("unsaid", "Says nothing", NO_ARGUMENTS, null, arguments -> McpToolResult.of(""));

        assertEquals(List.of("tools-a/drop_card writes, destroys, again the same Removes a card",
                "tools-a/unsaid writes, destroys Says nothing"), shown());
    }

    @Test
    void offeredAgainItReplacesTheOneBefore() {
        PluginContext a = context("tools-a");
        a.registerMcpTool("query_base", "Old", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("old"));
        a.registerMcpTool("query_base", "New", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("new"));

        assertEquals(List.of("tools-a/query_base reads New"), shown());
    }

    @Test
    void aNameAnotherPluginHasOrABadNameIsRefused() {
        context("tools-a").registerMcpTool("query_base", "Mine", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of(""));
        PluginContext b = context("tools-b");

        assertFalse(b.registerMcpTool("query_base", "Theirs", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("")));
        assertFalse(b.registerMcpTool("Query Base", "Spaces", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("")));
        assertFalse(b.registerMcpTool("9tool", "Digit first", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("")));
        assertFalse(b.registerMcpTool("x".repeat(65), "Too long", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("")));
        assertFalse(b.registerMcpTool("no_handler", "None", NO_ARGUMENTS, McpToolHints.READS, null));
        assertTrue(b.registerMcpTool("x".repeat(64), "Long enough", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of("")));

        assertEquals(List.of("tools-a/query_base reads Mine", "tools-b/" + "x".repeat(64) + " reads Long enough"), shown());
    }

    @Test
    void theyGoWithThePluginAndAnotherPluginsStay() {
        PluginContext a = context("tools-a");
        a.registerMcpTool("query_base", "Rows", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of(""));
        context("tools-b").registerMcpTool("add_card", "Card", NO_ARGUMENTS, McpToolHints.writes(false, false), arguments -> McpToolResult.of(""));

        a.unregisterMcpTools();

        assertEquals(List.of("tools-b/add_card writes Card"), shown());
    }

    @Test
    void aChangeIsHeard() {
        AtomicInteger changes = new AtomicInteger();
        Runnable listener = changes::incrementAndGet;
        McpTools.addListener(listener);
        try {
            PluginContext a = context("tools-a");
            a.registerMcpTool("query_base", "Rows", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of(""));
            a.registerMcpTool("query_base", "Rows again", NO_ARGUMENTS, McpToolHints.READS, arguments -> McpToolResult.of(""));
            a.unregisterMcpTools();
            a.unregisterMcpTools(); // nothing left: nothing changes
        } finally {
            McpTools.removeListener(listener);
        }
        assertEquals(3, changes.get());
    }
}
