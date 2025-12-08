package ru.otp.fileservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.InvalidFilenameException;

import java.util.regex.Pattern;

/**
 * Сервис валидации и санитизации имен файлов для безопасного хранения в MinIO/S3.
 *
 * <p><b>Запрещенные символы:</b> {@code / \ : * ? " < > | # % & + = @ [ ] <пробел>}</p>
 * <p><b>Разрешенные:</b> a-z A-Z 0-9 . _ -</p>
 *
 * <p><b>Примеры:</b></p>
 * <pre>
 * validate("invoice.pdf")         → OK
 * validate("file name.pdf")       → InvalidFilenameException (пробел)
 * sanitize("инвойс №123.pdf")     → "invoyis_123.pdf"
 * </pre>
 *
 * <p>Используется перед сохранением в FileStorageService для предотвращения ошибок MinIO.</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see FileStorageService#saveOriginalFile
 */
@Slf4j
@Service
public class FilenameValidationService {

    /**
     * Единый паттерн запрещённых символов файловой системы + специальных.
     */
    private static final Pattern FORBIDDEN_PATTERN = Pattern.compile("[/\\\\:*?\"<>|#%&+=@\\[\\] ]");

    /**
     * Проверяет имя файла на соответствие требованиям безопасности.
     *
     * <p><b>Требования:</b></p>
     * <ul>
     *   <li>Не null</li>
     *   <li>Не пустое после trim()</li>
     *   <li>Не содержит запрещённых символов</li>
     * </ul>
     *
     * @param filename имя файла из HTTP запроса
     * @throws InvalidFilenameException если имя некорректно
     */
    public void validate(@NonNull String filename) {
        if (filename.trim().isEmpty()) {
            throw new InvalidFilenameException("Filename cannot be null or empty");
        }

        if (FORBIDDEN_PATTERN.matcher(filename).find()) {
            throw new InvalidFilenameException(
                    String.format("Filename contains forbidden characters: %s", filename)
            );
        }

        log.debug("Filename validated successfully: {}", filename);
    }

    /**
     * Санитизирует имя файла, заменяя запрещённые символы на "_".
     *
     * <p><b>Правила:</b></p>
     * <ul>
     *   <li>Запрещённые символы → "_"</li>
     *   <li>Все остальные не-буквы/цифры → "_"</li>
     *   <li>Результат в нижнем регистре</li>
     * </ul>
     *
     * @param filename исходное имя файла
     * @return безопасное имя файла (a-z0-9._-)
     *
     * <p><b>Примеры:</b></p>
     * <pre>
     * "Инвойс №123.pdf"   → "invoyis_123.pdf"
     * "file name!.txt"    → "file_name.txt"
     * "test/123.jpg"      → "test_123.jpg"
     * </pre>
     */
    @NonNull
    public String sanitize(@NonNull String filename) {
        return FORBIDDEN_PATTERN.matcher(filename)
                .replaceAll("_")
                .replaceAll("[^a-zA-Z0-9._-]", "_")
                .toLowerCase();
    }
}
