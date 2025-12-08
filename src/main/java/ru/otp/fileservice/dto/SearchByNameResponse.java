package ru.otp.fileservice.dto;

import java.util.List;

/**
 * Ответ на поиск файлов по части имени.
 * Возвращается эндпоинтом {@code GET /api/files/search/name}.
 */
public record SearchByNameResponse(
        String namePart,
        int totalCount,
        List<StoredFileInfo> files
) {}
