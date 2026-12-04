package com.example.jylos.plugin;

/**
 * What a plugin's MCP tool does to the vault, as the agent's client is told before calling it:
 * a client can, for example, ask the user before a call that removes or overwrites content.
 * They are hints; what the handler does is what counts.
 *
 * @param readOnly    it only reads: nothing in the vault changes
 * @param destructive it removes or overwrites content that was there (for a tool that writes)
 * @param idempotent  calling it again with the same arguments changes nothing more
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
public record McpToolHints(boolean readOnly, boolean destructive, boolean idempotent) {

    /** A tool that only reads. */
    public static final McpToolHints READS = new McpToolHints(true, false, true);

    /**
     * A tool that writes.
     *
     * @param destructive whether it removes or overwrites content that was there
     * @param idempotent  whether calling it again with the same arguments changes nothing more
     */
    public static McpToolHints writes(boolean destructive, boolean idempotent) {
        return new McpToolHints(false, destructive, idempotent);
    }
}
