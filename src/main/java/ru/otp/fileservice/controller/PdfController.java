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
import ru.otp.fileservice.dto.PdfPageRange;
import ru.otp.fileservice.service.facade.PdfFacadeService;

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

    @GetMapping("/{objectName}/pages")
    @Operation(
            summary = "Получить количество страниц PDF",
            description = "Возвращает число страниц по objectName PDF. " +
                    "Нумерация страниц считается 1-based (первая страница имеет номер 1). " +
                    "Если PDF по указанному objectName не найден, возвращается HTTP 404."
    )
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
                    "Поддерживает единичные страницы (start == end). " +
                    "Диапазон задаётся в 1-based нумерации и должен удовлетворять ограничениям: start >= 1, end >= start, end <= общее количество страниц."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Страницы успешно скачаны"),
            @ApiResponse(responseCode = "400", description = "Некорректный диапазон страниц"),
            @ApiResponse(responseCode = "404", description = "PDF не найден")
    })
    public ResponseEntity<InputStreamResource> downloadPages(
            @Parameter(
                    description = "Полный идентификатор исходного PDF (objectName)"
            )
            @PathVariable String objectName,
            @Parameter(
                    description = "Первая страница (1-based, start >= 1 и start <= end)",
                    example = "1"
            )
            @PathVariable int start,
            @Parameter(
                    description = "Последняя страница (1-based, inclusive; end >= start и end <= общее количество страниц)",
                    example = "5"
            )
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
                    "с распознаваемым именем. Диапазон задаётся в 1-based нумерации и должен удовлетворять " +
                    "ограничениям: start >= 1, end >= start, end <= общее количество страниц."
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
            @Parameter(
                    description = "Полный идентификатор исходного PDF (objectName)"
            )
            @PathVariable String objectName,
            @Parameter(
                    description = "Первая страница (1-based, start >= 1 и start <= end)",
                    example = "1"
            )
            @PathVariable int start,
            @Parameter(
                    description = "Последняя страница (1-based, inclusive; end >= start и end <= общее количество страниц)",
                    example = "5"
            )
            @PathVariable int end
    ) {
        PdfPageRange result = pdfFacadeService.savePages(objectName, start, end);
        return ResponseEntity.ok(result);
    }
}
