package com.textsearch.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic text preprocessing pipeline shared identically between document indexing
 * and search query parsing to guarantee query-index consistency.
 *
 * <p>Pipeline stages:
 * 1. Unicode normalization (NFKC)
 * 2. Case normalization (Locale.ROOT lowercase)
 * 3. Tokenization & punctuation stripping ([\p{L}\p{N}]+)
 * 4. Configurable stop-word removal
 * 5. Optional lightweight English stemming
 */
public class TextPreprocessor {
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Set<String> DEFAULT_STOP_WORDS = loadDefaultStopWords();

    private volatile boolean removeStopWords;
    private volatile boolean enableStemming;
    private final Set<String> stopWords;

    public TextPreprocessor() {
        this(false, false);
    }

    public TextPreprocessor(boolean removeStopWords, boolean enableStemming) {
        this.removeStopWords = removeStopWords;
        this.enableStemming = enableStemming;
        this.stopWords = new HashSet<>(DEFAULT_STOP_WORDS);
    }

    private static Set<String> loadDefaultStopWords() {
        Set<String> set = new HashSet<>();
        try (InputStream in = TextPreprocessor.class.getResourceAsStream("/stopwords/english_stopwords.txt")) {
            if (in != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim().toLowerCase(Locale.ROOT);
                        if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                            set.add(trimmed);
                        }
                    }
                }
            }
        } catch (IOException ignored) {
        }
        if (set.isEmpty()) {
            set.addAll(List.of("a", "an", "and", "are", "as", "at", "be", "by", "for", "from",
                    "has", "he", "in", "is", "it", "its", "of", "on", "that", "the", "to", "was", "were", "will", "with"));
        }
        return set;
    }

    public boolean isRemoveStopWords() {
        return removeStopWords;
    }

    public void setRemoveStopWords(boolean removeStopWords) {
        this.removeStopWords = removeStopWords;
    }

    public boolean isEnableStemming() {
        return enableStemming;
    }

    public void setEnableStemming(boolean enableStemming) {
        this.enableStemming = enableStemming;
    }

    /**
     * Full preprocessing pipeline for indexing and keyword search.
     */
    public List<String> process(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = normalizeText(text);
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            String token = matcher.group();
            if (removeStopWords && stopWords.contains(token)) {
                continue;
            }
            if (enableStemming) {
                token = stem(token);
            }
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    /**
     * Tokenizes without stop-word removal or stemming (used for exact word counts and raw token lookup).
     */
    public List<String> rawTokens(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = normalizeText(text);
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    /**
     * Normalizes Unicode (NFKC) and folds case using Locale.ROOT.
     */
    public static String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        String nfkc = Normalizer.isNormalized(text, Normalizer.Form.NFKC)
                ? text
                : Normalizer.normalize(text, Normalizer.Form.NFKC);
        return nfkc.toLowerCase(Locale.ROOT);
    }

    /**
     * Normalizes text and collapses whitespace runs into single spaces for exact phrase matching.
     */
    public static String normalizeForPhrase(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        return WHITESPACE_PATTERN.matcher(normalizeText(text).trim()).replaceAll(" ");
    }

    /**
     * Conservative English suffix stemmer preserving short technical terms.
     */
    public static String stem(String word) {
        if (word == null || word.length() <= 3) {
            return word == null ? "" : word;
        }
        String w = word;
        if (w.endsWith("ies") && w.length() > 4) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.endsWith("sses") && w.length() > 5) {
            w = w.substring(0, w.length() - 2);
        } else if (w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes") || w.endsWith("zes")) {
            if (w.length() > 4) {
                w = w.substring(0, w.length() - 2);
            }
        } else if (w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is") && w.length() > 3) {
            w = w.substring(0, w.length() - 1);
        }

        if (w.endsWith("ational") && w.length() > 8) {
            w = w.substring(0, w.length() - 5) + "e";
        } else if (w.endsWith("ization") && w.length() > 8) {
            w = w.substring(0, w.length() - 5) + "e";
        } else if (w.endsWith("ation") && w.length() > 6) {
            w = w.substring(0, w.length() - 5) + "e";
        } else if (w.endsWith("iveness") && w.length() > 8) {
            w = w.substring(0, w.length() - 4);
        } else if (w.endsWith("fulness") && w.length() > 8) {
            w = w.substring(0, w.length() - 4);
        } else if (w.endsWith("ment") && w.length() > 6) {
            w = w.substring(0, w.length() - 4);
        } else if (w.endsWith("ness") && w.length() > 6) {
            w = w.substring(0, w.length() - 4);
        } else if (w.endsWith("ingly") && w.length() > 6) {
            w = w.substring(0, w.length() - 5);
        } else if (w.endsWith("edly") && w.length() > 5) {
            w = w.substring(0, w.length() - 4);
        } else if (w.endsWith("ing") && w.length() > 5) {
            String base = w.substring(0, w.length() - 3);
            if (hasDoubleConsonant(base)) {
                base = base.substring(0, base.length() - 1);
            }
            w = base;
        } else if (w.endsWith("ed") && w.length() > 4) {
            String base = w.substring(0, w.length() - 2);
            if (hasDoubleConsonant(base)) {
                base = base.substring(0, base.length() - 1);
            }
            w = base;
        } else if (w.endsWith("ly") && w.length() > 4) {
            w = w.substring(0, w.length() - 2);
        }
        return w;
    }

    private static boolean hasDoubleConsonant(String s) {
        if (s.length() < 2) {
            return false;
        }
        char last = s.charAt(s.length() - 1);
        char prev = s.charAt(s.length() - 2);
        return last == prev && "aeiouy".indexOf(last) < 0;
    }
}
