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
import ru.otp.fileservice.dto.FileInfo;
import ru.otp.fileservice.dto.SearchByDayResponse;
import ru.otp.fileservice.dto.SearchByNameResponse;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.InvalidDateFormatException;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.service.FileStorageService;
import ru.otp.fileservice.service.FilenameValidationService;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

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
            content = @Content(schema = @Schema(implementation = UploadResponse.class)))
    public ResponseEntity<UploadResponse> uploadFile(
            @Parameter(description = "Файл для загрузки")
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        if (file.isEmpty()) {
            throw new InvalidFilenameException("File must not be empty");
        }

        String originalFilename = Objects.requireNonNull(
                file.getOriginalFilename(), "Filename required");

        filenameValidationService.validate(originalFilename);

        String id = generateIdWithOriginalName(originalFilename);
        storage.saveOriginalFile(file, subfolder, id);

        UploadResponse response = new UploadResponse(
                id,
                originalFilename,
                file.getSize(),
                subfolder
        );

        log.info("File uploaded to storage: '{}' -> id='{}' (subfolder={})",
                originalFilename, id, subfolder);

        return ResponseEntity.ok(response);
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
            content = @Content(schema = @Schema(implementation = FileInfo.class)))
    public ResponseEntity<List<FileInfo>> listFiles(
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        log.info("Listing all files in subfolder={}", subfolder);
        List<StoredFileInfo> storedFiles = storage.listAllFiles(subfolder);

        List<FileInfo> files = storedFiles.stream()
                .map(this::mapToFileInfo)
                .toList();

        return ResponseEntity.ok(files);
    }

    @GetMapping("/search/name")
    @Operation(summary = "Найти файлы по части имени")
    public ResponseEntity<SearchByNameResponse> searchByName(
            @RequestParam String namePart) {

        log.info("Search raw files by name fragment={}", namePart);
        List<StoredFileInfo> stored = storage.findFilesByNamePart(namePart);

        List<FileInfo> files = stored.stream()
                .map(this::mapToFileInfo)
                .toList();

        SearchByNameResponse response =
                new SearchByNameResponse(namePart, files.size(), files);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/search/day")
    @Operation(summary = "Найти файлы по дате (по префиксу yyyy-MM-dd в пути)")
    @ApiResponse(responseCode = "200", description = "Список файлов за указанную дату",
            content = @Content(schema = @Schema(implementation = SearchByDayResponse.class)))
    public ResponseEntity<SearchByDayResponse> searchByDay(
            @RequestParam String date,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidDateFormatException("Date must be in format YYYY-MM-DD");
        }

        log.info("Search raw files by date={} in subfolder={}", date, subfolder);
        List<StoredFileInfo> storedFiles = storage.findFilesByDay(subfolder, date);

        List<FileInfo> files = storedFiles.stream()
                .map(this::mapToFileInfo)
                .toList();

        SearchByDayResponse response =
                new SearchByDayResponse(date, files.size(), files);

        return ResponseEntity.ok(response);
    }

    private FileInfo mapToFileInfo(StoredFileInfo info) {
        return new FileInfo(
                info.id(),
                info.objectName(),
                info.size(),
                info.uploadDate()
        );
    }
}
