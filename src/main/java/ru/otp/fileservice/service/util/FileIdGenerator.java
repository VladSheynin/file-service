package ru.otp.fileservice.service.util;

import org.springframework.lang.NonNull;
import ru.otp.fileservice.service.storage.strategy.DatedPrefixKeyStrategy;

/**
 * Генератор безопасных идентификаторов файлов для хранения в MinIO/S3.
 *
 * <p><b>Требования к ID:</b></p>
 * <ul>
 *   <li>Длина: 32 символа (UUID без дефисов)</li>
 *   <li>Безопасен для файловой системы (без / \ : * ? " &lt; &gt; |)</li>
 *   <li>Уникален в рамках бакета</li>
 *   <li>Детерминирован (одинаковый input → одинаковый ID)</li>
 * </ul>
 *
 * <p><b>Использование:</b></p>
 * <pre>{@code
 * String safeId = fileIdGenerator.generate("invoice-2025.pdf");
 * // Результат: "a1b2c3d4e5f67890123456789abcdef0" (UUIDv5)
 * }</pre>
 *
 * <p>Предотвращает коллизии имен и обеспечивает безопасность хранения.</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see DatedPrefixKeyStrategy для формирования полных путей
 */
public interface FileIdGenerator {

    /**
     * Генерирует безопасный уникальный ID на основе оригинального имени файла.
     *
     * @param originalFilename исходное имя файла из HTTP запроса
     *   (например, "invoice №123.pdf", "документ.docx")
     * @return 32-символьный безопасный ID (hex UUID без дефисов)
     * @throws IllegalArgumentException если filename пустой или null
     * @throws NullPointerException если originalFilename равен null
     *
     * <p><b>Примеры:</b></p>
     * <pre>
     * "invoice.pdf" → "a1b2c3d4e5f67890123456789abcdef0"
     * "Фото 123.jpg" → "f1e2d3c4b5a69870123456789abcdef1"
     * </pre>
     */
    @NonNull
    String generate(@NonNull String originalFilename);
}
