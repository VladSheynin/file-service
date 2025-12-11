package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.exception.InvalidPageRangeException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Сервис извлечения страниц из PDF документов.
 * <p>
 * Отвечает только за работу с PDFBox (чтение документа, копирование страниц,
 * формирование нового PDF) и взаимодействие с {@link FileStorageService}.
 * Не содержит HTTP‑логики и не управляет контроллерами.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfExtractionService {

    /**
     * Подпапка файлового хранилища, в которой лежат PDF документы.
     */
    @Value("${file-service.default-subfolder:pdfs}")
    private String defaultSubfolder;

    private final FileStorageService storage;
    private final FileIdGenerator idGenerator;

    /**
     * Извлекает диапазон страниц из исходного PDF и сохраняет его как новый PDF файл
     * в файловом хранилище.
     *
     * @param sourceId идентификатор исходного PDF
     * @param start    первая страница (1-based)
     * @param end      последняя страница (1-based, inclusive)
     * @return идентификатор нового PDF с извлечёнными страницами
     *
     * @throws FileNotFoundException     если исходный PDF не найден в хранилище
     * @throws InvalidPageRangeException если диапазон страниц некорректен
     * @throws PdfProcessingException    при ошибках PDFBox или IO
     */
    @NonNull
    public String extractPages(@NonNull String sourceId, int start, int end) {
        try (InputStream is = storage.getFileAsStream(sourceId, defaultSubfolder);
             PDDocument src = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument dst = new PDDocument()
        ) {
            validateRange(start, end, src.getNumberOfPages());

            for (int i = start - 1; i < end; i++) {
                PDPage page = src.getPage(i);
                dst.addPage(page);
            }

            String newId = idGenerator.generate(
                    sourceId + "_pages_" + start + "-" + end
            );

            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                dst.save(baos);
                storage.saveFileFromBytes(baos.toByteArray(), defaultSubfolder, newId);
            }

            log.info("✅ Extracted pages {}-{} from '{}' → '{}'",
                    start, end, sourceId, newId);
            return newId;

        } catch (FileNotFoundException e) {
            // даём GlobalExceptionHandler вернуть 404 FILE_NOT_FOUND
            log.info("Source PDF not found for extraction: id='{}'", sourceId);
            throw e;
        } catch (InvalidPageRangeException e) {
            // бизнес‑ошибка, маппится в 400 INVALID_PAGE_RANGE
            log.warn("Invalid page range {}-{} for '{}': {}",
                    start, end, sourceId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("❌ Failed to extract pages {}-{} from '{}'",
                    start, end, sourceId, e);
            throw new PdfProcessingException(
                    "Failed to extract pages " + start + "-" + end + " from " + sourceId,
                    e
            );
        }
    }

    /**
     * Извлекает диапазон страниц и возвращает его как поток для HTTP‑скачивания.
     * <p>
     * Весь диапазон загружается в память, поэтому рекомендуется ограничивать
     * количество страниц (например, до 50) на уровне контроллера/конфигурации.
     *
     * @param sourceId идентификатор исходного PDF
     * @param start    первая страница (1-based)
     * @param end      последняя страница (1-based, inclusive)
     * @return ресурс, готовый для передачи в {@code ResponseEntity}
     *
     * @throws FileNotFoundException     если исходный PDF не найден в хранилище
     * @throws InvalidPageRangeException если диапазон страниц некорректен
     * @throws PdfProcessingException    при ошибках PDFBox или IO
     */
    @NonNull
    public InputStreamResource extractPagesDirect(@NonNull String sourceId,
                                                  int start,
                                                  int end) {
        try (InputStream is = storage.getFileAsStream(sourceId, defaultSubfolder);
             PDDocument src = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument dst = new PDDocument()
        ) {
            validateRange(start, end, src.getNumberOfPages());

            for (int i = start - 1; i < end; i++) {
                dst.addPage(src.getPage(i));
            }

            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                dst.save(baos);
                log.debug("Stream prepared: pages {}-{} from '{}' ({} bytes)",
                        start, end, sourceId, baos.size());
                return new InputStreamResource(new ByteArrayInputStream(baos.toByteArray()));
            }

        } catch (FileNotFoundException e) {
            log.info("Source PDF not found for direct streaming: id='{}'", sourceId);
            throw e;
        } catch (InvalidPageRangeException e) {
            log.warn("Invalid page range {}-{} for '{}': {}",
                    start, end, sourceId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("❌ Failed to stream pages {}-{} from '{}'",
                    start, end, sourceId, e);
            throw new PdfProcessingException(
                    "Failed to stream pages " + start + "-" + end + " from " + sourceId,
                    e
            );
        }
    }

    /**
     * Валидация диапазона страниц (1-based indexing).
     *
     * @param start          первая страница (1-based)
     * @param end            последняя страница (1-based, inclusive)
     * @param totalPageCount общее количество страниц в документе
     *
     * @throws InvalidPageRangeException если диапазон выходит за пределы документа
     *                                   или имеет некорректный порядок
     */
    private void validateRange(int start, int end, int totalPageCount) {
        if (start < 1 || end < 1 || start > end || end > totalPageCount) {
            throw new InvalidPageRangeException(
                    "Invalid page range: " + start + "-" + end +
                            ", total pages = " + totalPageCount
            );
        }
    }
}
