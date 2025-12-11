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
 *   <li>загрузку PDF и возврат {@code objectName};</li>
 *   <li>получение количества страниц;</li>
 *   <li>скачивание диапазона страниц;</li>
 *   <li>сохранение диапазона страниц как нового PDF.</li>
 * </ul>
 * Везде используется {@code objectName} как идентификатор PDF.
 */
@RestController
@RequestMapping("/api/pdf")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "PDF API", description = "Операции с PDF документами")
public class PdfController {

    private final PdfFacadeService pdfFacadeService;

/*    @PostMapping("/upload")
    @Operation(summary = "Загрузить PDF",
            description = "Загружает PDF в указанную подпапку и возвращает objectName и метаданные.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "PDF успешно загружен",
                    content = @Content(schema = @Schema(implementation = PdfUploadResult.class))
            ),
            @ApiResponse(responseCode = "400", description = "Некорректный файл"),
            @ApiResponse(responseCode = "500", description = "Ошибка при сохранении PDF")
    })
    public ResponseEntity<PdfUploadResult> uploadPdf(
            @RequestPart("file") MultipartFile file,
            @RequestParam String subfolder
    ) {
        PdfUploadResult result = pdfFacadeService.upload(file, subfolder);
        return ResponseEntity.ok(result);
    }*/

    @GetMapping("/{objectName}/pages")
    @Operation(summary = "Получить количество страниц PDF",
            description = "Возвращает число страниц по objectName PDF.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Количество страниц успешно получено"),
            @ApiResponse(responseCode = "404", description = "PDF не найден")
    })
    public ResponseEntity<Integer> getPageCount(
            @Parameter(description = "Полный идентификатор PDF (objectName)")
            @PathVariable String objectName
    ) {
        int pageCount = pdfFacadeService.getPageCount(objectName);
        return ResponseEntity.ok(pageCount);
    }

    @GetMapping("/{objectName}/download/{start}-{end}")
    @Operation(
            summary = "Скачать диапазон страниц PDF",
            description = "Извлекает страницы из PDF и отдаёт как файл для скачивания. " +
                    "Поддерживает единичные страницы (start == end)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Страницы успешно скачаны"),
            @ApiResponse(responseCode = "400", description = "Некорректный диапазон страниц"),
            @ApiResponse(responseCode = "404", description = "PDF не найден")
    })
    public ResponseEntity<InputStreamResource> downloadPages(
            @Parameter(description = "Полный идентификатор исходного PDF (objectName)")
            @PathVariable String objectName,
            @Parameter(description = "Первая страница (1-based)")
            @PathVariable int start,
            @Parameter(description = "Последняя страница (1-based, inclusive)")
            @PathVariable int end
    ) {
        InputStreamResource resource = pdfFacadeService.downloadPages(objectName, start, end);
        String filename = String.format("%s_pages_%d-%d.pdf", objectName, start, end);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(resource);
    }

    @PostMapping("/{objectName}/save-pages/{start}-{end}")
    @Operation(
            summary = "Сохранить диапазон страниц как новый PDF",
            description = "Извлекает страницы из PDF и сохраняет их как новый файл в хранилище " +
                    "с распознаваемым именем."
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
            @Parameter(description = "Полный идентификатор исходного PDF (objectName)")
            @PathVariable String objectName,
            @Parameter(description = "Первая страница (1-based)")
            @PathVariable int start,
            @Parameter(description = "Последняя страница (1-based, inclusive)")
            @PathVariable int end
    ) {
        PdfPageRange result = pdfFacadeService.savePages(objectName, start, end);
        return ResponseEntity.ok(result);
    }
}
