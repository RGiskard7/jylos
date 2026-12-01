package com.example.jylos.plugin.builtin.dataview;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.jylos.data.models.Note;

/**
 * Ticks or unticks a task in a note's text, as a click on its checkbox in a {@code TASK}
 * result asks: only the character in its brackets changes, and only if the line is still the
 * task that was shown (the note may have changed since the result was drawn).
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.8.0
 */
final class TaskToggle {

    private static final Pattern CHECKBOX = Pattern.compile("^(\\s*(?:[-*+]|\\d+[.)])\\s+\\[)(.)(\\])");

    private TaskToggle() {
    }

    /**
     * The text with the task on body line {@code bodyLine} (counted after the properties, as
     * {@link PageParser} numbers lines) ticked if it was not done and unticked if it was; or
     * {@code null} when that line is no longer a task whose text is {@code expectedText}.
     */
    static String toggle(String content, int bodyLine, String expectedText) {
        if (content == null || bodyLine < 0) {
            return null;
        }
        Page page = PageParser.parse(new Note("toggle", "toggle", content), "", "toggle");
        Task shown = null;
        for (Task item : page.lists()) {
            if (item.line() == bodyLine && item.isTask()) {
                shown = item;
            }
        }
        if (shown == null || !shown.text().equals(expectedText == null ? "" : expectedText.trim())) {
            return null;
        }
        int offset = 0;
        Matcher frontmatter = PageParser.FRONTMATTER.matcher(content);
        if (frontmatter.find()) {
            offset = (int) content.substring(0, frontmatter.end()).chars().filter(c -> c == '\n').count();
        }
        int target = offset + bodyLine;
        int start = 0;
        for (int i = 0; i < target; i++) {
            start = content.indexOf('\n', start) + 1;
            if (start == 0) {
                return null;
            }
        }
        int end = content.indexOf('\n', start);
        String line = content.substring(start, end < 0 ? content.length() : end);
        Matcher box = CHECKBOX.matcher(line);
        if (!box.find()) {
            return null;
        }
        String status = shown.completed() ? " " : "x";
        String changed = box.group(1) + status + box.group(3) + line.substring(box.end());
        return content.substring(0, start) + changed + content.substring(start + line.length());
    }
}
