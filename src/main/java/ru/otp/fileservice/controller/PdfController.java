package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.InvalidDateFormatException;
import ru.otp.fileservice.exception.InvalidPageRangeException;
import ru.otp.fileservice.service.PdfPageService;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pdf")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "PDF", description = "Операции с PDF-файлами")
public class PdfController {

    private final PdfPageService pdfPageService;

    /**
     * Возвращает список всех PDF-файлов в хранилище.
     */
    @GetMapping("/list/all")
    @Operation(summary = "Получить список всех PDF-файлов", description = "Возвращает список всех файлов в стандартной папке хранилища")
    @ApiResponse(responseCode = "200", description = "Список файлов успешно получен")
    public ResponseEntity<List<Map<String, Object>>> listAllFiles() {
        log.info("Listing all PDF files");
        List<Map<String, Object>> files = pdfPageService.getStorage().listAllFiles("pdfs");
        log.info("Found {} files", files.size());
        return ResponseEntity.ok(files);
    }

    /**
     * Возвращает количество страниц в указанном PDF-файле.
     */
    @GetMapping("/{id}/pages/count")
    @Operation(summary = "Получить количество страниц PDF")
    @ApiResponse(responseCode = "200", description = "Количество страниц возвращено")
    public ResponseEntity<Map<String, Integer>> getPageCount(@PathVariable String id) {
        int totalPages = pdfPageService.getTotalPages(id);
        return ResponseEntity.ok(Map.of("totalPages", totalPages));
    }

    /**
     * Скачивание исходного PDF-файла из хранилища.
     */
    @GetMapping("/{id}/download")
    @Operation(summary = "Скачать исходный PDF-файл")
    @ApiResponse(responseCode = "200", description = "Файл успешно загружен")
    public ResponseEntity<InputStreamResource> download(
            @PathVariable String id,
            @RequestParam(defaultValue = "pdfs") String subfolder) {

        log.info("Downloading file with id={} from subfolder={}", id, subfolder);
        InputStreamResource resource = pdfPageService.getStorage().downloadFile(id, subfolder); // ✅ Без IOException
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    /**
     * Извлечение одной страницы в отдельный PDF-файл.
     */
    @PostMapping("/{id}/pages/single/{page}")
    @Operation(summary = "Извлечь одну страницу в отдельный PDF")
    @ApiResponse(responseCode = "200", description = "Страница успешно извлечена")
    public ResponseEntity<Map<String, String>> extractSinglePage(
            @PathVariable String id,
            @PathVariable int page) {

        if (page < 1) {
            throw new InvalidPageRangeException("page must be >= 1");
        }

        String extractedId = pdfPageService.extractSinglePage(id, page); // ✅ Без IOException
        return ResponseEntity.ok(Map.of("extractedId", extractedId));
    }

    /**
     * Извлечение диапазона страниц в отдельный PDF-файл.
     */
    @PostMapping("/{id}/pages/{start}/{end}")
    @Operation(summary = "Извлечь диапазон страниц в отдельный PDF")
    @ApiResponse(responseCode = "200", description = "Диапазон страниц успешно извлечён")
    public ResponseEntity<Map<String, String>> extractPagesRange(
            @PathVariable String id,
            @PathVariable int start,
            @PathVariable int end) {

        if (start < 1 || end < start) {
            throw new InvalidPageRangeException("start must be >= 1 and end >= start");
        }

        String extractedId = pdfPageService.extractPages(id, start, end); // ✅ Без IOException
        return ResponseEntity.ok(Map.of("extractedId", extractedId));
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

        log.info("Direct extract page {} from file {}", page, id);
        InputStreamResource resource = pdfPageService.extractSinglePageDirect(id, page); // ✅ Без IOException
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

        InputStreamResource resource = pdfPageService.extractPagesDirect(id, start, end); // ✅ Без IOException
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"pages_" + start + "-" + end + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    /**
     * Загрузка PDF-файла и получение информации о нём (например, страницах).
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить PDF-файл и получить информацию о страницах")
    @ApiResponse(responseCode = "200", description = "Файл загружен и обработан")
    @ApiResponse(responseCode = "400", description = "Ошибка валидации")
    @ApiResponse(responseCode = "500", description = "Внутренняя ошибка сервера")
    public ResponseEntity<Map<String, Object>> upload(
            @Parameter(description = "PDF-файл для загрузки")
            @RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {
            throw new InvalidPageRangeException("File must not be empty");
        }

        Map<String, Object> result = pdfPageService.uploadAndGetPages(file); // ✅ Без IOException
        return ResponseEntity.ok(result);
    }

    /**
     * Поиск файлов по дате (гранулярность: день).
     */
    @GetMapping("/search/day")
    @Operation(summary = "Найти PDF-файлы по дате создания")
    @ApiResponse(responseCode = "200", description = "Список файлов за указанную дату")
    public ResponseEntity<Map<String, Object>> searchByDay(
            @RequestParam @Parameter(description = "Дата в формате YYYY-MM-DD") String date,
            @RequestParam(defaultValue = "pdfs") String subfolder) {

        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidDateFormatException("Date must be in format YYYY-MM-DD");
        }

        log.info("Search by date={} in subfolder={}", date, subfolder);
        List<Map<String, Object>> files = pdfPageService.getStorage().findFilesByDay(subfolder, date);

        Map<String, Object> response = new HashMap<>();
        response.put("date", date);
        response.put("found", files.size());
        response.put("files", files);
        return ResponseEntity.ok(response);
    }

    /**
     * Поиск файлов по части исходного имени.
     */
    @GetMapping("/search/name")
    @Operation(summary = "Найти PDF-файлы по части исходного имени")
    @ApiResponse(responseCode = "200", description = "Список идентификаторов по маске имени")
    public ResponseEntity<Map<String, Object>> searchByName(
            @RequestParam @Parameter(description = "Фрагмент исходного имени файла") String namePart) {

        log.info("Search by filename fragment={}", namePart);
        List<String> ids = pdfPageService.searchByFilename(namePart);

        Map<String, Object> response = new HashMap<>();
        response.put("search", namePart);
        response.put("found", ids.size());
        response.put("ids", ids);
        return ResponseEntity.ok(response);
    }
}
