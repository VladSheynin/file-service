package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.FileInfo;
import ru.otp.fileservice.dto.SearchByDayResponse;
import ru.otp.fileservice.dto.SearchByNameResponse;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.service.FileIdGenerator;
import ru.otp.fileservice.service.FileInfoMapper;
import ru.otp.fileservice.service.FileStorageService;
import ru.otp.fileservice.service.FilenameValidationService;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/files")
@Slf4j
@RequiredArgsConstructor
@Validated
@Tag(name = "Files", description = "Базовые операции с файлами в хранилище")
public class FileController {

    private final FileStorageService storage;
    private final FilenameValidationService filenameValidationService;
    private final FileIdGenerator fileIdGenerator;
    private final FileInfoMapper fileInfoMapper;

    private static final String DEFAULT_SUBFOLDER = "pdfs";

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить файл в хранилище")
    @ApiResponse(responseCode = "200", description = "Файл успешно загружен",
            content = @Content(schema = @Schema(implementation = UploadResponse.class)))
    public ResponseEntity<UploadResponse> uploadFile(
            @Parameter(description = "Файл для загрузки", required = true)
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        if (file.isEmpty()) {
            throw new InvalidFilenameException("File must not be empty");
        }

        String originalFilename = Objects.requireNonNull(
                file.getOriginalFilename(), "Filename required");

        filenameValidationService.validate(originalFilename);

        String id = fileIdGenerator.generate(originalFilename);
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

        // здесь можно дополнительно доставать оригинальное имя из хранилища,
        // но пока используем id как имя файла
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

        List<FileInfo> files = storage.listAllFiles(subfolder).stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();

        return ResponseEntity.ok(files);
    }

    @GetMapping("/search/name")
    @Operation(summary = "Найти файлы по части имени")
    @ApiResponse(responseCode = "200", description = "Список файлов по маске имени",
            content = @Content(schema = @Schema(implementation = SearchByNameResponse.class)))
    public ResponseEntity<SearchByNameResponse> searchByName(
            @RequestParam @NotBlank String namePart) {

        log.info("Search raw files by name fragment={}", namePart);

        List<FileInfo> files = storage.findFilesByNamePart(namePart).stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();

        SearchByNameResponse response =
                new SearchByNameResponse(namePart, files.size(), files);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/search/day")
    @Operation(summary = "Найти файлы по дате (yyyy-MM-dd)")
    @ApiResponse(responseCode = "200", description = "Список файлов за указанную дату",
            content = @Content(schema = @Schema(implementation = SearchByDayResponse.class)))
    public ResponseEntity<SearchByDayResponse> searchByDay(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder) {

        log.info("Search raw files by date={} in subfolder={}", date, subfolder);

        List<FileInfo> files = storage.findFilesByDay(subfolder, date).stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();

        SearchByDayResponse response =
                new SearchByDayResponse(date.toString(), files.size(), files);

        return ResponseEntity.ok(response);
    }
}
