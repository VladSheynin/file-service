package ru.otp.fileservice.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.service.PdfPageService;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pdf")
@Slf4j
public class PdfController {

    private final PdfPageService pdfPageService;

    public PdfController(PdfPageService pdfPageService) {
        this.pdfPageService = pdfPageService;
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @GetMapping("/list/all")
    public ResponseEntity<List<Map<String, Object>>> listAllFiles() throws IOException {
        log.info("Listing all PDF files");
        List<Map<String, Object>> files = pdfPageService.getStorage().listAllFiles("pdfs");
        log.info("Found {} files", files.size());
        return ResponseEntity.ok(files);
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @GetMapping("/{id}/pages/count")
    public ResponseEntity<Map<String, Integer>> getPageCount(@PathVariable String id) throws IOException {
        int totalPages = pdfPageService.getTotalPages(id);
        return ResponseEntity.ok(Map.of("totalPages", totalPages));
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(
            @PathVariable String id,
            @RequestParam(defaultValue = "pdfs") String subfolder) throws IOException {

        log.info("Downloading ID: {} from subfolder: {}", id, subfolder);
        InputStreamResource resource = pdfPageService.getStorage().downloadFile(id, subfolder);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @PostMapping("/{id}/pages/single/{page}")
    public ResponseEntity<Map<String, String>> extractSinglePage(
            @PathVariable String id,
            @PathVariable int page) throws IOException {

        String extractedId = pdfPageService.extractSinglePage(id, page);
        return ResponseEntity.ok(Map.of("extractedId", extractedId));
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @PostMapping("/{id}/pages/{start}/{end}")
    public ResponseEntity<Map<String, String>> extractPagesRange(
            @PathVariable String id,
            @PathVariable int start,
            @PathVariable int end) throws IOException {

        String extractedId = pdfPageService.extractPages(id, start, end);
        return ResponseEntity.ok(Map.of("extractedId", extractedId));
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @GetMapping("/{id}/pages/single/{page}/direct")
    public ResponseEntity<InputStreamResource> extractOneDirect(
            @PathVariable String id,
            @PathVariable int page) throws IOException {

        log.info("DIRECT extract page {} from {}", page, id);
        InputStreamResource resource = pdfPageService.extractSinglePageDirect(id, page);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"page_" + page + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @GetMapping("/{id}/pages/{start}/{end}/direct")
    public ResponseEntity<InputStreamResource> extractRangeDirect(
            @PathVariable String id,
            @PathVariable int start,
            @PathVariable int end) throws IOException {

        InputStreamResource resource = pdfPageService.extractPagesDirect(id, start, end);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"pages_" + start + "-" + end + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    // ✅ БЕЗ ИЗМЕНЕНИЙ — работает как было
    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) {
        try {
            Map<String, Object> result = pdfPageService.uploadAndGetPages(file);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("⚠️ Ошибка валидации имени файла: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Ошибка имени файла: " + e.getMessage()));
        } catch (IOException e) {
            log.error("❌ Ошибка загрузки файла: {}", e.getMessage());
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Ошибка при обработке файла"));
        }
    }


    // ✅ ✅ ✅ НОВЫЙ МЕТОД — ПОИСК ПО ДАТЕ (ЕДИНСТВЕННОЕ ДОБАВЛЕНИЕ!)
    @GetMapping("/search/day")
    public ResponseEntity<Map<String, Object>> searchByDay(
            @RequestParam String date,  // YYYY-MM-DD
            @RequestParam(defaultValue = "pdfs") String subfolder) throws IOException {

        log.info("🔍 Поиск по дате: {} в {}", date, subfolder);
        List<Map<String, Object>> files = pdfPageService.getStorage().findFilesByDay(subfolder, date);

        Map<String, Object> response = new HashMap<>();
        response.put("date", date);
        response.put("found", files.size());
        response.put("files", files);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/search/name")
    public ResponseEntity<Map<String, Object>> searchByName(@RequestParam String namePart) {
        log.info("🔍 Поиск по имени: {}", namePart);
        List<String> ids = pdfPageService.searchByFilename(namePart);

        Map<String, Object> response = new HashMap<>();
        response.put("search", namePart);
        response.put("found", ids.size());
        response.put("ids", ids);

        return ResponseEntity.ok(response);
    }
}
