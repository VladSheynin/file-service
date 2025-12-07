package ru.otp.fileservice.dto;

/**
 * Типизированное представление файла в хранилище.
 */
public record StoredFileInfo(
        String id,
        String objectName,
        long size,
        String uploadDate // может быть null, если дата не нужна
) {
}