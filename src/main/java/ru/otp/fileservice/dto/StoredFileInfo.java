package ru.otp.fileservice.dto;

/**
 * Детальная информация о файле, сохранённом в MinIO.
 * Используется сервисами работы с хранилищем для передачи метаданных
 * (идентификатор, путь объекта, размер и дата загрузки).
 *
 * @param id         уникальный идентификатор файла в хранилище
 * @param objectName полный путь объекта в MinIO (например, subfolder/yyyy-MM-dd/id)
 * @param size       размер файла в байтах
 * @param uploadDate дата загрузки в формате yyyy-MM-dd
 */
public record StoredFileInfo(
        String id,
        String objectName,
        long size,
        String uploadDate
) {}