package ru.otp.fileservice.dto;

/**
 * Информация о файле в хранилище для списка/поиска.
 * Используется в {@code FileController.listFiles()}, {@code searchByName()},
 * {@code searchByDay()}.
 */
public record FileInfo(
        String id,
        String objectName,
        long size
) {}