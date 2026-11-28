package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tokenizer for the query language.
 *
 * <p>Wiki-links and tags are lexed as single tokens rather than being assembled from
 * punctuation by the parser: {@code [[Some Note]]} and {@code #project/active} both
 * contain characters that are operators everywhere else, and treating them atomically
 * here keeps that ambiguity out of the grammar.</p>
 *
 * <p>For the same reason a date or duration written bare inside {@code date(…)} or
 * {@code dur(…)}, as in {@code date(2021-01-14)} or {@code dur(4 hr 15 min)}, is one
 * token: read as an expression it would be a subtraction, or two names.</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DqlLexer {

    enum Type {
        IDENT, NUMBER, STRING, LINK, TAG, OPERATOR,
        /** {@code ![[Note]]}: a link drawn embedded; the token is what is inside the brackets. */
        EMBED,
        /** A bare date or date shorthand inside {@code date(…)}; the token is the whole call. */
        DATE,
        /** A bare duration inside {@code dur(…)}; the token is the whole call. */
        DURATION,
        EOF
    }

    /**
     * @param position where the token starts in the source
     * @param end      where it ends, so the parser can quote the source text of an expression
     */
    record Token(Type type, String text, int position, int end) {

        boolean is(Type expected, String expectedText) {
            return type == expected && text.equalsIgnoreCase(expectedText);
        }

        boolean isOperator(String expectedText) {
            return type == Type.OPERATOR && text.equals(expectedText);
        }

        boolean isKeyword(String expectedText) {
            return type == Type.IDENT && text.equalsIgnoreCase(expectedText);
        }
    }

    /** Multi-character operators, longest first so {@code >=} never lexes as {@code >}. */
    private static final String[] OPERATORS = {
            "=>", ">=", "<=", "!=", "<>", "==", "&&", "||", "=", "<", ">", "+", "-", "*", "/", "%",
            "(", ")", "[", "]", "{", "}", ",", ".", ":", "!", "&", "|"
    };

    /**
     * A date literal: {@code YYYY-MM}, then optionally the day, the hour, the minutes, the
     * seconds and milliseconds, each only after the one before; a time zone ({@code Z},
     * {@code +02:00} or {@code [Europe/Paris]}) only after the seconds.
     */
    static final String DATE_LITERAL = "\\d{4}-\\d{2}(?:-\\d{2}(?:T\\d{2}(?::\\d{2}(?::\\d{2}(?:\\.\\d{3})?"
            + "(?:Z|[+-]\\d{1,2}(?::\\d{2})?|\\[[0-9A-Za-z+\\-/_]+\\])?)?)?)?)?";

    /** The words {@code date(…)} accepts in place of a date. */
    static final List<String> DATE_SHORTHANDS = List.of(
            "now", "today", "yesterday", "tomorrow", "sow", "start-of-week", "eow", "end-of-week",
            "soy", "start-of-year", "eoy", "end-of-year", "som", "start-of-month", "eom", "end-of-month");

    /** Duration units, longest first so {@code minutes} never lexes as {@code m}. */
    private static final String DURATION_UNIT = "(?:years|year|yrs|yr|months|month|mos|mo|weeks|week|wks|wk|w"
            + "|days|day|d|hours|hour|hrs|hr|h|minutes|minute|mins|min|m|seconds|second|secs|sec|s)";

    private static final String DURATION_PART = "-?\\d+(?:\\.\\d+)?\\s*" + DURATION_UNIT;

    /** {@code date(} … {@code )} around a bare date or shorthand; group 1 is the date. */
    private static final Pattern BARE_DATE = Pattern.compile("\\(\\s*(" + DATE_LITERAL + "|"
            + String.join("|", DATE_SHORTHANDS.stream().sorted((a, b) -> b.length() - a.length()).toList())
            + ")\\s*\\)");

    /** {@code dur(} … {@code )} around a bare duration; group 1 is the duration. */
    private static final Pattern BARE_DURATION = Pattern.compile("\\(\\s*(" + DURATION_PART
            + "(?:\\s*,?\\s*" + DURATION_PART + ")*)\\s*\\)");

    private final String source;
    private int position;

    private DqlLexer(String source) {
        this.source = source;
    }

    static List<Token> tokenize(String source) {
        return new DqlLexer(source == null ? "" : source).run();
    }

    private List<Token> run() {
        List<Token> tokens = new ArrayList<>();
        while (true) {
            skipWhitespaceAndComments();
            if (position >= source.length()) {
                tokens.add(new Token(Type.EOF, "", position, position));
                return tokens;
            }
            tokens.add(nextToken());
        }
    }

    private void skipWhitespaceAndComments() {
        while (position < source.length()) {
            char c = source.charAt(position);
            if (Character.isWhitespace(c)) {
                position++;
                continue;
            }
            // Line comments let users annotate long queries without breaking parsing.
            if (c == '/' && position + 1 < source.length() && source.charAt(position + 1) == '/') {
                while (position < source.length() && source.charAt(position) != '\n') {
                    position++;
                }
                continue;
            }
            return;
        }
    }

    private Token nextToken() {
        int start = position;
        char c = source.charAt(position);

        if (c == '"' || c == '\'' || c == '“' || c == '‘') {
            return token(Type.STRING, readQuoted(closingQuoteFor(c)), start);
        }
        if (c == '[' && peekIs(position + 1, '[')) {
            return token(Type.LINK, readLink(), start);
        }
        if (c == '!' && peekIs(position + 1, '[') && peekIs(position + 2, '[')) {
            position++;
            return token(Type.EMBED, readLink(), start);
        }
        if (c == '#') {
            return token(Type.TAG, readTag(), start);
        }
        if (Character.isDigit(c)) {
            return token(Type.NUMBER, readNumber(), start);
        }
        int codePoint = source.codePointAt(position);
        if (Character.isLetter(codePoint) || c == '_' || isEmoji(codePoint)) {
            String name = readIdentifier();
            Token bare = bareLiteral(name, start);
            return bare != null ? bare : token(Type.IDENT, name, start);
        }

        for (String operator : OPERATORS) {
            if (source.startsWith(operator, position)) {
                position += operator.length();
                return token(Type.OPERATOR, operator, start);
            }
        }
        throw new DqlException("Unexpected character '" + Character.toString(codePoint) + "' at position " + position);
    }

    private Token token(Type type, String text, int start) {
        return new Token(type, text, start, position);
    }

    /**
     * {@code date(2021-01-14)} or {@code dur(6 days)}: the whole call as one token, or
     * {@code null} when what follows the name is an ordinary argument list.
     */
    private Token bareLiteral(String name, int start) {
        Pattern pattern = switch (name) {
            case "date" -> BARE_DATE;
            case "dur" -> BARE_DURATION;
            default -> null;
        };
        if (pattern == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(source).region(position, source.length());
        if (!matcher.lookingAt()) {
            return null;
        }
        position = matcher.end();
        return token("date".equals(name) ? Type.DATE : Type.DURATION, matcher.group(1), start);
    }

    /** A pictographic character, as an emoji that may start or continue a name. */
    private static boolean isEmoji(int codePoint) {
        return Character.isExtendedPictographic(codePoint);
    }

    private boolean peekIs(int at, char expected) {
        return at < source.length() && source.charAt(at) == expected;
    }

    /**
     * Typographic quotes are not symmetric like {@code "} and {@code '} — a curly-quote
     * string must be closed by its own partner, not the character that opened it. Systems
     * that substitute straight quotes as you type (macOS "Smart Quotes" affects text
     * input broadly, including a query typed straight into the editor) make this a real
     * input a user hits without ever intending anything but an ordinary string literal.
     */
    private static char closingQuoteFor(char open) {
        return switch (open) {
            case '“' -> '”';
            case '‘' -> '’';
            default -> open;
        };
    }

    /**
     * A backslash escapes the closing quote and itself; before any other character it
     * stays, so <code>"\w+"</code> is the regular expression <code>\w+</code>, not {@code w+}.
     */
    private String readQuoted(char closing) {
        position++;
        StringBuilder text = new StringBuilder();
        while (position < source.length() && source.charAt(position) != closing) {
            char c = source.charAt(position);
            if (c == '\\' && position + 1 < source.length()) {
                position++;
                char escaped = source.charAt(position);
                if (escaped != closing && escaped != '\\' && escaped != '"') {
                    text.append('\\');
                }
                text.append(escaped);
            } else {
                text.append(c);
            }
            position++;
        }
        if (position >= source.length()) {
            throw new DqlException("Unterminated string literal");
        }
        position++;
        return text.toString();
    }

    private String readLink() {
        int close = source.indexOf("]]", position + 2);
        if (close < 0) {
            throw new DqlException("Unterminated link literal");
        }
        String inner = source.substring(position + 2, close);
        position = close + 2;
        return inner;
    }

    /** Punctuation that ends a tag; anything else (letters, digits, emoji, {@code - _ /}) continues it. */
    private static final String TAG_STOP = "'!\"#$%&()*+,.:;<=>?@^`{|}~[]\\";

    private String readTag() {
        int start = position;
        position++;
        while (position < source.length()) {
            int c = source.codePointAt(position);
            boolean generalPunctuation = (c >= 0x2000 && c <= 0x206F && c != 0x200D) || (c >= 0x2E00 && c <= 0x2E7F);
            if (Character.isWhitespace(c) || generalPunctuation || TAG_STOP.indexOf(c) >= 0) {
                break;
            }
            position += Character.charCount(c);
        }
        if (position == start + 1) {
            throw new DqlException("Empty tag at position " + start);
        }
        return source.substring(start, position);
    }

    private String readNumber() {
        int start = position;
        while (position < source.length()
                && (Character.isDigit(source.charAt(position)) || source.charAt(position) == '.')) {
            // A '.' only continues the number when a digit follows, so "3.name" still
            // lexes as number, dot, identifier.
            if (source.charAt(position) == '.'
                    && !(position + 1 < source.length() && Character.isDigit(source.charAt(position + 1)))) {
                break;
            }
            position++;
        }
        return source.substring(start, position);
    }

    /**
     * A name continues with letters, digits, {@code _}, {@code -} and emoji, so
     * {@code time-played} is one field, not a subtraction; {@code a - b} with spaces is.
     */
    private String readIdentifier() {
        int start = position;
        while (position < source.length()) {
            int c = source.codePointAt(position);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || isEmoji(c)
                    || c == 0xFE0F || c == 0x200D || Character.isEmojiModifier(c)) {
                position += Character.charCount(c);
            } else {
                break;
            }
        }
        return source.substring(start, position);
    }
}
