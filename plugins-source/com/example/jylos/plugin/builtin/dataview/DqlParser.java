package com.example.jylos.plugin.builtin.dataview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.example.jylos.plugin.builtin.dataview.DqlLexer.Token;
import com.example.jylos.plugin.builtin.dataview.DqlLexer.Type;

/**
 * Recursive-descent parser for the query language.
 *
 * <p>Grammar (clauses may appear in any order after the projection):</p>
 * <pre>
 * query   := ('TABLE' ['WITHOUT' 'ID'] columns? | 'LIST' ['WITHOUT' 'ID'] expr? | 'TASK') clause*
 * clause  := 'FROM' source | 'WHERE' expr | 'SORT' sortKey (',' sortKey)*
 *          | 'GROUP' 'BY' expr ['AS' name] | 'FLATTEN' expr ['AS' name] | 'LIMIT' number
 * source  := sourceAnd ('or' sourceAnd)*
 * expr    := or | and | comparison | additive | multiplicative | unary | postfix | primary
 * </pre>
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.5.1
 */
final class DqlParser {

    /** Words that end a projection or expression because they open the next clause. */
    private static final Set<String> CLAUSE_KEYWORDS = Set.of(
            "from", "where", "sort", "group", "flatten", "limit");

    private final String source;
    private final List<Token> tokens;
    private int index;

    private DqlParser(String source) {
        this.source = source == null ? "" : source;
        this.tokens = DqlLexer.tokenize(this.source);
    }

    static Ast.Query parse(String source) {
        DqlParser parser = new DqlParser(source);
        Ast.Query query = parser.parseQuery();
        parser.expectEnd();
        return query;
    }

    /** Parses a standalone expression, used by inline {@code `= expr`} queries. */
    static Ast.Expr parseExpression(String source) {
        DqlParser parser = new DqlParser(source);
        Ast.Expr expression = parser.expression();
        parser.expectEnd();
        return expression;
    }

    // ── Query ────────────────────────────────────────────────────────────────

    private Ast.Query parseQuery() {
        Ast.Kind kind = parseKind();
        boolean withoutId = false;
        if (peek().isKeyword("without")) {
            advance();
            expectKeyword("id");
            withoutId = true;
        }

        List<Ast.Column> columns = new ArrayList<>();
        if (kind == Ast.Kind.TABLE) {
            columns.addAll(parseColumns());
        } else if (kind == Ast.Kind.CALENDAR) {
            if (atClauseBoundary()) {
                throw new DqlException("CALENDAR needs the date to place each note on, as in CALENDAR file.cday");
            }
            int start = peek().position();
            Ast.Expr expression = expression();
            columns.add(new Ast.Column(expression, sourceSince(start)));
        } else if (kind == Ast.Kind.LIST && !atClauseBoundary()) {
            int start = peek().position();
            Ast.Expr expression = expression();
            columns.add(new Ast.Column(expression, sourceSince(start)));
        }

        Ast.Source source = new Ast.AllPages();
        List<Ast.Expr> filters = new ArrayList<>();
        List<Ast.SortBy> sorts = new ArrayList<>();
        List<Ast.Column> flattens = new ArrayList<>();
        Ast.Expr groupBy = null;
        String groupName = "key";
        Integer limit = null;

        while (peek().type() != Type.EOF) {
            Token token = peek();
            if (token.isKeyword("from")) {
                advance();
                source = parseSource();
            } else if (token.isKeyword("where")) {
                advance();
                filters.add(expression());
            } else if (token.isKeyword("sort")) {
                advance();
                sorts.addAll(parseSorts());
            } else if (token.isKeyword("group")) {
                advance();
                expectKeyword("by");
                groupBy = expression();
                if (peek().isKeyword("as")) {
                    advance();
                    groupName = parseAliasName();
                }
            } else if (token.isKeyword("flatten")) {
                advance();
                int start = peek().position();
                Ast.Expr expression = expression();
                String name = sourceSince(start);
                if (peek().isKeyword("as")) {
                    advance();
                    name = parseAliasName();
                }
                flattens.add(new Ast.Column(expression, name));
            } else if (token.isKeyword("limit")) {
                advance();
                Token number = expect(Type.NUMBER, "a number after LIMIT");
                limit = (int) Double.parseDouble(number.text());
            } else {
                throw new DqlException("Unexpected '" + token.text() + "' — expected a clause "
                        + "(FROM, WHERE, SORT, GROUP BY, FLATTEN, LIMIT)");
            }
        }

        return new Ast.Query(kind, withoutId, columns, source, filters, sorts,
                groupBy, groupName, flattens, limit);
    }

    private Ast.Kind parseKind() {
        Token token = peek();
        if (token.type() != Type.IDENT) {
            throw new DqlException("A query must start with TABLE, LIST, TASK or CALENDAR");
        }
        return switch (token.text().toLowerCase(Locale.ROOT)) {
            case "table" -> {
                advance();
                yield Ast.Kind.TABLE;
            }
            case "list" -> {
                advance();
                yield Ast.Kind.LIST;
            }
            case "task" -> {
                advance();
                yield Ast.Kind.TASK;
            }
            case "calendar" -> {
                advance();
                yield Ast.Kind.CALENDAR;
            }
            default -> throw new DqlException(
                    "Unknown query type '" + token.text() + "' — expected TABLE, LIST, TASK or CALENDAR");
        };
    }

    private List<Ast.Column> parseColumns() {
        List<Ast.Column> columns = new ArrayList<>();
        if (atClauseBoundary()) {
            return columns;
        }
        while (true) {
            int start = peek().position();
            Ast.Expr expression = expression();
            String header = sourceSince(start);
            if (peek().isKeyword("as")) {
                advance();
                header = parseAliasName();
            }
            columns.add(new Ast.Column(expression, header));
            if (peek().isOperator(",")) {
                advance();
                continue;
            }
            return columns;
        }
    }

    private List<Ast.SortBy> parseSorts() {
        List<Ast.SortBy> sorts = new ArrayList<>();
        while (true) {
            Ast.Expr expression = expression();
            boolean ascending = true;
            if (peek().isKeyword("asc") || peek().isKeyword("ascending")) {
                advance();
            } else if (peek().isKeyword("desc") || peek().isKeyword("descending")) {
                advance();
                ascending = false;
            }
            sorts.add(new Ast.SortBy(expression, ascending));
            if (peek().isOperator(",")) {
                advance();
                continue;
            }
            return sorts;
        }
    }

    private String parseAliasName() {
        Token token = peek();
        if (token.type() == Type.STRING || token.type() == Type.IDENT) {
            advance();
            return token.text();
        }
        throw new DqlException("Expected a name after AS");
    }

    /**
     * Default column header: the expression as written, from {@code start} to the last token
     * read, so {@code file.name} reads as "file.name" and {@code (a + 4)} as "(a + 4)".
     */
    private String sourceSince(int start) {
        int end = index > 0 ? tokens.get(index - 1).end() : start;
        return source.substring(start, Math.max(start, end)).trim();
    }

    private boolean atClauseBoundary() {
        Token token = peek();
        return token.type() == Type.EOF
                || (token.type() == Type.IDENT && CLAUSE_KEYWORDS.contains(token.text().toLowerCase(Locale.ROOT)));
    }

    // ── FROM sources ─────────────────────────────────────────────────────────

    /**
     * {@code and} and {@code or} (also {@code &}, {@code |}, {@code &&}, {@code ||}) bind
     * equally and read left to right, as in Dataview: {@code #a or #b and #c} is
     * {@code (#a or #b) and #c}.
     */
    private Ast.Source parseSource() {
        Ast.Source left = parseSourceUnary();
        while (true) {
            String operator = booleanOperator(peek());
            if (operator == null) {
                return left;
            }
            advance();
            left = new Ast.BinarySource(operator, left, parseSourceUnary());
        }
    }

    /** {@code "and"} or {@code "or"} when the token joins two conditions, else {@code null}. */
    private static String booleanOperator(Token token) {
        if (token.isKeyword("and") || token.isOperator("&&") || token.isOperator("&")) {
            return "and";
        }
        if (token.isKeyword("or") || token.isOperator("||") || token.isOperator("|")) {
            return "or";
        }
        return null;
    }

    private Ast.Source parseSourceUnary() {
        if (peek().isOperator("-") || peek().isOperator("!") || peek().isKeyword("not")) {
            advance();
            return new Ast.NotSource(parseSourceUnary());
        }
        return parseSourcePrimary();
    }

    private Ast.Source parseSourcePrimary() {
        Token token = peek();
        if (token.type() == Type.TAG) {
            advance();
            return new Ast.TagSource(token.text());
        }
        if (token.type() == Type.STRING) {
            advance();
            return new Ast.FolderSource(token.text());
        }
        if (token.type() == Type.LINK) {
            advance();
            return new Ast.IncomingLinks(bareTarget(token.text()));
        }
        if (token.isKeyword("csv") && tokens.get(Math.min(index + 1, tokens.size() - 1)).isOperator("(")) {
            advance();
            expectOperator("(");
            Token path = expect(Type.STRING, "a \"file path\" inside csv()");
            expectOperator(")");
            return new Ast.CsvSource(path.text());
        }
        if (token.isKeyword("outgoing") || token.isKeyword("incoming")) {
            boolean outgoing = token.isKeyword("outgoing");
            advance();
            expectOperator("(");
            Token link = expect(Type.LINK, "a [[link]] inside " + (outgoing ? "outgoing()" : "incoming()"));
            expectOperator(")");
            String target = bareTarget(link.text());
            return outgoing ? new Ast.OutgoingLinks(target) : new Ast.IncomingLinks(target);
        }
        if (token.isOperator("(")) {
            advance();
            Ast.Source inner = parseSource();
            expectOperator(")");
            return inner;
        }
        throw new DqlException("Invalid FROM source near '" + token.text()
                + "' — expected #tag, \"folder\", [[link]], outgoing([[link]]) or csv(\"file.csv\")");
    }

    private static String bareTarget(String linkText) {
        return linkText.split("\\|", 2)[0].split("#", 2)[0].trim();
    }

    // ── Expressions ──────────────────────────────────────────────────────────

    private Ast.Expr expression() {
        return booleans();
    }

    /** As in FROM: {@code and} and {@code or} bind equally, left to right. */
    private Ast.Expr booleans() {
        Ast.Expr left = comparison();
        while (true) {
            String operator = booleanOperator(peek());
            if (operator == null) {
                return left;
            }
            advance();
            left = new Ast.Binary(operator, left, comparison());
        }
    }

    private Ast.Expr comparison() {
        Ast.Expr left = additive();
        while (true) {
            Token token = peek();
            String operator = null;
            if (token.type() == Type.OPERATOR) {
                switch (token.text()) {
                    case "=", "==" -> operator = "=";
                    case "!=", "<>" -> operator = "!=";
                    case ">", ">=", "<", "<=" -> operator = token.text();
                    default -> operator = null;
                }
            }
            if (operator == null) {
                return left;
            }
            advance();
            left = new Ast.Binary(operator, left, additive());
        }
    }

    private Ast.Expr additive() {
        Ast.Expr left = multiplicative();
        while (peek().isOperator("+") || peek().isOperator("-")) {
            String operator = advance().text();
            left = new Ast.Binary(operator, left, multiplicative());
        }
        return left;
    }

    private Ast.Expr multiplicative() {
        Ast.Expr left = unary();
        while (peek().isOperator("*") || peek().isOperator("/") || peek().isOperator("%")) {
            String operator = advance().text();
            left = new Ast.Binary(operator, left, unary());
        }
        return left;
    }

    private Ast.Expr unary() {
        Token token = peek();
        if (token.isOperator("-")) {
            advance();
            return new Ast.Unary("-", unary());
        }
        if (token.isOperator("!") || token.isKeyword("not")) {
            advance();
            return new Ast.Unary("!", unary());
        }
        return postfix();
    }

    private Ast.Expr postfix() {
        Ast.Expr target = primary();
        while (true) {
            Token token = peek();
            if (token.isOperator(".")) {
                advance();
                Token name = peek();
                if (name.type() != Type.IDENT && name.type() != Type.STRING) {
                    throw new DqlException("Expected a field name after '.'");
                }
                advance();
                target = new Ast.FieldAccess(target, name.text());
            } else if (token.isOperator("[")) {
                advance();
                Ast.Expr index = expression();
                expectOperator("]");
                target = new Ast.IndexAccess(target, index);
            } else if (token.isOperator("(")) {
                advance();
                target = new Ast.Invoke(target, arguments());
            } else {
                return target;
            }
        }
    }

    private Ast.Expr primary() {
        Token token = peek();
        switch (token.type()) {
            case NUMBER -> {
                advance();
                return new Ast.Literal(Double.parseDouble(token.text()));
            }
            case STRING -> {
                advance();
                return new Ast.Literal(token.text());
            }
            case LINK, EMBED -> {
                advance();
                return new Ast.Literal(Link.parse(token.text(), token.type() == Type.EMBED));
            }
            case TAG -> {
                advance();
                return new Ast.Literal(token.text());
            }
            case DATE -> {
                advance();
                return new Ast.Call("date", List.of(new Ast.Literal(token.text())));
            }
            case DURATION -> {
                advance();
                return new Ast.Call("dur", List.of(new Ast.Literal(token.text())));
            }
            case IDENT -> {
                return identifierExpression();
            }
            case OPERATOR -> {
                if (token.isOperator("(")) {
                    Ast.Expr lambda = lambdaOrNull();
                    if (lambda != null) {
                        return lambda;
                    }
                    advance();
                    Ast.Expr inner = expression();
                    expectOperator(")");
                    return inner;
                }
                if (token.isOperator("[")) {
                    return listLiteral();
                }
                if (token.isOperator("{")) {
                    return objectLiteral();
                }
                throw new DqlException("Unexpected '" + token.text() + "' in expression");
            }
            default -> throw new DqlException("Unexpected end of query");
        }
    }

    private Ast.Expr identifierExpression() {
        Token token = advance();
        String name = token.text();
        String lower = name.toLowerCase(Locale.ROOT);

        if ("true".equals(lower) || "false".equals(lower)) {
            return new Ast.Literal(Boolean.parseBoolean(lower));
        }
        if ("null".equals(lower)) {
            return new Ast.Literal(null);
        }
        if (peek().isOperator("(")) {
            advance();
            return new Ast.Call(lower, arguments());
        }
        return new Ast.Variable(name);
    }

    /** The arguments of a call, after its {@code (}, through the closing {@code )}. */
    private List<Ast.Expr> arguments() {
        List<Ast.Expr> arguments = new ArrayList<>();
        if (!peek().isOperator(")")) {
            while (true) {
                arguments.add(expression());
                if (peek().isOperator(",")) {
                    advance();
                    continue;
                }
                break;
            }
        }
        expectOperator(")");
        return arguments;
    }

    /**
     * {@code (a, b) => body} at a {@code (}, or {@code null} with nothing consumed when the
     * parenthesis opens an ordinary expression instead.
     */
    private Ast.Expr lambdaOrNull() {
        int start = index;
        advance();
        List<String> parameters = new ArrayList<>();
        if (!peek().isOperator(")")) {
            while (peek().type() == Type.IDENT) {
                parameters.add(advance().text());
                if (!peek().isOperator(",")) {
                    break;
                }
                advance();
            }
        }
        if (peek().isOperator(")") && tokens.get(Math.min(index + 1, tokens.size() - 1)).isOperator("=>")) {
            advance();
            advance();
            return new Ast.Lambda(parameters, expression());
        }
        index = start;
        return null;
    }

    private Ast.Expr listLiteral() {
        expectOperator("[");
        List<Ast.Expr> elements = new ArrayList<>();
        if (!peek().isOperator("]")) {
            while (true) {
                elements.add(expression());
                if (peek().isOperator(",")) {
                    advance();
                    continue;
                }
                break;
            }
        }
        expectOperator("]");
        return new Ast.ListLiteral(elements);
    }

    private Ast.Expr objectLiteral() {
        expectOperator("{");
        Map<String, Ast.Expr> entries = new LinkedHashMap<>();
        if (!peek().isOperator("}")) {
            while (true) {
                Token key = peek();
                if (key.type() != Type.IDENT && key.type() != Type.STRING) {
                    throw new DqlException("Expected a key in object literal");
                }
                advance();
                expectOperator(":");
                entries.put(key.text(), expression());
                if (peek().isOperator(",")) {
                    advance();
                    continue;
                }
                break;
            }
        }
        expectOperator("}");
        return new Ast.ObjectLiteral(entries);
    }

    // ── Token helpers ────────────────────────────────────────────────────────

    private Token peek() {
        return tokens.get(Math.min(index, tokens.size() - 1));
    }

    private Token advance() {
        Token token = peek();
        if (index < tokens.size() - 1) {
            index++;
        }
        return token;
    }

    private Token expect(Type type, String description) {
        Token token = peek();
        if (token.type() != type) {
            throw new DqlException("Expected " + description + " but found '" + token.text() + "'");
        }
        return advance();
    }

    private void expectOperator(String operator) {
        if (!peek().isOperator(operator)) {
            throw new DqlException("Expected '" + operator + "' but found '" + peek().text() + "'");
        }
        advance();
    }

    private void expectKeyword(String keyword) {
        if (!peek().isKeyword(keyword)) {
            throw new DqlException("Expected '" + keyword.toUpperCase(Locale.ROOT)
                    + "' but found '" + peek().text() + "'");
        }
        advance();
    }

    private void expectEnd() {
        if (peek().type() != Type.EOF) {
            throw new DqlException("Unexpected trailing input: '" + peek().text() + "'");
        }
    }
}
