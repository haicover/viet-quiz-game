package com.quizgame.service;

import org.junit.jupiter.api.Test;

import java.text.Normalizer;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerNormalizerTest {

    private final AnswerNormalizer normalizer = new AnswerNormalizer();

    @Test
    void normalizesUnicodeNfcWhitespaceAndCase() {
        String nfd = Normalizer.normalize("  KiÊn   TrÌ  ", Normalizer.Form.NFD);
        String nfc = "kiên trì";

        assertThat(normalizer.normalize(nfd)).isEqualTo(nfc);
    }

    @Test
    void preservesVietnameseDiacritics() {
        assertThat(normalizer.normalize("má")).isNotEqualTo(normalizer.normalize("ma"));
        assertThat(normalizer.normalize("sáng")).isNotEqualTo(normalizer.normalize("sang"));
    }

    @Test
    void unifiesOaOeUyTonePlacementAtSyllableEnd() {
        assertThat(normalizer.normalize("hòa bình")).isEqualTo(normalizer.normalize("hoà bình"));
        assertThat(normalizer.normalize("họa sĩ")).isEqualTo(normalizer.normalize("hoạ sĩ"));
        assertThat(normalizer.normalize("mạnh khỏe")).isEqualTo(normalizer.normalize("mạnh khoẻ"));
        assertThat(normalizer.normalize("tùy ý")).isEqualTo(normalizer.normalize("tuỳ ý"));
        assertThat(normalizer.normalize("thúy kiều")).isEqualTo(normalizer.normalize("thuý kiều"));
        assertThat(normalizer.normalize("chìa khóa")).isEqualTo(normalizer.normalize("chìa khoá"));
    }

    @Test
    void doesNotAlterToneWhenOaOeUyFollowedByConsonant() {
        assertThat(normalizer.normalize("hoàn thành")).isEqualTo("hoàn thành");
        assertThat(normalizer.normalize("toán học")).isEqualTo("toán học");
        assertThat(normalizer.normalize("nguyên vẹn")).isEqualTo("nguyên vẹn");
    }
}
