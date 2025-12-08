package ru.otp.fileservice.dto;

/**
 * Результат загрузки PDF файла с ключевыми метаданными.
 *
 * <h3>📦 Содержит информацию о загруженном PDF:</h3>
 * <ul>
 *   <li>{@code id} — уникальный идентификатор в хранилище (safeId)</li>
 *   <li>{@code originalFilename} — исходное имя файла от пользователя</li>
 *   <li>{@code size} — размер файла в байтах</li>
 *   <li>{@code totalPages} — количество страниц PDF</li>
 * </ul>
 *
 * <h3>🎯 Использование</h3>
 * <pre>{@code
 * // После успешной загрузки
 * PdfUploadResult result = pdfFacade.uploadAndAnalyze(file);
 * System.out.println("Uploaded PDF: " + result.id()
 *    + ", Pages: " + result.totalPages());
 * }</pre>
 *
 * <h3>📈 JSON представление</h3>
 * <pre>{@code
 * {
 *   "id": "invoice_pdf--a1b2c3d4",
 *   "originalFilename": "invoice.pdf",
 *   "size": 1234567,
 *   "totalPages": 42
 * }
 * }</pre>
 *
 * <h3>🔧 Технические особенности</h3>
 * <ul>
 *   <li>Немутируемый record, thread-safe и легковесный</li>
 *   <li>Полностью совместим с Jackson/JSON сериализацией</li>
 * </ul>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @param id уникальный идентификатор PDF (safeId)
 * @param originalFilename исходное имя файла
 * @param size размер файла в байтах
 * @param totalPages количество страниц PDF
 */
public record PdfUploadResult(
        String id,
        String originalFilename,
        long size,
        int totalPages
) {}
