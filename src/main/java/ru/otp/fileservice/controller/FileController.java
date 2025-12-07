package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.service.FileStorageService;
import ru.otp.fileservice.service.FilenameValidationService;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/files")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "Files", description = "Базовые операции с файлами в хранилище")
public class FileController {

    private final FileStorageService storage;
    private final FilenameValidationService filenameValidationService;

    private static final String DEFAULT_SUBFOLDER = "pdfs";

    private String generateIdWithOriginalName(String originalFilename) {
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        return originalFilename + "--" + uuid;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить файл в хранилище")
    @ApiResponse(responseCode = "200", description = "Файл успешно загружен",
            content = @Content(schema = @Schema(implementation = Map.class)))
    public ResponseEntity<Map<String, Object>> uploadFile(
            @Parameter(description = "Файл для загрузки")
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        if (file.isEmpty()) {
            throw new InvalidFilenameException("File must not be empty");
        }

        String originalFilename = Objects.requireNonNull(file.getOriginalFilename(), "Filename required");

        filenameValidationService.validate(originalFilename);

        String id = generateIdWithOriginalName(originalFilename);

        storage.saveOriginalFile(file, subfolder, id);

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("filename", originalFilename);
        result.put("size", file.getSize());
        result.put("subfolder", subfolder);

        log.info("File uploaded to storage: '{}' -> id='{}' (subfolder={})",
                originalFilename, id, subfolder);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Скачать файл из хранилища")
    @ApiResponse(responseCode = "200", description = "Файл успешно загружен")
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable String id,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        log.info("Downloading raw file id={} from subfolder={}", id, subfolder);
        InputStreamResource resource = storage.downloadFile(id, subfolder);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + id + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }

    @GetMapping
    @Operation(summary = "Получить список всех файлов")
    @ApiResponse(responseCode = "200", description = "Список файлов успешно получен",
            content = @Content(schema = @Schema(implementation = List.class)))
    public ResponseEntity<List<Map<String, Object>>> listFiles(
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        log.info("Listing all files in subfolder={}", subfolder);
        List<StoredFileInfo> files = storage.listAllFiles(subfolder);

        // Адаптируем StoredFileInfo -> Map для внешнего API
        List<Map<String, Object>> result = new ArrayList<>(files.size());
        for (StoredFileInfo info : files) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", info.id());
            map.put("objectName", info.objectName());
            map.put("size", info.size());
            map.put("uploadDate", info.uploadDate());
            result.add(map);
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/search/name")
    @Operation(summary = "Найти файлы по части имени")
    @ApiResponse(responseCode = "200", description = "Список ID по маске имени",
            content = @Content(schema = @Schema(implementation = Map.class)))
    public ResponseEntity<Map<String, Object>> searchByName(
            @RequestParam String namePart) {

        log.info("Search raw files by name fragment={}", namePart);
        List<String> ids = storage.findFilesByNamePart(namePart);

        Map<String, Object> response = new HashMap<>();
        response.put("search", namePart);
        response.put("found", ids.size());
        response.put("ids", ids);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/search/day")
    @Operation(summary = "Найти файлы по дате (по префиксу yyyy-MM-dd в пути)")
    @ApiResponse(responseCode = "200", description = "Список файлов за указанную дату",
            content = @Content(schema = @Schema(implementation = Map.class)))
    public ResponseEntity<Map<String, Object>> searchByDay(
            @RequestParam String date,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        try {
            LocalDate.parse(date);
        } catch (java.time.format.DateTimeParseException e) {
            throw new ru.otp.fileservice.exception.InvalidDateFormatException(
                    "Date must be in format YYYY-MM-DD");
        }

        log.info("Search raw files by date={} in subfolder={}", date, subfolder);
        List<StoredFileInfo> files = storage.findFilesByDay(subfolder, date);

        // Адаптируем StoredFileInfo -> Map для внешнего API
        List<Map<String, Object>> result = new ArrayList<>(files.size());
        for (StoredFileInfo info : files) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", info.id());
            map.put("objectName", info.objectName());
            map.put("size", info.size());
            map.put("uploadDate", info.uploadDate());
            result.add(map);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("date", date);
        response.put("found", result.size());
        response.put("files", result);

        return ResponseEntity.ok(response);
    }
}
