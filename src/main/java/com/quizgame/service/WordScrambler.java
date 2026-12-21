package com.quizgame.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Shuffles characters of a WORD_ARRANGEMENT answer on the server so the original
 * answer is never transmitted to the client.
 */
@Component
public class WordScrambler {

    private final SecureRandom random = new SecureRandom();

    public String scramble(String answer) {
        if (answer == null || answer.isBlank()) {
            return "";
        }
        String nfc = Normalizer.normalize(answer.trim(), Normalizer.Form.NFC);
        List<String> letters = new ArrayList<>();
        nfc.codePoints()
                .filter(cp -> !Character.isWhitespace(cp))
                .forEach(cp -> letters.add(new String(Character.toChars(cp))));

        if (letters.size() <= 1) {
            return String.join(" ", letters);
        }

        String originalCompact = String.join("", letters);
        for (int attempt = 0; attempt < 10; attempt++) {
            Collections.shuffle(letters, random);
            String candidateCompact = String.join("", letters);
            if (!candidateCompact.equalsIgnoreCase(originalCompact)) {
                break;
            }
        }
        return letters.stream().collect(Collectors.joining(" / "));
    }
}
