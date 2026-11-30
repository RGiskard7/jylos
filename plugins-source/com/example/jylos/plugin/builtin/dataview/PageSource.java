package com.example.jylos.plugin.builtin.dataview;

import java.util.List;

/**
 * The read side of the metadata index: everything query execution needs to see.
 *
 * <p>Kept separate from {@link DataviewIndex} so the query engine depends on the set of
 * pages, not on how they are cached, invalidated or read from storage.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
interface PageSource {

    /** Every page a query may select from. */
    List<Page> pages();

    /** Resolves a page by note title, case-insensitively, or {@code null} if absent. */
    Page pageByTitle(String title);

    /** The rows of the CSV file at {@code path} in the vault, as pages; none when there is no such file. */
    default List<Page> csvRows(String path) {
        return List.of();
    }
}
