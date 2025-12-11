package ru.otp.fileservice.service.storage.strategy;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.lang.NonNull;

/**
 * Реализация стратегии построения ключей объектов в MinIO с использованием датного префикса.
 * <p>
 * Ключ формируется по шаблону: {@code subfolder/yyyy-MM-dd/id}
 * <p>
 * Поддерживается legacy формат без даты: {@code subfolder/id}
 * <p>
 * Используется стандартный формат даты {@code yyyy-MM-dd}.
 *
 * <p><b>Пример:</b> для subfolder="raw", id="12345", date=2025-12-08:
 * <pre>{@code raw/2025-12-08/12345}</pre>
 * <p>Legacy-префикс: <pre>{@code raw/12345}</pre>
 *
 * <p>Данная стратегия позволяет удобно группировать файлы по датам в бакете.
 * Используется в FileStorageService для организации структурированных путей.
 *
 * @author Senior Java Developer
 * @since 1.0
 */
public class DatedPrefixKeyStrategy implements ObjectKeyStrategy {

    /**
     * Форматтер даты для формирования префикса.
     */
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * Строит ключ объекта с датным префиксом.
     *
     * @param subfolder подпапка в бакете (например, "raw", "processed")
     * @param id уникальный идентификатор файла (например, UUID)
     * @param date дата для вставки в путь (используется формат yyyy-MM-dd)
     * @return полный ключ для объекта в MinIO
     * @throws NullPointerException если любой параметр равен null
     */
    @Override
    @NonNull
    public String buildDated(@NonNull String subfolder, @NonNull String id, @NonNull LocalDate date) {
        String datePrefix = date.format(DATE_FMT);
        return subfolder + "/" + datePrefix + "/" + id;
    }

    /**
     * Строит legacy ключ объекта без даты.
     *
     * @param subfolder подпапка в бакете
     * @param id уникальный идентификатор файла
     * @return legacy ключ (без даты)
     * @throws NullPointerException если любой параметр равен null
     */
    @Override
    @NonNull
    public String buildLegacy(@NonNull String subfolder, @NonNull String id) {
        return subfolder + "/" + id;
    }
}
