package com.quizgame.service;

import com.quizgame.entity.Question;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates server-side hints, 50:50 eliminations, and audience poll distributions
 * without exposing full answers.
 */
@Component
public class LifelineHintBuilder {

    private static final List<String> ALL_LABELS = List.of("A", "B", "C", "D");

    private final SecureRandom random = new SecureRandom();

    /**
     * For compound/multi-word answers (>= 2 words): reveals 1-2 characters in a masked pattern.
     * For single-word answers: returns practical contextual hint + letter count.
     */
    public String buildHintDisplay(Question question) {
        String rawAnswer = question.getPrimaryAnswer() == null ? "" : question.getPrimaryAnswer().trim();
        String nfc = Normalizer.normalize(rawAnswer, Normalizer.Form.NFC);
        String[] words = nfc.isEmpty() ? new String[0] : nfc.split("\\s+");

        if (words.length >= 2) {
            return buildMaskedCompoundHint(words);
        }

        int letterCount = nfc.replaceAll("\\s+", "").codePointCount(0, nfc.replaceAll("\\s+", "").length());
        String hintText = question.getHintText();
        if (hintText != null && !hintText.isBlank()) {
            return hintText.trim() + " (" + letterCount + " chữ cái)";
        }
        String firstChar = nfc.isEmpty() ? "" : new String(Character.toChars(nfc.codePointAt(0))).toUpperCase(Locale.ROOT);
        return letterCount + " chữ cái, bắt đầu bằng \"" + firstChar + "\"";
    }

    private String buildMaskedCompoundHint(String[] words) {
        List<String> maskedWords = new ArrayList<>();
        int revealed = 0;
        for (String word : words) {
            int[] cps = word.codePoints().toArray();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cps.length; i++) {
                if (i > 0) {
                    sb.append(' ');
                }
                if (i == 0 && revealed < 2) {
                    sb.append(new String(Character.toChars(cps[i])));
                    revealed++;
                } else {
                    sb.append('_');
                }
            }
            maskedWords.add(sb.toString());
        }
        return "Gợi ý chữ: " + String.join("   ", maskedWords);
    }

    /**
     * Returns 2 wrong choice labels to eliminate for 50:50.
     */
    public List<String> pickTwoWrongLabels(String correctLabel) {
        String upperCorrect = correctLabel == null ? "" : correctLabel.trim().toUpperCase(Locale.ROOT);
        List<String> wrong = new ArrayList<>();
        for (String label : ALL_LABELS) {
            if (!label.equals(upperCorrect)) {
                wrong.add(label);
            }
        }
        Collections.shuffle(wrong, random);
        return wrong.subList(0, Math.min(2, wrong.size()));
    }

    /**
     * Generates a simulated audience poll skewed toward the correct choice (55%-70%).
     */
    public Map<String, Integer> buildAudiencePoll(String correctLabel) {
        String upperCorrect = correctLabel == null ? "A" : correctLabel.trim().toUpperCase(Locale.ROOT);
        int correctPct = 55 + random.nextInt(16);
        int remaining = 100 - correctPct;

        List<String> wrong = new ArrayList<>();
        for (String label : ALL_LABELS) {
            if (!label.equals(upperCorrect)) {
                wrong.add(label);
            }
        }

        int w1 = random.nextInt(remaining + 1);
        int w2 = random.nextInt(remaining - w1 + 1);
        int w3 = remaining - w1 - w2;
        int[] wrongPcts = {w1, w2, w3};

        Map<String, Integer> poll = new LinkedHashMap<>();
        int wi = 0;
        for (String label : ALL_LABELS) {
            if (label.equals(upperCorrect)) {
                poll.put(label, correctPct);
            } else {
                poll.put(label, wrongPcts[wi++]);
            }
        }
        return poll;
    }

    public String serializePoll(Map<String, Integer> poll) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : poll.entrySet()) {
            parts.add(e.getKey() + ":" + e.getValue());
        }
        return String.join(",", parts);
    }

    public Map<String, Integer> parsePoll(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        Map<String, Integer> poll = new LinkedHashMap<>();
        for (String part : raw.split(",")) {
            String[] kv = part.split(":");
            if (kv.length == 2) {
                poll.put(kv[0].trim(), Integer.parseInt(kv[1].trim()));
            }
        }
        return poll;
    }
}
