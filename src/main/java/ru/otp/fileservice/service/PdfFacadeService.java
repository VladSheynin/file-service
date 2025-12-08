package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.PdfMetadata;
import ru.otp.fileservice.dto.PdfPageRange;
import ru.otp.fileservice.dto.PdfUploadResult;

import java.util.Objects;

/**
 * Фасад оркестрации операций работы с PDF документами.
 * <p>
 * Инкапсулирует:
 * <ul>
 *     <li>загрузку и анализ метаданных PDF (количество страниц);</li>
 *     <li>извлечение диапазона страниц со сразу же отдачей потоком;</li>
 *     <li>сохранение диапазона страниц как нового PDF в хранилище с распознаваемым именем.</li>
 * </ul>
 * Контроллер работает только с этим фасадом, не зная о {@link PdfUploadService},
 * {@link PdfAnalysisService}, {@link PdfExtractionService} по отдельности.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PdfFacadeService {

    private final PdfUploadService uploadService;
    private final PdfAnalysisService analysisService;
    private final PdfExtractionService extractionService;

    /**
     * Выполняет полный цикл загрузки и анализа PDF:
     * загрузка → анализ метаданных → возврат результата с количеством страниц.
     *
     * @param file входной PDF файл
     * @return DTO с safeId, оригинальным именем, размером и количеством страниц
     */
    @NonNull
    public PdfUploadResult uploadAndAnalyze(@NonNull MultipartFile file) {
        // Шаг 1: загрузка с валидацией и генерацией safeId
        String safeId = uploadService.upload(file);

        // Шаг 2: анализ PDF и получение метаданных
        PdfMetadata metadata = analysisService.analyze(safeId);

        // Шаг 3: сборка полного результата
        String originalFilename = Objects.requireNonNull(
                file.getOriginalFilename(),
                "Filename is required"
        );

        log.info("PDF uploaded and analyzed: id='{}', filename='{}', pages={}",
                safeId, originalFilename, metadata.totalPages());

        return new PdfUploadResult(
                safeId,
                originalFilename,
                file.getSize(),
                metadata.totalPages()
        );
    }

    /**
     * Возвращает количество страниц в PDF по его идентификатору.
     *
     * @param pdfId идентификатор PDF файла
     * @return количество страниц (целое число > 0)
     */
    public int getPageCount(@NonNull String pdfId) {
        PdfMetadata metadata = analysisService.analyze(pdfId);
        log.debug("Page count for '{}': {}", pdfId, metadata.totalPages());
        return metadata.totalPages();
    }

    /**
     * Извлекает диапазон страниц и отдаёт его как поток для скачивания.
     * <p>
     * Поддерживает как диапазоны (1-5), так и единичные страницы (передать start==end).
     * Весь диапазон загружается в памяти.
     *
     * @param sourceId идентификатор исходного PDF
     * @param start    первая страница (1-based)
     * @param end      последняя страница (1-based, inclusive)
     * @return готовый ресурс для HTTP‑скачивания
     */
    @NonNull
    public InputStreamResource downloadPages(@NonNull String sourceId,
                                             int start,
                                             int end) {
        log.info("Downloading pages {}-{} from PDF '{}'", start, end, sourceId);
        return extractionService.extractPagesDirect(sourceId, start, end);
    }

    /**
     * Сохраняет выбранный диапазон страниц как новый PDF в хранилище.
     * <p>
     * Новый файл сохраняется в ту же директорию с распознаваемым именем:
     * {@code {sourceId}_pages_{start}-{end}--{uuid}}.
     *
     * @param sourceId      идентификатор исходного PDF
     * @param start         первая страница (1-based)
     * @param end           последняя страница (1-based, inclusive)
     * @return DTO с информацией о сохранённом файле (ID, имя, количество страниц)
     */
    @NonNull
    public PdfPageRange savePages(@NonNull String sourceId,
                                  int start,
                                  int end) {
        log.info("Saving pages {}-{} from PDF '{}' as new file", start, end, sourceId);

        // Извлекаем новый PDF и сохраняем его в хранилище
        String newId = extractionService.extractPages(sourceId, start, end);

        // Генерируем понятное имя файла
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
     * Генерирует человекочитаемое имя для нового PDF с извлечёнными страницами.
     * <p>
     * Пример: {@code report_pages_1-5--a1b2c3d4.pdf}
     *
     * @param sourceId идентификатор исходного PDF
     * @param start    первая страница
     * @param end      последняя страница
     * @return отформатированное имя файла
     */
    private String generateDisplayName(@NonNull String sourceId,
                                       int start,
                                       int end) {
        return String.format("%s_pages_%d-%d.pdf", sourceId, start, end);
    }
}
