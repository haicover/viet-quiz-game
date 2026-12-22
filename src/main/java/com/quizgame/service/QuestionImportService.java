package com.quizgame.service;

import com.quizgame.dto.CsvImportResponse;
import com.quizgame.entity.Difficulty;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionAlternative;
import com.quizgame.entity.QuestionChoice;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.VerificationStatus;
import com.quizgame.exception.GameRuleException;
import com.quizgame.repository.QuestionAlternativeRepository;
import com.quizgame.repository.QuestionChoiceRepository;
import com.quizgame.repository.QuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Validates and imports questions from UTF-8 CSV files (both 16-column legacy and
 * 18-column level + hintText format) with strict rules for 4-option multiple choice
 * and mandatory source verification before activation.
 */
@Service
public class QuestionImportService {

    private static final Set<String> VALID_MC_ANSWERS = Set.of("A", "B", "C", "D");

    private final QuestionRepository questionRepository;
    private final QuestionAlternativeRepository alternativeRepository;
    private final QuestionChoiceRepository choiceRepository;
    private final AuditService auditService;
    private final Clock clock;

    public QuestionImportService(
            QuestionRepository questionRepository,
            QuestionAlternativeRepository alternativeRepository,
            QuestionChoiceRepository choiceRepository,
            AuditService auditService,
            Clock clock
    ) {
        this.questionRepository = questionRepository;
        this.alternativeRepository = alternativeRepository;
        this.choiceRepository = choiceRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public CsvImportResponse importCsv(MultipartFile file, String actorUsername) {
        if (file == null || file.isEmpty()) {
            throw new GameRuleException("CSV file must not be empty");
        }

        String rawContent;
        try {
            rawContent = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new GameRuleException("Unable to read uploaded CSV file");
        }

        if (rawContent.startsWith("\uFEFF")) {
            rawContent = rawContent.substring(1);
        }

        List<List<String>> rows = parseCsv(rawContent);
        if (rows.size() < 2) {
            throw new GameRuleException("CSV must include a header row and at least one data row");
        }

        int imported = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        Instant now = Instant.now(clock);

        for (int i = 1; i < rows.size(); i++) {
            int lineNo = i + 1;
            List<String> cols = rows.get(i);
            if (cols.size() == 1 && cols.get(0).isBlank()) {
                continue;
            }
            if ("code".equalsIgnoreCase(cols.get(0).trim())) {
                continue;
            }
            if (cols.size() != 16 && cols.size() != 18) {
                skipped++;
                errors.add("Line " + lineNo + ": expected 16 or 18 columns, found " + cols.size());
                continue;
            }

            try {
                importSingleRow(cols, now);
                imported++;
            } catch (IllegalArgumentException ex) {
                skipped++;
                errors.add("Line " + lineNo + ": " + ex.getMessage());
            }
        }

        auditService.record(
                actorUsername,
                "IMPORT_QUESTIONS_CSV",
                "QUESTION",
                "BATCH",
                "imported=" + imported + ", skipped=" + skipped
        );

        return new CsvImportResponse(imported, skipped, errors);
    }

    private void importSingleRow(List<String> cols, Instant now) {
        boolean extended = cols.size() == 18;
        String code = col(cols, 0);
        String typeRaw = col(cols, 1);
        String content = col(cols, 2);
        String primaryAnswer = col(cols, 3);
        String alternativesRaw = col(cols, 4);
        String choiceA = col(cols, 5);
        String choiceB = col(cols, 6);
        String choiceC = col(cols, 7);
        String choiceD = col(cols, 8);
        String difficultyRaw = col(cols, 9);
        int level = extended ? parseLevel(col(cols, 10)) : 1;
        String sourceInfo = extended ? col(cols, 11) : col(cols, 10);
        String imagePath = extended ? col(cols, 12) : col(cols, 11);
        String imageSource = extended ? col(cols, 13) : col(cols, 12);
        String imageLicense = extended ? col(cols, 14) : col(cols, 13);
        String hintText = extended ? col(cols, 15) : "";
        String explanation = extended ? col(cols, 16) : col(cols, 14);
        String activeRaw = extended ? col(cols, 17) : col(cols, 15);

        if (code.isEmpty() || content.isEmpty() || primaryAnswer.isEmpty() || explanation.isEmpty()) {
            throw new IllegalArgumentException("code, content, primaryAnswer, and explanation are required");
        }
        if (questionRepository.findByCode(code).isPresent()) {
            throw new IllegalArgumentException("duplicate question code '" + code + "'");
        }

        QuestionType type = parseEnum(QuestionType.class, typeRaw, "type");
        Difficulty difficulty = parseEnum(Difficulty.class, difficultyRaw, "difficulty");
        boolean requestedActive = "true".equalsIgnoreCase(activeRaw);

        boolean hasValidSource = !sourceInfo.isEmpty()
                && !"cần kiểm chứng".equalsIgnoreCase(sourceInfo);
        if (requestedActive && !hasValidSource) {
            throw new IllegalArgumentException("cannot activate question without a verified sourceInfo");
        }

        VerificationStatus verificationStatus = hasValidSource
                ? VerificationStatus.VERIFIED
                : VerificationStatus.NEEDS_VERIFICATION;
        boolean effectiveActive = hasValidSource && requestedActive;

        if (type == QuestionType.MULTIPLE_CHOICE) {
            if (choiceA.isEmpty() || choiceB.isEmpty() || choiceC.isEmpty() || choiceD.isEmpty()) {
                throw new IllegalArgumentException("MULTIPLE_CHOICE requires all 4 choices (A, B, C, D)");
            }
            primaryAnswer = primaryAnswer.toUpperCase(Locale.ROOT);
            if (!VALID_MC_ANSWERS.contains(primaryAnswer)) {
                throw new IllegalArgumentException("MULTIPLE_CHOICE primaryAnswer must be A, B, C, or D");
            }
        }

        if (type == QuestionType.IMAGE_GUESS) {
            if (imagePath.isEmpty() || imageSource.isEmpty() || imageLicense.isEmpty()) {
                throw new IllegalArgumentException("IMAGE_GUESS requires imagePath, imageSource, and imageLicense");
            }
        }

        Question saved = questionRepository.save(new Question(
                code,
                type,
                content,
                primaryAnswer,
                difficulty,
                level,
                effectiveActive,
                verificationStatus,
                sourceInfo.isEmpty() ? "cần kiểm chứng" : sourceInfo,
                imagePath.isEmpty() ? null : imagePath,
                imageSource.isEmpty() ? null : imageSource,
                imageLicense.isEmpty() ? null : imageLicense,
                hintText.isEmpty() ? null : hintText,
                explanation,
                now
        ));

        if (!alternativesRaw.isEmpty()) {
            for (String alt : alternativesRaw.split("\\|")) {
                String trimmed = alt.trim();
                if (!trimmed.isEmpty()) {
                    alternativeRepository.save(new QuestionAlternative(saved, trimmed));
                }
            }
        }

        if (type == QuestionType.MULTIPLE_CHOICE) {
            choiceRepository.save(new QuestionChoice(saved, "A", choiceA));
            choiceRepository.save(new QuestionChoice(saved, "B", choiceB));
            choiceRepository.save(new QuestionChoice(saved, "C", choiceC));
            choiceRepository.save(new QuestionChoice(saved, "D", choiceD));
        }
    }

    private int parseLevel(String raw) {
        if (raw == null || raw.isBlank()) {
            return 1;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < 1 || val > 10) {
                throw new IllegalArgumentException("level must be between 1 and 10");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid level '" + raw + "'");
        }
    }

    private String col(List<String> cols, int index) {
        return cols.get(index).trim();
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, String field) {
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException("invalid " + field + " '" + raw + "'");
        }
    }

    static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                } else if (ch == '\r' || ch == '\n') {
                    if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(field.toString());
                    field.setLength(0);
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                } else {
                    field.append(ch);
                }
            }
        }

        if (field.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(field.toString());
            rows.add(currentRow);
        }
        return rows;
    }
}
