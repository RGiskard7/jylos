package com.example.jylos.plugin.builtin.mcp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.example.jylos.plugin.McpResources;

import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.Resource;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/**
 * Serves the resources other plugins offer ({@link McpResources}, such as Bases' guide to a
 * base) next to this server's own, and keeps them in step as {@link PluginTools} does the tools:
 * added, replaced or removed while the server runs, the clients told the list changed. A
 * plugin's resource never takes the address of one of this server's own.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class PluginResources implements AutoCloseable {

    private static final Logger logger = Logger.getLogger(PluginResources.class.getName());

    private final McpSyncServer server;
    private final Set<String> ownUris;
    /** The resources served now, by address: the very record offered, so a replacement is seen. */
    private final Map<String, McpResources.Resource> served = new HashMap<>();
    private final Runnable listener = this::sync;

    /** @param ownUris the addresses of the server's own resources */
    PluginResources(McpSyncServer server, Set<String> ownUris) {
        this.server = server;
        this.ownUris = Set.copyOf(ownUris);
        McpResources.addListener(listener);
        sync();
    }

    /** Serves what the plugins offer now. */
    synchronized void sync() {
        Map<String, McpResources.Resource> offered = new HashMap<>();
        for (McpResources.Resource resource : McpResources.all()) {
            if (ownUris.contains(resource.uri())) {
                logger.fine("The MCP resource " + resource.uri() + " of " + resource.pluginId()
                        + " has the address of one of the server's own and is not served");
                continue;
            }
            offered.put(resource.uri(), resource);
        }
        boolean changed = false;
        for (String uri : List.copyOf(served.keySet())) {
            if (offered.get(uri) != served.get(uri)) {
                served.remove(uri);
                try {
                    server.removeResource(uri);
                } catch (RuntimeException e) {
                    logger.log(Level.FINE, "Could not take away the MCP resource " + uri, e);
                }
                changed = true;
            }
        }
        for (McpResources.Resource resource : offered.values()) {
            if (!served.containsKey(resource.uri())) {
                try {
                    server.addResource(spec(resource));
                    served.put(resource.uri(), resource);
                    changed = true;
                } catch (RuntimeException e) {
                    logger.log(Level.WARNING, "Could not serve the MCP resource " + resource.uri(), e);
                }
            }
        }
        if (changed) {
            try {
                server.notifyResourcesListChanged();
            } catch (RuntimeException e) {
                logger.log(Level.FINE, "Could not tell the clients the resources changed", e);
            }
        }
    }

    /** Stops following the plugins' resources (the server is stopping). */
    @Override
    public void close() {
        McpResources.removeListener(listener);
    }

    /** A plugin's resource as the server serves it: its text, asked for when it is read. */
    static SyncResourceSpecification spec(McpResources.Resource resource) {
        Resource described = Resource.builder().uri(resource.uri()).name(resource.name())
                .description(resource.description()).mimeType(resource.mimeType()).build();
        return new SyncResourceSpecification(described, (exchange, request) -> {
            String text;
            try {
                text = resource.content().get();
            } catch (RuntimeException | LinkageError e) {
                text = "This resource could not be read: " + (e.getMessage() != null ? e.getMessage()
                        : e.getClass().getSimpleName());
            }
            return new ReadResourceResult(List.of(new TextResourceContents(resource.uri(), resource.mimeType(),
                    text != null ? text : "")));
        });
    }
}
