package com.quizgame.dto;

import java.util.List;

public record CsvImportResponse(
        int importedCount,
        int skippedCount,
        List<String> errors
) {
}
