package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.PdfPageRange;
import ru.otp.fileservice.dto.PdfUploadResult;
import ru.otp.fileservice.service.PdfFacadeService;

/**
 * REST‑контроллер для работы с PDF документами.
 * <p>
 * Отвечает ТОЛЬКО за:
 * <ul>
 *     <li>загрузку и анализ PDF (получение количества страниц);</li>
 *     <li>скачивание диапазона страниц как файла;</li>
 *     <li>сохранение диапазона страниц как нового PDF.</li>
 * </ul>
 * Вся бизнес‑логика инкапсулирована в {@link PdfFacadeService}.
 */
@RestController
@RequestMapping("/api/pdf")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "PDF", description = "Операции с PDF документами (загрузка, анализ, извлечение страниц)")
public class PdfController {

    /**
     * Фасад операций работы с PDF.
     */
    private final PdfFacadeService pdfFacadeService;

    /**
     * Загружает PDF файл, анализирует его метаданные и возвращает информацию.
     *
     * @param file входной PDF файл
     * @return результат загрузки с количеством страниц
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Загрузить и проанализировать PDF",
            description = "Принимает PDF файл, сохраняет его, анализирует метаданные и возвращает количество страниц."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "PDF успешно загружен и проанализирован",
                    content = @Content(schema = @Schema(implementation = PdfUploadResult.class))
            ),
            @ApiResponse(responseCode = "400", description = "Некорректный файл")
    })
    public ResponseEntity<PdfUploadResult> uploadAndAnalyze(
            @Parameter(description = "PDF файл для загрузки", required = true)
            @RequestPart("file") MultipartFile file
    ) {
        PdfUploadResult result = pdfFacadeService.uploadAndAnalyze(file);
        return ResponseEntity.ok(result);
    }

    /**
     * Возвращает количество страниц в PDF без загрузки файла повторно.
     *
     * @param pdfId идентификатор PDF
     * @return объект с количеством страниц
     */
    @GetMapping("/{pdfId}/page-count")
    @Operation(summary = "Получить количество страниц в PDF")
    @ApiResponse(
            responseCode = "200",
            description = "Количество страниц успешно получено",
            content = @Content(schema = @Schema(
                    type = "object",
                    example = "{\"pageCount\": 42}"
            ))
    )
    public ResponseEntity<?> getPageCount(
            @Parameter(description = "ID загруженного PDF", required = true)
            @PathVariable String pdfId
    ) {
        int pageCount = pdfFacadeService.getPageCount(pdfId);
        return ResponseEntity.ok().body(
                new PageCountResponse(pageCount)
        );
    }

    /**
     * Скачивает диапазон страниц PDF как готовый файл.
     * <p>
     * Поддерживает как диапазоны (GET .../download/pdf123/1-5),
     * так и единичные страницы (GET .../download/pdf123/3-3).
     *
     * @param pdfId идентификатор исходного PDF
     * @param start первая страница (1-based)
     * @param end   последняя страница (1-based, inclusive)
     * @return HTTP ответ с потоком PDF
     */
    @GetMapping("/{pdfId}/download/{start}-{end}")
    @Operation(
            summary = "Скачать диапазон страниц PDF",
            description = "Извлекает страницы из PDF и отдаёт как файл для скачивания. Поддерживает единичные страницы (start == end)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Страницы успешно скачаны"),
            @ApiResponse(responseCode = "400", description = "Некорректный диапазон страниц"),
            @ApiResponse(responseCode = "404", description = "PDF не найден")
    })
    public ResponseEntity<InputStreamResource> downloadPages(
            @Parameter(description = "ID PDF", required = true)
            @PathVariable String pdfId,
            @Parameter(description = "Первая страница (1-based)", required = true)
            @PathVariable int start,
            @Parameter(description = "Последняя страница (1-based, inclusive)", required = true)
            @PathVariable int end
    ) {
        InputStreamResource resource = pdfFacadeService.downloadPages(pdfId, start, end);

        String filename = generateDownloadFilename(pdfId, start, end);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    /**
     * Сохраняет диапазон страниц как новый PDF файл в хранилище.
     * <p>
     * Новый файл сохраняется в ту же директорию с распознаваемым именем,
     * например: {@code report_pages_1-5--a1b2c3d4.pdf}
     *
     * @param pdfId идентификатор исходного PDF
     * @param start первая страница (1-based)
     * @param end   последняя страница (1-based, inclusive)
     * @return информация о сохранённом файле
     */
    @PostMapping("/{pdfId}/save-pages/{start}-{end}")
    @Operation(
            summary = "Сохранить диапазон страниц как новый PDF",
            description = "Извлекает страницы из PDF и сохраняет их как новый файл в хранилище с распознаваемым именем."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Страницы успешно сохранены",
                    content = @Content(schema = @Schema(implementation = PdfPageRange.class))
            ),
            @ApiResponse(responseCode = "400", description = "Некорректный диапазон"),
            @ApiResponse(responseCode = "404", description = "PDF не найден")
    })
    public ResponseEntity<PdfPageRange> savePages(
            @Parameter(description = "ID исходного PDF", required = true)
            @PathVariable String pdfId,
            @Parameter(description = "Первая страница (1-based)", required = true)
            @PathVariable int start,
            @Parameter(description = "Последняя страница (1-based, inclusive)", required = true)
            @PathVariable int end
    ) {
        PdfPageRange result = pdfFacadeService.savePages(pdfId, start, end);
        log.info("Pages saved: {}", result);
        return ResponseEntity.ok(result);
    }

    /**
     * Генерирует имя для скачиваемого файла.
     */
    private String generateDownloadFilename(String pdfId, int start, int end) {
        if (start == end) {
            return String.format("%s_page_%d.pdf", pdfId, start);
        }
        return String.format("%s_pages_%d-%d.pdf", pdfId, start, end);
    }

    /**
     * DTO для ответа на запрос количества страниц.
     */
    public record PageCountResponse(int pageCount) {
    }
}
