package ru.otp.fileservice.service.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.PdfMetadata;
import ru.otp.fileservice.dto.PdfPageRange;
import ru.otp.fileservice.dto.PdfUploadResult;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.service.storage.FileUploadService;
import ru.otp.fileservice.service.pdf.PdfAnalysisService;
import ru.otp.fileservice.service.pdf.PdfExtractionService;

import java.util.Objects;

/**
 * Фасад оркестрации операций работы с PDF документами.
 * <p>
 * Использует:
 * <ul>
 *   <li>{@link FileUploadService} – сохранение PDF в MinIO;</li>
 *   <li>{@link PdfAnalysisService} – анализ метаданных (количество страниц и т.п.);</li>
 *   <li>{@link PdfExtractionService} – извлечение страниц в новый PDF или поток.</li>
 * </ul>
 * В качестве идентификатора PDF используется {@code id} (safeId/objectName), возвращаемый UploadResponse.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PdfFacadeService {

    private final FileUploadService fileUploadService;
    private final PdfAnalysisService analysisService;
    private final PdfExtractionService extractionService;

    /**
     * Загружает PDF в файловое хранилище и возвращает результат с метаданными.
     *
     * @param file      PDF‑файл
     * @param subfolder логическая подпапка в бакете
     * @return результат загрузки PDF (id, оригинальное имя, размер, totalPages)
     */
    @NonNull
    public PdfUploadResult upload(@NonNull MultipartFile file,
                                  @NonNull String subfolder) {
        Objects.requireNonNull(file, "file must not be null");
        Objects.requireNonNull(subfolder, "subfolder must not be null");

        log.info("Uploading PDF '{}' to subfolder '{}'", file.getOriginalFilename(), subfolder);

        // Сохраняем файл через общий файловый сервис
        UploadResponse upload = fileUploadService.storeFile(file, subfolder);

        // Анализируем сохранённый PDF по его идентификатору (upload.id())
        PdfMetadata metadata = analysisService.analyze(upload.id());

        PdfUploadResult result = new PdfUploadResult(
                upload.id(),                // идентификатор PDF (safeId / object key)
                upload.originalFilename(),  // исходное имя файла
                upload.size(),              // размер в байтах
                metadata.totalPages()       // количество страниц
        );

        log.info("PDF uploaded: id='{}', totalPages={}", result.id(), result.totalPages());

        return result;
    }

    /**
     * Возвращает количество страниц в PDF по идентификатору.
     *
     * @param id идентификатор PDF (тот же, что вернул upload)
     * @return количество страниц
     */
    public int getPageCount(@NonNull String id) {
        Objects.requireNonNull(id, "id must not be null");

        log.info("Getting page count for PDF '{}'", id);
        PdfMetadata metadata = analysisService.analyze(id);
        return metadata.totalPages();
    }

    /**
     * Скачивает диапазон страниц PDF как поток.
     * Поддерживает как диапазоны (1-5), так и единичные страницы (start == end).
     *
     * @param id    идентификатор исходного PDF
     * @param start первая страница (1-based)
     * @param end   последняя страница (1-based, inclusive)
     * @return ресурс для HTTP‑скачивания
     */
    @NonNull
    public InputStreamResource downloadPages(@NonNull String id, int start, int end) {
        Objects.requireNonNull(id, "id must not be null");

        log.info("Downloading pages {}-{} from PDF '{}'", start, end, id);
        return extractionService.extractPagesDirect(id, start, end);
    }

    /**
     * Сохраняет выбранный диапазон страниц как новый PDF в хранилище.
     *
     * @param sourceId идентификатор исходного PDF
     * @param start    первая страница (1-based)
     * @param end      последняя страница (1-based, inclusive)
     * @return DTO с информацией о сохранённом файле (id нового PDF, displayName, pages)
     */
    @NonNull
    public PdfPageRange savePages(@NonNull String sourceId, int start, int end) {
        Objects.requireNonNull(sourceId, "sourceId must not be null");

        log.info("Saving pages {}-{} from PDF '{}' as new file", start, end, sourceId);

        // Извлекаем новый PDF и сохраняем его в хранилище; получаем id нового PDF
        String newId = extractionService.extractPages(sourceId, start, end);

        String displayName = generateDisplayName(sourceId, start, end);
        int pageCount = end - start + 1;

        log.info("Pages saved as new PDF: id='{}', displayName='{}', pages={}",
                newId, displayName, pageCount);

        return new PdfPageRange(
                newId,
                displayName,
                start,
                end,
                pageCount
        );
    }

    /**
     * Формирует человекочитаемое имя для нового PDF.
     * Пример: {@code invoice_pdf--a1b2c3d4_pages_1-5.pdf}
     */
    @NonNull
    private String generateDisplayName(@NonNull String sourceId, int start, int end) {
        return String.format("%s_pages_%d-%d.pdf", sourceId, start, end);
    }
}
