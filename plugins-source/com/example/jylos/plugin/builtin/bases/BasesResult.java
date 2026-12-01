package com.example.jylos.plugin.builtin.bases;

import java.util.List;
import java.util.Map;

/**
 * What a view of a base shows: its columns and its rows, in groups, with the summaries.
 *
 * @param view      the view it is
 * @param columns   the properties shown, in order ({@code file.name}, {@code note.price}…)
 * @param groups    the rows, in groups; one group with a null key when the view does not group
 * @param summaries the summary of each column that has one, over every row
 * @param grouped   whether the view groups its rows
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
record BasesResult(BaseSpec.View view, List<String> columns, List<Group> groups, Map<String, Object> summaries,
        boolean grouped) {

    /** A group of rows with the same value of the property the view groups by. */
    record Group(Object key, List<Row> rows, Map<String, Object> summaries) {
    }

    /** A file and the value of each column for it. */
    record Row(BasesFile file, Map<String, Object> cells) {
    }

    /** A cell whose value could not be worked out: its formula failed. */
    record CellError(String message) {
        @Override
        public String toString() {
            return message;
        }
    }

    int size() {
        int size = 0;
        for (Group group : groups) {
            size += group.rows().size();
        }
        return size;
    }
}
