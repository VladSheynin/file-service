package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.otp.fileservice.dto.ExtractResponse;
import ru.otp.fileservice.dto.PageCountResponse;
import ru.otp.fileservice.exception.InvalidPageRangeException;
import ru.otp.fileservice.service.PdfPageService;

@RestController
@RequestMapping("/api/pdf")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "PDF", description = "Операции с PDF-файлами")
public class PdfController {

    private final PdfPageService pdfPageService;

    /**
     * Возвращает количество страниц в указанном PDF-файле.
     */
    @GetMapping("/{id}/pages/count")
    @Operation(summary = "Получить количество страниц PDF")
    @ApiResponse(responseCode = "200", description = "Количество страниц возвращено",
            content = @Content(schema = @Schema(implementation = PageCountResponse.class)))
    public ResponseEntity<PageCountResponse> getPageCount(@PathVariable String id) {
        log.info("Getting page count for pdf id={}", id);
        int totalPages = pdfPageService.getTotalPages(id);
        return ResponseEntity.ok(new PageCountResponse(totalPages));
    }

    /**
     * Извлечение одной страницы в отдельный PDF-файл.
     */
    @PostMapping("/{id}/pages/single/{page}")
    @Operation(summary = "Извлечь одну страницу в отдельный PDF")
    @ApiResponse(responseCode = "200", description = "Страница успешно извлечена",
            content = @Content(schema = @Schema(implementation = ExtractResponse.class)))
    public ResponseEntity<ExtractResponse> extractSinglePage(
            @PathVariable String id,
            @PathVariable int page) {

        if (page < 1) {
            throw new InvalidPageRangeException("page must be >= 1");
        }

        log.info("Extracting single page {} from pdf id={}", page, id);
        String extractedId = pdfPageService.extractSinglePage(id, page);
        return ResponseEntity.ok(new ExtractResponse(extractedId));
    }

    /**
     * Извлечение диапазона страниц в отдельный PDF-файл.
     */
    @PostMapping("/{id}/pages/{start}/{end}")
    @Operation(summary = "Извлечь диапазон страниц в отдельный PDF")
    @ApiResponse(responseCode = "200", description = "Диапазон страниц успешно извлечён",
            content = @Content(schema = @Schema(implementation = ExtractResponse.class)))
    public ResponseEntity<ExtractResponse> extractPagesRange(
            @PathVariable String id,
            @PathVariable int start,
            @PathVariable int end) {

        if (start < 1 || end < start) {
            throw new InvalidPageRangeException("start must be >= 1 and end >= start");
        }

        log.info("Extracting pages {}-{} from pdf id={}", start, end, id);
        String extractedId = pdfPageService.extractPages(id, start, end);
        return ResponseEntity.ok(new ExtractResponse(extractedId));
    }

    /**
     * Прямой вывод одной страницы PDF в поток (inline).
     */
    @GetMapping("/{id}/pages/single/{page}/direct")
    @Operation(summary = "Отдать одну страницу PDF напрямую в поток")
    @ApiResponse(responseCode = "200", description = "Страница отдана в виде PDF")
    public ResponseEntity<InputStreamResource> extractOneDirect(
            @PathVariable String id,
            @PathVariable int page) {

        if (page < 1) {
            throw new InvalidPageRangeException("page must be >= 1");
        }

        log.info("Direct extract page {} from pdf id={}", page, id);
        InputStreamResource resource = pdfPageService.extractSinglePageDirect(id, page);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"page_" + page + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    /**
     * Прямой вывод диапазона страниц PDF в поток (inline).
     */
    @GetMapping("/{id}/pages/{start}/{end}/direct")
    @Operation(summary = "Отдать диапазон страниц PDF напрямую в поток")
    @ApiResponse(responseCode = "200", description = "Диапазон страниц отдан в виде PDF")
    public ResponseEntity<InputStreamResource> extractRangeDirect(
            @PathVariable String id,
            @PathVariable int start,
            @PathVariable int end) {

        if (start < 1 || end < start) {
            throw new InvalidPageRangeException("start must be >= 1 and end >= start");
        }

        log.info("Direct extract pages {}-{} from pdf id={}", start, end, id);
        InputStreamResource resource = pdfPageService.extractPagesDirect(id, start, end);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"pages_" + start + "-" + end + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }
}
