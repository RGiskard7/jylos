package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * An item of a list in a note ({@code file.lists}); a task when it has a checkbox
 * ({@code file.tasks}, and what {@code TASK} queries list).
 *
 * @param text       the item's text, with its marker, checkbox and bracketed fields stripped
 * @param completed  whether the checkbox is ticked ({@code x} or {@code X})
 * @param status     the character inside the brackets ({@code " "}, {@code "x"}, …), or {@code null} for a plain item
 * @param line       zero-based line number within the note
 * @param indent     leading whitespace width
 * @param pageTitle  title of the note the item belongs to
 * @param fields     inline fields of the item ({@code [due:: 2026-01-01]}, {@code 📅 2026-01-01})
 * @param tags       the {@code #tags} in its text
 * @param section    the heading it is under, or {@code null} at the top of the note
 * @param blockId    its {@code ^id}, or {@code null}
 * @param parentLine the line of the item it is nested under, or {@code -1}
 * @param children   the items nested under it, filled in once the whole list is read
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
record Task(String text, boolean completed, String status, int line, int indent,
        String pageTitle, Map<String, Object> fields, List<String> tags, String section, String blockId,
        int parentLine, List<Task> children) {

    /** A task with no hierarchy, as before lists were read whole. */
    Task(String text, boolean completed, String status, int line, int indent, String pageTitle,
            Map<String, Object> fields) {
        this(text, completed, status, line, indent, pageTitle, fields, List.of(), null, null, -1, new ArrayList<>());
    }

    /** Whether it has a checkbox. */
    boolean isTask() {
        return status != null;
    }

    /** Whether something is in its checkbox ({@code x}, {@code -}, {@code /}…). */
    boolean checked() {
        return status != null && !status.isBlank();
    }

    /** Completed, and so is every task nested under it, at any depth. */
    boolean fullyCompleted() {
        if (isTask() && !completed) {
            return false;
        }
        for (Task child : children) {
            if (!child.fullyCompleted()) {
                return false;
            }
        }
        return true;
    }

    /** True for any non-blank marker other than {@code x}, matching the "custom status" convention. */
    boolean hasCustomStatus() {
        return status != null && !status.isBlank() && !"x".equalsIgnoreCase(status);
    }

    /** The heading it is under, as a link ({@code [[Note#Heading]]}), or the note itself. */
    Link sectionLink() {
        return new Link(pageTitle, null, false, section, false);
    }

    /** The item itself: its block if it has an id, else its section. */
    Link itemLink() {
        return blockId != null ? new Link(pageTitle, null, false, blockId, true) : sectionLink();
    }

    /** The links written in its text. */
    List<Object> outlinks() {
        List<Object> links = new ArrayList<>();
        Matcher matcher = Html.WIKI_LINK.matcher(text);
        while (matcher.find()) {
            links.add(Link.parse(matcher.group(1), false));
        }
        return links;
    }

    String toHtmlText() {
        return Html.inline(text);
    }

    Link pageLink() {
        return Link.to(pageTitle);
    }

    @Override
    public String toString() {
        return text;
    }
}
