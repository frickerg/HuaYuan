package io.mugen.huayuan.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Forward maximum matching: at each position, take the longest dictionary entry that matches.
 * Anything else becomes a token with no entry (punctuation, unknown text).
 */
public final class Segmenter {

    public record Token(String text, String kind) {
        // kind: WORD, NAME, PUNCT, UNKNOWN
    }

    private static final Pattern PUNCT = Pattern.compile("[\\p{P}\\s]+");

    private final Map<String, String> dictionary; // text -> WORD or NAME
    private final int maxLength;

    public Segmenter(Map<String, String> dictionary) {
        this.dictionary = dictionary;
        this.maxLength = dictionary.keySet().stream().mapToInt(String::length).max().orElse(1);
    }

    public List<Token> segment(String text) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            String match = null;
            for (int len = Math.min(maxLength, text.length() - i); len > 0; len--) {
                String candidate = text.substring(i, i + len);
                if (dictionary.containsKey(candidate)) {
                    match = candidate;
                    break;
                }
            }
            if (match != null) {
                tokens.add(new Token(match, dictionary.get(match)));
                i += match.length();
            } else {
                String ch = text.substring(i, i + 1);
                tokens.add(new Token(ch, PUNCT.matcher(ch).matches() ? "PUNCT" : "UNKNOWN"));
                i++;
            }
        }
        return tokens;
    }
}
