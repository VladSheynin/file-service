package ru.otp.fileservice.service.pdf;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.dto.PdfMetadata;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.service.storage.FileStorageService;

import java.io.InputStream;

/**
 * Сервис анализа метаданных PDF‑документов (только чтение).
 *
 * <p>Отвечает за:</p>
 * <ul>
 *   <li>получение PDF по идентификатору из файлового хранилища;</li>
 *   <li>проверку базовой корректности структуры PDF;</li>
 *   <li>определение общего количества страниц документа.</li>
 * </ul>
 *
 * <p>Не выполняет:</p>
 * <ul>
 *   <li>загрузку/сохранение PDF в хранилище;</li>
 *   <li>поиск файлов и работу с путями/подпапками;</li>
 *   <li>извлечение, модификацию или сжатие страниц.</li>
 * </ul>
 *
 * <p>Работает поверх абстракции {@link FileStorageService} и не зависит от конкретной реализации
 * хранения (MinIO, S3 и т.п.). Для разбора PDF используется библиотека PDFBox.</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfAnalysisService {

    /**
     * Поддиректория, в которой по умолчанию ожидаются PDF‑файлы.
     * Значение может быть переопределено через конфигурацию приложения.
     */
    @Value("${file-service.default-subfolder:pdfs}")
    private String defaultSubfolder;

    /**
     * Сервис файлового хранилища, используемый для получения потоков PDF.
     */
    private final FileStorageService storage;

    /**
     * Анализирует структуру PDF и возвращает метаданные с количеством страниц.
     *
     * <p>Алгоритм работы:</p>
     * <ol>
     *   <li>получение потока PDF по {@code safeId} и {@code defaultSubfolder} из {@link FileStorageService};</li>
     *   <li>загрузка документа через PDFBox {@link Loader#loadPDF(org.apache.pdfbox.io.RandomAccessRead)};</li>
     *   <li>вычисление количества страниц методом {@code document.getNumberOfPages()};</li>
     *   <li>закрытие всех ресурсов в блоке try‑with‑resources.</li>
     * </ol>
     *
     * <p>Метод предназначен для лёгкой проверки корректности PDF и получения информации
     * о количестве страниц перед последующей обработкой (извлечение, сжатие и т.п.).</p>
     *
     * @param safeId уникальный идентификатор PDF в хранилище
     * @return объект {@link PdfMetadata} с идентификатором и общим количеством страниц
     * @throws PdfNotFoundException если PDF не найден, повреждён или недоступен для чтения
     */
    @NonNull
    public PdfMetadata analyze(@NonNull String safeId) {
        try (InputStream pdfStream = storage.getFileAsStream(safeId, defaultSubfolder);
             var document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(pdfStream))) {

            int totalPages = document.getNumberOfPages();

            log.debug("PDF analyzed: {} → {} pages", safeId, totalPages);
            return new PdfMetadata(safeId, totalPages);

        } catch (Exception e) {
            log.error("Failed to analyze PDF metadata: {}", safeId, e);
            throw new PdfNotFoundException("PDF not found or corrupted: " + safeId);
        }
    }

    /**
     * Возвращает общее количество страниц в PDF‑документе.
     *
     * <p>Является удобной обёрткой над {@link #analyze(String)} для случаев,
     * когда требуется только число страниц без дополнительных метаданных.</p>
     *
     * @param safeId уникальный идентификатор PDF в хранилище
     * @return точное количество страниц документа
     * @throws PdfNotFoundException если PDF не найден, повреждён или недоступен для чтения
     */
    public int getTotalPages(@NonNull String safeId) {
        return analyze(safeId).totalPages();
    }
}
