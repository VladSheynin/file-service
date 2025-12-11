package ru.otp.fileservice.dto;

import ru.otp.fileservice.service.pdf.PdfAnalysisService;

/**
 * Метаданные PDF документа (извлечённые из PDDocument).
 *
 * <h3>📊 Назначение</h3>
 * <p>Лёгкий контейнер для результатов анализа PDFBox:</p>
 * <ul>
 *   <li>{@code safeId} — ключ в MinIO хранилище</li>
 *   <li>{@code totalPages} — точное количество страниц</li>
 * </ul>
 *
 * <h3>🔗 Потребители</h3>
 * <pre>{@code
 * // 1. После загрузки PDF
 * PdfUploadResult result = pdfFacade.uploadAndAnalyze(file);
 * int pages = result.totalPages();  // ← из PdfMetadata
 *
 * // 2. Проверка перед извлечением
 * if (metadata.totalPages() > 100) {
 *     throw new TooManyPagesException();
 * }
 * }</pre>
 *
 * <h3>⚡ Performance</h3>
 * <ul>
 *   <li>Размер: 24 байта (2 int + String reference)</li>
 *   <li>Иммутабельность: 100% thread-safe</li>
 *   <li>Сериализация: Jackson record support</li>
 * </ul>
 *
 * <h3>📈 JSON представление (Spring Boot 17+)</h3>
 * <pre>{@code
 * {
 *   "safeId": "invoice_pdf--a1b2c3d4",
 *   "totalPages": 42
 * }
 * }</pre>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see PdfAnalysisService#analyze(String) источник данных
 * @see PdfUploadResult используется в результате загрузки
 * @param safeId уникальный идентификатор в MinIO (pdfs/yyyy-MM-dd/...)
 * @param totalPages количество страниц (document.getNumberOfPages())
 */
public record PdfMetadata(
        String safeId,
        int totalPages
) {

    /**
     * Быстрая проверка на "большой" документ.
     *
     * @return true если документ > 50 страниц (типичная граница для web)
     */
    public boolean isLargeDocument() {
        return totalPages > 50;
    }

    /**
     * Проверка пригодности для извлечения страниц.
     *
     * @param maxPages максимальное допустимое количество
     * @return true если totalPages ≤ maxPages
     */
    public boolean canExtractPages(int maxPages) {
        return totalPages <= maxPages;
    }
}
