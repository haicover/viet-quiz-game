package com.quizgame.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes Vietnamese player and reference answers for fair, consistent comparison.
 */
@Component
public class AnswerNormalizer {

    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");

    // Matches old-style tone placement on oa/oe/uy only when at the end of a syllable.
    private static final Pattern TRAILING_OA_OE_UY = Pattern.compile(
            "(òa|óa|ỏa|õa|ọa|òe|óe|ỏe|õe|ọe|ùy|úy|ủy|ũy|ụy)(?=$|[^\\p{L}])"
    );

    private static final Map<String, String> TONE_REPLACEMENTS = Map.ofEntries(
            Map.entry("òa", "oà"),
            Map.entry("óa", "oá"),
            Map.entry("ỏa", "oả"),
            Map.entry("õa", "oã"),
            Map.entry("ọa", "oạ"),
            Map.entry("òe", "oè"),
            Map.entry("óe", "oé"),
            Map.entry("ỏe", "oẻ"),
            Map.entry("õe", "oẽ"),
            Map.entry("ọe", "oẹ"),
            Map.entry("ùy", "uỳ"),
            Map.entry("úy", "uý"),
            Map.entry("ủy", "uỷ"),
            Map.entry("ũy", "uỹ"),
            Map.entry("ụy", "uỵ")
    );

    /**
     * Applies Unicode NFC, trims and collapses whitespace, lowercases with ROOT locale,
     * preserves Vietnamese diacritics, and unifies syllable-ending oa/oe/uy tone placement.
     */
    public String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
        String collapsed = MULTI_WHITESPACE.matcher(nfc.trim()).replaceAll(" ");
        String lower = collapsed.toLowerCase(Locale.ROOT);

        Matcher matcher = TRAILING_OA_OE_UY.matcher(lower);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String replacement = TONE_REPLACEMENTS.getOrDefault(matcher.group(1), matcher.group(1));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
