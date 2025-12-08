package ru.otp.fileservice.dto;

import java.util.List;

/**
 * Ответ на поиск файлов по дате (yyyy-MM-dd).
 * Возвращается эндпоинтом {@code GET /api/files/search/day}.
 */
public record SearchByDayResponse(
        String date,
        int totalCount,
        List<StoredFileInfo> files
) {}
