package ru.otp.fileservice.port.out;

import org.springframework.core.io.InputStreamResource;

/**
 * Порт (outbound) для операций над страницами PDF.
 * Определяет контракт адаптеров, реализующих извлечение страниц и их потоковую выдачу.
 */
public interface PdfPagePort {

    /**
     * Возвращает количество страниц в PDF-файле.
     *
     * @param fileId идентификатор файла в хранилище
     * @return число страниц
     */
    int getTotalPages(String fileId);

    /**
     * Извлекает одну страницу в отдельный PDF-файл.
     *
     * @param fileId идентификатор исходного PDF
     * @param page   номер страницы (начиная с 1)
     * @return идентификатор нового (извлечённого) PDF-файла
     */
    String extractSinglePage(String fileId, int page);

    /**
     * Извлекает диапазон страниц в отдельный PDF-файл.
     *
     * @param fileId идентификатор исходного PDF
     * @param start  первая страница диапазона (включительно, начиная с 1)
     * @param end    последняя страница диапазона (включительно)
     * @return идентификатор нового (извлечённого) PDF-файла
     */
    String extractPages(String fileId, int start, int end);

    /**
     * Отдаёт одну страницу PDF напрямую в виде потока (inline-ответ).
     *
     * @param fileId идентификатор исходного PDF
     * @param page   номер страницы (начиная с 1)
     * @return ресурс потока с одностраничным PDF
     */
    InputStreamResource extractSinglePageDirect(String fileId, int page);

    /**
     * Отдаёт диапазон страниц PDF напрямую в виде потока (inline-ответ).
     *
     * @param fileId идентификатор исходного PDF
     * @param start  первая страница диапазона (включительно, начиная с 1)
     * @param end    последняя страница диапазона (включительно)
     * @return ресурс потока с PDF, содержащим указанный диапазон страниц
     */
    InputStreamResource extractPagesDirect(String fileId, int start, int end);
}
