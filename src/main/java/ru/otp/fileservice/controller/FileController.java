package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.exception.InvalidParameterException;
import ru.otp.fileservice.exception.UploadFailedException;
import ru.otp.fileservice.service.facade.FileStorageFacade;

import java.time.LocalDate;
import java.util.List;

/**
 * REST‑контроллер для базовых операций с файлами.
 * Отвечает только за:
 * - приём/валидацию HTTP‑параметров;
 * - делегирование бизнес‑логики фасаду {@link FileStorageFacade};
 * - формирование корректных HTTP‑ответов/кодов ошибок.
 * В качестве идентификатора файла используется {@code objectName} (полный путь в MinIO).
 */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
@Validated
@Tag(name = "File API", description = "Базовые операции с файлами в хранилище")
public class FileController {

    private final FileStorageFacade fileStorageFacade;

    @Value("${file-service.default-subfolder:pdfs}")
    private String defaultSubfolder;

    /**
     * Определяет фактическую подпапку для операций с файлами.
     * Если значение не передано или состоит только из пробелов, используется дефолтная подпапка {@link #defaultSubfolder}.
     *
     * @param subfolder логическая подпапка, переданная клиентом (может быть {@code null} или пустой)
     * @return фактическое имя подпапки, гарантированно непустое
     */
    private String resolveSubfolder(String subfolder) {
        return (subfolder == null || subfolder.isBlank()) ? defaultSubfolder : subfolder;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Загрузить файл",
            description = "Загружает произвольный файл в указанную (или дефолтную) подпапку бакета " +
                    "и возвращает objectName для дальнейших операций."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файл успешно загружен",
                    content = @Content(schema = @Schema(implementation = UploadResponse.class))),
            @ApiResponse(responseCode = "400", description = "Некорректное имя файла или пустое содержимое"),
            @ApiResponse(responseCode = "500", description = "Ошибка при сохранении файла")
    })
    public ResponseEntity<UploadResponse> uploadFile(
            @Parameter(description = "Файл для загрузки", required = true)
            @RequestPart("file") MultipartFile file,
            @Parameter(description = "Логическая подпапка в бакете (опционально)")
            @RequestParam(name = "subfolder", required = false) String subfolder
    ) {
        String effectiveSubfolder = resolveSubfolder(subfolder);

        try {
            UploadResponse response = fileStorageFacade.upload(file, effectiveSubfolder);
            log.info("File uploaded: id={}, original='{}', subfolder={}",
                    response.id(), response.originalFilename(), response.subfolder());
            return ResponseEntity.ok(response);
        } catch (InvalidFilenameException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to upload file", e);
            throw new UploadFailedException("Failed to upload file", e);
        }
    }

    @GetMapping("/download")
    @Operation(
            summary = "Скачать файл по objectName",
            description = "Отдаёт содержимое файла по полному идентификатору objectName (путь + имя)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файл найден и отправлен"),
            @ApiResponse(responseCode = "404", description = "Файл не найден")
    })
    public ResponseEntity<InputStreamResource> downloadFile(
            @RequestParam @NotBlank String objectName
    ) {
        FileStorageFacade.DownloadDescriptor descriptor = fileStorageFacade.download(objectName);

        return ResponseEntity.ok()
                .contentType(descriptor.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + descriptor.filename() + "\"")
                .body(descriptor.resource());
    }

    @GetMapping("/list")
    @Operation(
            summary = "Список файлов в подпапке",
            description = "Возвращает список файлов в указанной (или дефолтной) подпапке. Каждый элемент содержит objectName."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список файлов",
            content = @Content(schema = @Schema(implementation = StoredFileInfo.class))
    )
    public ResponseEntity<List<StoredFileInfo>> listFiles(
            @RequestParam(name = "subfolder", required = false) String subfolder
    ) {
        String effectiveSubfolder = resolveSubfolder(subfolder);
        List<StoredFileInfo> files = fileStorageFacade.listFiles(effectiveSubfolder);
        return ResponseEntity.ok(files);
    }

    @GetMapping("/by-date")
    @Operation(
            summary = "Список файлов по дате",
            description = "Возвращает файлы, загруженные в указанную дату, в рамках указанной (или дефолтной) подпапки. " +
                    "Дата передаётся в формате ISO (yyyy-MM-dd)."
    )
    public ResponseEntity<List<StoredFileInfo>> listFilesByDate(
            @Parameter(
                    description = "Дата загрузки файлов в формате ISO (yyyy-MM-dd)",
                    example = "2025-12-11"
            )
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate uploadDate,
            @Parameter(description = "Логическая подпапка в бакете (опционально)")
            @RequestParam(name = "subfolder", required = false) String subfolder
    ) {
        if (uploadDate == null) {
            throw new InvalidParameterException("uploadDate must not be null");
        }
        String effectiveSubfolder = resolveSubfolder(subfolder);
        List<StoredFileInfo> files = fileStorageFacade.listFilesByDate(uploadDate, effectiveSubfolder);
        return ResponseEntity.ok(files);
    }

    @GetMapping("/search/name")
    @Operation(
            summary = "Найти файлы по части имени",
            description = "Ищет файлы по части человекочитаемого имени и возвращает их с полными objectName."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список файлов по маске имени",
            content = @Content(schema = @Schema(implementation = StoredFileInfo.class))
    )
    public ResponseEntity<List<StoredFileInfo>> searchByName(
            @RequestParam @NotBlank String namePart,
            @RequestParam(name = "subfolder", required = false) String subfolder
    ) {
        String effectiveSubfolder = resolveSubfolder(subfolder);
        List<StoredFileInfo> files = fileStorageFacade.searchByName(namePart, effectiveSubfolder);
        return ResponseEntity.ok(files);
    }
}
