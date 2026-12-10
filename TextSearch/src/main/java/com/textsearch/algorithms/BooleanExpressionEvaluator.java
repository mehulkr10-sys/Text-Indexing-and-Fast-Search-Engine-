package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Stack-based Boolean Query Parser and Evaluator supporting:
 * - Operators: AND, OR, NOT
 * - Parentheses: (, ) with arbitrary nesting
 * - Precedence: NOT (unary, highest) > AND > OR
 * - Implicit AND between adjacent terms or closing/opening parentheses (e.g., "java (tree OR graph)")
 *
 * <p>Uses Shunting-Yard algorithm via {@link CustomStack} to convert infix tokens to RPN (postfix),
 * then evaluates RPN using {@link CustomStack} and {@link CustomHashSet} operations.
 *
 * <p>Time Complexity: O(T + K * |D_avg|) where T is number of query tokens and |D_avg| is posting set size.
 * <p>Space Complexity: O(T + |U|) where U is the universe of matching document IDs.
 */
public final class BooleanExpressionEvaluator {

    private enum TokenType {
        TERM, AND, OR, NOT, LPAREN, RPAREN
    }

    private record Token(TokenType type, String value) {
    }

    private BooleanExpressionEvaluator() {
    }

    /**
     * Evaluates a Boolean query against the {@link InvertedIndex}.
     *
     * @param query          Raw user Boolean query
     * @param index          InvertedIndex containing documents and posting lists
     * @param termNormalizer Function normalizing a raw word token using the active TextPreprocessor rules
     * @param extractedTerms Output list populated with positive search terms for ranking & highlighting
     * @return Matching document IDs
     */
    public static CustomHashSet<Long> evaluate(
            String query,
            InvertedIndex index,
            Function<String, List<String>> termNormalizer,
            List<String> extractedTerms
    ) {
        if (query == null || query.isBlank()) {
            return new CustomHashSet<>();
        }
        List<Token> rawTokens = tokenize(query);
        if (rawTokens.isEmpty()) {
            return new CustomHashSet<>();
        }
        List<Token> normalizedTokens = insertImplicitAnd(rawTokens);
        List<Token> rpn = toPostfix(normalizedTokens);
        return evaluatePostfix(rpn, index, termNormalizer, extractedTerms);
    }

    private static List<Token> tokenize(String query) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int n = query.length();
        while (i < n) {
            char c = query.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '(') {
                tokens.add(new Token(TokenType.LPAREN, "("));
                i++;
            } else if (c == ')') {
                tokens.add(new Token(TokenType.RPAREN, ")"));
                i++;
            } else {
                int start = i;
                while (i < n && !Character.isWhitespace(query.charAt(i))
                        && query.charAt(i) != '(' && query.charAt(i) != ')') {
                    i++;
                }
                String word = query.substring(start, i);
                String upper = word.toUpperCase(Locale.ROOT);
                switch (upper) {
                    case "AND", "&&" -> tokens.add(new Token(TokenType.AND, "AND"));
                    case "OR", "||" -> tokens.add(new Token(TokenType.OR, "OR"));
                    case "NOT", "!" -> tokens.add(new Token(TokenType.NOT, "NOT"));
                    default -> tokens.add(new Token(TokenType.TERM, word));
                }
            }
        }
        return tokens;
    }

    private static List<Token> insertImplicitAnd(List<Token> tokens) {
        List<Token> out = new ArrayList<>(tokens.size());
        for (int i = 0; i < tokens.size(); i++) {
            Token cur = tokens.get(i);
            if (i > 0) {
                Token prev = tokens.get(i - 1);
                boolean prevEndsOperand = prev.type() == TokenType.TERM || prev.type() == TokenType.RPAREN;
                boolean curStartsOperand = cur.type() == TokenType.TERM || cur.type() == TokenType.LPAREN || cur.type() == TokenType.NOT;
                if (prevEndsOperand && curStartsOperand) {
                    out.add(new Token(TokenType.AND, "AND"));
                }
            }
            out.add(cur);
        }
        return out;
    }

    private static int precedence(TokenType type) {
        return switch (type) {
            case NOT -> 3;
            case AND -> 2;
            case OR -> 1;
            default -> 0;
        };
    }

    private static boolean isRightAssociative(TokenType type) {
        return type == TokenType.NOT;
    }

    private static boolean isOperator(TokenType type) {
        return type == TokenType.AND || type == TokenType.OR || type == TokenType.NOT;
    }

    private static List<Token> toPostfix(List<Token> tokens) {
        List<Token> output = new ArrayList<>(tokens.size());
        CustomStack<Token> ops = new CustomStack<>();

        for (Token token : tokens) {
            switch (token.type()) {
                case TERM -> output.add(token);
                case NOT, AND, OR -> {
                    while (!ops.isEmpty() && isOperator(ops.peek().type())) {
                        TokenType topType = ops.peek().type();
                        boolean shouldPop = isRightAssociative(token.type())
                                ? precedence(topType) > precedence(token.type())
                                : precedence(topType) >= precedence(token.type());
                        if (shouldPop) {
                            output.add(ops.pop());
                        } else {
                            break;
                        }
                    }
                    ops.push(token);
                }
                case LPAREN -> ops.push(token);
                case RPAREN -> {
                    boolean foundLeft = false;
                    while (!ops.isEmpty()) {
                        Token top = ops.pop();
                        if (top.type() == TokenType.LPAREN) {
                            foundLeft = true;
                            break;
                        }
                        output.add(top);
                    }
                    if (!foundLeft) {
                        throw new IllegalArgumentException("Mismatched closing parenthesis ')' in Boolean query.");
                    }
                }
            }
        }

        while (!ops.isEmpty()) {
            Token top = ops.pop();
            if (top.type() == TokenType.LPAREN || top.type() == TokenType.RPAREN) {
                throw new IllegalArgumentException("Unclosed opening parenthesis '(' in Boolean query.");
            }
            output.add(top);
        }
        return output;
    }

    private static CustomHashSet<Long> evaluatePostfix(
            List<Token> rpn,
            InvertedIndex index,
            Function<String, List<String>> termNormalizer,
            List<String> extractedTerms
    ) {
        CustomStack<CustomHashSet<Long>> evalStack = new CustomStack<>();
        CustomHashSet<Long> universe = index.getAllDocumentIdSet();

        for (Token token : rpn) {
            switch (token.type()) {
                case TERM -> {
                    List<String> normalized = termNormalizer.apply(token.value());
                    CustomHashSet<Long> set = new CustomHashSet<>();
                    if (normalized.isEmpty()) {
                        // Term stripped (e.g. punctuation or stop word); treat as universal if empty? No, empty set unless single stop word.
                        // Using raw lowercase fallback ensures stopword queries like "NOT the" still behave sensibly.
                        String raw = token.value().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
                        if (!raw.isEmpty()) {
                            set = index.getDocumentIdSet(raw);
                            if (extractedTerms != null) {
                                extractedTerms.add(raw);
                            }
                        }
                    } else if (normalized.size() == 1) {
                        String term = normalized.get(0);
                        set = index.getDocumentIdSet(term);
                        if (extractedTerms != null) {
                            extractedTerms.add(term);
                        }
                    } else {
                        // Compound token like "binary-search" -> intersection of parts
                        set = index.getDocumentIdSet(normalized.get(0));
                        if (extractedTerms != null) {
                            extractedTerms.addAll(normalized);
                        }
                        for (int i = 1; i < normalized.size(); i++) {
                            set = CustomHashSet.intersection(set, index.getDocumentIdSet(normalized.get(i)));
                        }
                    }
                    evalStack.push(set);
                }
                case NOT -> {
                    if (evalStack.isEmpty()) {
                        throw new IllegalArgumentException("Operator NOT requires an operand.");
                    }
                    CustomHashSet<Long> operand = evalStack.pop();
                    evalStack.push(CustomHashSet.difference(universe, operand));
                }
                case AND -> {
                    if (evalStack.size() < 2) {
                        throw new IllegalArgumentException("Operator AND requires two operands.");
                    }
                    CustomHashSet<Long> right = evalStack.pop();
                    CustomHashSet<Long> left = evalStack.pop();
                    evalStack.push(CustomHashSet.intersection(left, right));
                }
                case OR -> {
                    if (evalStack.size() < 2) {
                        throw new IllegalArgumentException("Operator OR requires two operands.");
                    }
                    CustomHashSet<Long> right = evalStack.pop();
                    CustomHashSet<Long> left = evalStack.pop();
                    evalStack.push(CustomHashSet.union(left, right));
                }
                default -> throw new IllegalStateException("Unexpected token in RPN: " + token);
            }
        }

        if (evalStack.size() != 1) {
            throw new IllegalArgumentException("Invalid Boolean expression syntax.");
        }
        return evalStack.pop();
    }
}
