package ru.otp.fileservice.service.pdf;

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
import ru.otp.fileservice.service.util.FileIdGenerator;
import ru.otp.fileservice.service.storage.FileStorageService;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Сервис извлечения страниц из PDF‑документов.
 *
 * <p>Отвечает за:</p>
 * <ul>
 *   <li>чтение исходного PDF из файлового хранилища;</li>
 *   <li>проверку корректности диапазона страниц;</li>
 *   <li>формирование нового PDF‑документа с выбранными страницами;</li>
 *   <li>сохранение сформированного документа в хранилище или возврат его в виде потока.</li>
 * </ul>
 *
 * <p>Не выполняет:</p>
 * <ul>
 *   <li>управление HTTP‑ответами и контроллерами;</li>
 *   <li>поиск файлов и управление структурами путей в хранилище;</li>
 *   <li>валидацию бизнес‑ограничений (например, максимальное количество страниц для операции).</li>
 * </ul>
 *
 * <p>Работает поверх {@link FileStorageService} и библиотеки PDFBox, не завязан на конкретную
 * реализацию хранилища (MinIO/S3 и т.п.).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfExtractionService {

    /**
     * Подпапка файлового хранилища, в которой по умолчанию расположены PDF‑документы.
     */
    @Value("${file-service.default-subfolder:pdfs}")
    private String defaultSubfolder;

    /**
     * Сервис файлового хранилища для чтения и записи PDF‑файлов.
     */
    private final FileStorageService storage;

    /**
     * Генератор безопасных идентификаторов для новых PDF‑файлов.
     */
    private final FileIdGenerator idGenerator;

    /**
     * Извлекает диапазон страниц из исходного PDF и сохраняет его как новый PDF‑файл
     * в файловом хранилище.
     *
     * <p>Алгоритм работы:</p>
     * <ol>
     *   <li>чтение исходного PDF по {@code sourceId} из {@link FileStorageService};</li>
     *   <li>загрузка документа через PDFBox {@link Loader#loadPDF(org.apache.pdfbox.io.RandomAccessRead)};</li>
     *   <li>валидация диапазона страниц методом {@link #validateRange(int, int, int)};</li>
     *   <li>создание нового {@link PDDocument} и добавление в него выбранных страниц;</li>
     *   <li>сохранение нового документа в байтовый массив и запись в хранилище;</li>
     *   <li>возврат идентификатора нового PDF.</li>
     * </ol>
     *
     * <p>Страницы исходного документа копируются в новый {@link PDDocument}, исходный PDF не изменяется.</p>
     *
     * @param sourceId идентификатор исходного PDF в хранилище
     * @param start    первая страница (нумерация с 1)
     * @param end      последняя страница (нумерация с 1, включительно)
     * @return идентификатор нового PDF с извлечёнными страницами
     *
     * @throws FileNotFoundException     если исходный PDF не найден в хранилище
     * @throws InvalidPageRangeException если диапазон страниц некорректен
     * @throws PdfProcessingException    при ошибках PDFBox или ввода‑вывода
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

            log.info("Extracted pages {}-{} from '{}' into new document '{}'",
                    start, end, sourceId, newId);
            return newId;

        } catch (FileNotFoundException e) {
            log.info("Source PDF not found for extraction: id='{}'", sourceId);
            throw e;
        } catch (InvalidPageRangeException e) {
            log.warn("Invalid page range {}-{} for '{}': {}",
                    start, end, sourceId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("Failed to extract pages {}-{} from '{}'",
                    start, end, sourceId, e);
            throw new PdfProcessingException(
                    "Failed to extract pages " + start + "-" + end + " from " + sourceId,
                    e
            );
        }
    }

    /**
     * Извлекает диапазон страниц и возвращает его как поток для последующей передачи клиенту.
     *
     * <p>Полный диапазон страниц формируется в новый PDF‑документ, который сохраняется
     * в буфер памяти и возвращается в виде {@link InputStreamResource}. Для крупных документов
     * и больших диапазонов страниц рекомендуется ограничивать размер диапазона на уровне
     * контроллера или конфигурации.</p>
     *
     * <p>Страницы исходного документа копируются в новый {@link PDDocument}, исходный PDF не изменяется.</p>
     *
     * @param sourceId идентификатор исходного PDF в хранилище
     * @param start    первая страница (нумерация с 1)
     * @param end      последняя страница (нумерация с 1, включительно)
     * @return ресурс, содержащий новый PDF‑документ с выбранными страницами
     *
     * @throws FileNotFoundException     если исходный PDF не найден в хранилище
     * @throws InvalidPageRangeException если диапазон страниц некорректен
     * @throws PdfProcessingException    при ошибках PDFBox или ввода‑вывода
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
                log.debug("Prepared in‑memory PDF for pages {}-{} from '{}' ({} bytes)",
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
            log.error("Failed to stream pages {}-{} from '{}'",
                    start, end, sourceId, e);
            throw new PdfProcessingException(
                    "Failed to stream pages " + start + "-" + end + " from " + sourceId,
                    e
            );
        }
    }

    /**
     * Проверяет корректность диапазона страниц (1‑based индексация).
     *
     * <p>Диапазон считается некорректным, если:</p>
     * <ul>
     *   <li>{@code start < 1} или {@code end < 1};</li>
     *   <li>{@code start > end};</li>
     *   <li>{@code end > totalPageCount}.</li>
     * </ul>
     *
     * @param start          первая страница (1‑based)
     * @param end            последняя страница (1‑based, включительно)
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
