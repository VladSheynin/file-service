package ru.otp.fileservice.dto;

/**
 * Ответ на запрос загрузки файла в хранилище.
 * Возвращается эндпоинтом {@code POST /api/files}.
 */
public record UploadResponse(
        String id,
        String originalFilename,
        long size,
        String subfolder
) {}