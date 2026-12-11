package com.example.jylos.plugin.builtin.bases;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * An expression of the Bases formula language, as it is written in a base's filters, formulas
 * and summaries: {@code file.hasTag("book")}, {@code (price / age).toFixed(2)},
 * {@code [1,2,3].filter(value > 1)}.
 *
 * <p>The grammar is the one of JavaScript expressions the language takes after, without
 * assignment: {@code || && == != < > <= >= + - * / % !}, member access ({@code a.b},
 * {@code a["b"]}), calls ({@code f(x)}, {@code a.f(x)}), lists ({@code [1, 2]}), strings in single
 * or double quotes and regular expressions ({@code /a+/g}).</p>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
sealed interface BasesExpr {

    /** A literal: a number (as a {@code Double}), a string, a boolean or {@code null}. */
    record Literal(Object value) implements BasesExpr {
    }

    /** A bare name: {@code price}, {@code file}, {@code value}… */
    record Name(String name) implements BasesExpr {
    }

    /** {@code target.name}, or {@code target["name"]} with a literal key. */
    record Member(BasesExpr target, String name) implements BasesExpr {
    }

    /** {@code target[index]} with a computed index. */
    record Index(BasesExpr target, BasesExpr index) implements BasesExpr {
    }

    /** {@code name(arguments)}: a global function. */
    record Call(String name, List<BasesExpr> arguments) implements BasesExpr {
    }

    /** {@code target.name(arguments)}: a method of the target's type. */
    record MethodCall(BasesExpr target, String name, List<BasesExpr> arguments) implements BasesExpr {
    }

    /** {@code !operand} or {@code -operand}. */
    record Unary(String operator, BasesExpr operand) implements BasesExpr {
    }

    /** {@code left operator right}. */
    record Binary(String operator, BasesExpr left, BasesExpr right) implements BasesExpr {
    }

    /** {@code [a, b, …]}. */
    record ListOf(List<BasesExpr> elements) implements BasesExpr {
    }

    /** {@code /pattern/flags}. */
    record Regex(Pattern pattern, boolean global) implements BasesExpr {
    }

    /**
     * Reads {@code source} as one expression.
     *
     * @throws BasesException when it is not one, with where and why
     */
    static BasesExpr parse(String source) {
        return new Parser(source == null ? "" : source).whole();
    }

    /** A recursive-descent parser over the text, with its own tokenizer. */
    final class Parser {

        private enum Kind { NUMBER, STRING, NAME, REGEX, OPERATOR, END }

        private record Token(Kind kind, String text, Object value, int position) {
        }

        private final String source;
        private final List<Token> tokens;
        private int next;

        private Parser(String source) {
            this.source = source;
            this.tokens = tokenize(source);
        }

        BasesExpr whole() {
            if (peek().kind == Kind.END) {
                throw error("empty expression", peek());
            }
            BasesExpr expression = or();
            if (peek().kind != Kind.END) {
                throw error("unexpected '" + peek().text + "'", peek());
            }
            return expression;
        }

        private BasesExpr or() {
            BasesExpr left = and();
            while (accept("||")) {
                left = new Binary("||", left, and());
            }
            return left;
        }

        private BasesExpr and() {
            BasesExpr left = equality();
            while (accept("&&")) {
                left = new Binary("&&", left, equality());
            }
            return left;
        }

        private BasesExpr equality() {
            BasesExpr left = comparison();
            while (true) {
                String operator = acceptAny("==", "!=");
                if (operator == null) {
                    return left;
                }
                left = new Binary(operator, left, comparison());
            }
        }

        private BasesExpr comparison() {
            BasesExpr left = additive();
            while (true) {
                String operator = acceptAny("<=", ">=", "<", ">");
                if (operator == null) {
                    return left;
                }
                left = new Binary(operator, left, additive());
            }
        }

        private BasesExpr additive() {
            BasesExpr left = multiplicative();
            while (true) {
                String operator = acceptAny("+", "-");
                if (operator == null) {
                    return left;
                }
                left = new Binary(operator, left, multiplicative());
            }
        }

        private BasesExpr multiplicative() {
            BasesExpr left = unary();
            while (true) {
                String operator = acceptAny("*", "/", "%");
                if (operator == null) {
                    return left;
                }
                left = new Binary(operator, left, unary());
            }
        }

        private BasesExpr unary() {
            String operator = acceptAny("!", "-");
            if (operator != null) {
                return new Unary(operator, unary());
            }
            return postfix(primary());
        }

        private BasesExpr postfix(BasesExpr expression) {
            while (true) {
                if (accept(".")) {
                    Token name = peek();
                    if (name.kind != Kind.NAME) {
                        throw error("a name must follow '.'", name);
                    }
                    next++;
                    if (accept("(")) {
                        expression = new MethodCall(expression, name.text, arguments());
                    } else {
                        expression = new Member(expression, name.text);
                    }
                } else if (accept("[")) {
                    BasesExpr index = or();
                    expect("]");
                    expression = index instanceof Literal literal && literal.value() instanceof String key
                            ? new Member(expression, key)
                            : new Index(expression, index);
                } else {
                    return expression;
                }
            }
        }

        private BasesExpr primary() {
            Token token = peek();
            switch (token.kind) {
                case NUMBER, STRING -> {
                    next++;
                    return new Literal(token.value);
                }
                case REGEX -> {
                    next++;
                    return (Regex) token.value;
                }
                case NAME -> {
                    next++;
                    switch (token.text) {
                        case "true":
                            return new Literal(Boolean.TRUE);
                        case "false":
                            return new Literal(Boolean.FALSE);
                        case "null":
                            return new Literal(null);
                        default:
                            break;
                    }
                    if (accept("(")) {
                        return new Call(token.text, arguments());
                    }
                    return new Name(token.text);
                }
                case OPERATOR -> {
                    if (accept("(")) {
                        BasesExpr inner = or();
                        expect(")");
                        return inner;
                    }
                    if (accept("[")) {
                        List<BasesExpr> elements = new ArrayList<>();
                        if (!accept("]")) {
                            do {
                                elements.add(or());
                            } while (accept(","));
                            expect("]");
                        }
                        return new ListOf(elements);
                    }
                    throw error("unexpected '" + token.text + "'", token);
                }
                default -> throw error("the expression ends too soon", token);
            }
        }

        /** The arguments after an opening parenthesis, through the closing one. */
        private List<BasesExpr> arguments() {
            List<BasesExpr> arguments = new ArrayList<>();
            if (accept(")")) {
                return arguments;
            }
            do {
                arguments.add(or());
            } while (accept(","));
            expect(")");
            return arguments;
        }

        private Token peek() {
            return tokens.get(next);
        }

        private boolean accept(String operator) {
            Token token = peek();
            if (token.kind == Kind.OPERATOR && token.text.equals(operator)) {
                next++;
                return true;
            }
            return false;
        }

        private String acceptAny(String... operators) {
            for (String operator : operators) {
                if (accept(operator)) {
                    return operator;
                }
            }
            return null;
        }

        private void expect(String operator) {
            if (!accept(operator)) {
                throw error("'" + operator + "' expected", peek());
            }
        }

        private BasesException error(String message, Token at) {
            return new BasesException(message + " at " + (at.position + 1) + " in: " + source);
        }

        private static final List<String> OPERATORS = List.of(
                "||", "&&", "==", "!=", "<=", ">=", "<", ">", "+", "-", "*", "/", "%", "!",
                "(", ")", "[", "]", ",", ".");

        private static List<Token> tokenize(String text) {
            List<Token> tokens = new ArrayList<>();
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                    continue;
                }
                int start = i;
                if (Character.isDigit(c) || (c == '.' && i + 1 < text.length() && Character.isDigit(text.charAt(i + 1))
                        && !endsValue(tokens))) {
                    while (i < text.length() && (Character.isDigit(text.charAt(i)) || text.charAt(i) == '.')) {
                        i++;
                    }
                    String number = text.substring(start, i);
                    try {
                        tokens.add(new Token(Kind.NUMBER, number, Double.valueOf(number), start));
                    } catch (NumberFormatException e) {
                        throw new BasesException("bad number '" + number + "' at " + (start + 1) + " in: " + text);
                    }
                    continue;
                }
                if (c == '"' || c == '\'') {
                    StringBuilder value = new StringBuilder();
                    i++;
                    boolean closed = false;
                    while (i < text.length()) {
                        char d = text.charAt(i);
                        if (d == '\\' && i + 1 < text.length()) {
                            char escaped = text.charAt(i + 1);
                            value.append(switch (escaped) {
                                case 'n' -> '\n';
                                case 't' -> '\t';
                                case 'r' -> '\r';
                                default -> escaped;
                            });
                            i += 2;
                            continue;
                        }
                        if (d == c) {
                            closed = true;
                            i++;
                            break;
                        }
                        value.append(d);
                        i++;
                    }
                    if (!closed) {
                        throw new BasesException("unclosed string at " + (start + 1) + " in: " + text);
                    }
                    tokens.add(new Token(Kind.STRING, text.substring(start, i), value.toString(), start));
                    continue;
                }
                if (c == '/' && !endsValue(tokens)) {
                    i = regex(text, i, tokens);
                    continue;
                }
                if (Character.isLetter(c) || c == '_' || c == '$' || Character.isSurrogate(c)) {
                    while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_'
                            || text.charAt(i) == '$' || Character.isSurrogate(text.charAt(i)))) {
                        i++;
                    }
                    String name = text.substring(start, i);
                    tokens.add(new Token(Kind.NAME, name, name, start));
                    continue;
                }
                String operator = null;
                for (String candidate : OPERATORS) {
                    if (text.startsWith(candidate, i)) {
                        operator = candidate;
                        break;
                    }
                }
                if (operator == null) {
                    throw new BasesException("unexpected '" + c + "' at " + (i + 1) + " in: " + text);
                }
                tokens.add(new Token(Kind.OPERATOR, operator, null, start));
                i += operator.length();
            }
            tokens.add(new Token(Kind.END, "end", null, text.length()));
            return tokens;
        }

        /** Whether the last token ends a value, so a {@code /} after it divides. */
        private static boolean endsValue(List<Token> tokens) {
            if (tokens.isEmpty()) {
                return false;
            }
            Token last = tokens.get(tokens.size() - 1);
            return switch (last.kind) {
                case NUMBER, STRING, NAME, REGEX -> true;
                case OPERATOR -> last.text.equals(")") || last.text.equals("]");
                default -> false;
            };
        }

        /** Reads {@code /pattern/flags} from {@code start}; returns where it ends. */
        private static int regex(String text, int start, List<Token> tokens) {
            StringBuilder pattern = new StringBuilder();
            int i = start + 1;
            boolean inClass = false;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (c == '\\' && i + 1 < text.length()) {
                    pattern.append(c).append(text.charAt(i + 1));
                    i += 2;
                    continue;
                }
                if (c == '[') {
                    inClass = true;
                } else if (c == ']') {
                    inClass = false;
                } else if (c == '/' && !inClass) {
                    break;
                }
                pattern.append(c);
                i++;
            }
            if (i >= text.length()) {
                throw new BasesException("unclosed regular expression at " + (start + 1) + " in: " + text);
            }
            i++;
            int flagsStart = i;
            while (i < text.length() && Character.isLetter(text.charAt(i))) {
                i++;
            }
            String flags = text.substring(flagsStart, i);
            int javaFlags = 0;
            if (flags.contains("i")) {
                javaFlags |= Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
            }
            if (flags.contains("m")) {
                javaFlags |= Pattern.MULTILINE;
            }
            if (flags.contains("s")) {
                javaFlags |= Pattern.DOTALL;
            }
            try {
                Regex regex = new Regex(Pattern.compile(pattern.toString(), javaFlags), flags.contains("g"));
                tokens.add(new Token(Kind.REGEX, text.substring(start, i), regex, start));
            } catch (PatternSyntaxException e) {
                throw new BasesException("bad regular expression at " + (start + 1) + " in: " + text);
            }
            return i;
        }
    }
}
