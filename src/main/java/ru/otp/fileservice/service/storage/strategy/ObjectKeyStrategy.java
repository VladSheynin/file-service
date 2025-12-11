package ru.otp.fileservice.service.storage.strategy;

import org.springframework.lang.NonNull;
import ru.otp.fileservice.service.storage.FileRetrievalService;
import ru.otp.fileservice.service.storage.FileUploadService;

import java.time.LocalDate;

/**
 * Стратегия формирования ключей (objectName) для объектов MinIO/S3.
 *
 * <p><b>Форматы путей:</b></p>
 * <ul>
 *   <li>Dated: {@code subfolder/yyyy-MM-dd/id}</li>
 *   <li>Legacy: {@code subfolder/id}</li>
 * </ul>
 *
 * <p><b>Примеры:</b></p>
 * <pre>
 * buildDated("raw", "abc123", 2025-12-08)  → "raw/2025-12-08/abc123"
 * buildLegacy("raw", "abc123")             → "raw/abc123"
 * </pre>
 *
 * <p>Используется в {@link FileUploadService} и {@link FileRetrievalService}.</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 */
public interface ObjectKeyStrategy {

    /**
     * Формирует путь с датным префиксом для новых файлов.
     *
     * <p>Шаблон: {@code subfolder/yyyy-MM-dd/id}</p>
     *
     * @param subfolder подпапка бакета ("raw", "processed")
     * @param id уникальный идентификатор файла (UUID без дефисов)
     * @param date дата для группировки файлов
     * @return полный путь объекта в бакете
     * @throws NullPointerException если любой параметр null
     */
    @NonNull
    String buildDated(@NonNull String subfolder, @NonNull String id, @NonNull LocalDate date);

    /**
     * Формирует legacy путь без даты для обратной совместимости.
     *
     * <p>Шаблон: {@code subfolder/id}</p>
     * <p>Используется как fallback в {@link FileRetrievalService#getFileAsStream}.</p>
     *
     * @param subfolder подпапка бакета
     * @param id идентификатор файла
     * @return legacy путь объекта
     * @throws NullPointerException если любой параметр null
     */
    @NonNull
    String buildLegacy(@NonNull String subfolder, @NonNull String id);
}
