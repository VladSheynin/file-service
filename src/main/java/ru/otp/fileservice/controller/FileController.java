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
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.*;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.exception.InvalidParameterException;
import ru.otp.fileservice.exception.UploadFailedException;
import ru.otp.fileservice.service.FileStorageFacade;

import java.time.LocalDate;
import java.util.List;

/**
 * REST‑контроллер для базовых операций с файлами.
 * <p>
 * Отвечает только за:
 * <ul>
 *     <li>загрузку файла;</li>
 *     <li>скачивание файла;</li>
 *     <li>получение списка файлов;</li>
 *     <li>поиск по фрагменту имени;</li>
 *     <li>поиск по дате.</li>
 * </ul>
 * Вся бизнес‑логика делегирована в {@link FileStorageFacade}, а маппинг
 * исключений в HTTP‑ответы выполняет {@code GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/api/files")
@Slf4j
@RequiredArgsConstructor
@Validated
@Tag(name = "Files", description = "Базовые операции с файлами в хранилище")
public class FileController {

    /**
     * Фасад файлового домена.
     */
    private final FileStorageFacade fileStorageFacade;

    /**
     * Подпапка по умолчанию, используемая при отсутствии параметра subfolder.
     */
    private static final String DEFAULT_SUBFOLDER = "pdfs";

    /**
     * Загружает файл в файловое хранилище.
     *
     * @param file      файл для загрузки
     * @param subfolder подпапка (логическая директория) в бакете
     * @return результат операции загрузки
     * @throws InvalidFilenameException при пустом файле или некорректном имени
     * @throws UploadFailedException    при сбое записи в хранилище
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить файл в хранилище")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Файл успешно загружен",
                    content = @Content(schema = @Schema(implementation = UploadResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Некорректный файл или имя файла"
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Ошибка файлового хранилища"
            )
    })
    public ResponseEntity<UploadResponse> uploadFile(
            @Parameter(description = "Файл для загрузки", required = true)
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder
    ) {
        UploadResponse response = fileStorageFacade.uploadFile(file, subfolder);
        log.info("File uploaded: id='{}', original='{}', subfolder='{}'",
                response.id(), response.originalFilename(), response.subfolder());
        return ResponseEntity.ok(response);
    }

    /**
     * Скачивает файл из хранилища по его идентификатору.
     *
     * @param id        идентификатор файла
     * @param subfolder подпапка в бакете
     * @return HTTP‑ответ с содержимым файла
     * @throws FileNotFoundException если файл не найден
     */
    @GetMapping("/{id}/download")
    @Operation(summary = "Скачать файл из хранилища")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файл успешно скачан"),
            @ApiResponse(responseCode = "404", description = "Файл не найден")
    })
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable String id,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder
    ) {
        log.info("Downloading file: id='{}', subfolder='{}'", id, subfolder);

        FileStorageFacade.DownloadDescriptor descriptor =
                fileStorageFacade.download(id, subfolder);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + descriptor.filename() + "\"")
                .contentType(descriptor.mediaType())
                .body(descriptor.resource());
    }

    /**
     * Возвращает список всех файлов в указанной подпапке.
     *
     * @param subfolder подпапка в бакете
     * @return список файлов
     * @throws InvalidParameterException при некорректном значении подпапки
     */
    @GetMapping
    @Operation(summary = "Получить список всех файлов")
    @ApiResponse(
            responseCode = "200",
            description = "Список файлов успешно получен",
            content = @Content(schema = @Schema(implementation = FileInfo.class))
    )
    public ResponseEntity<List<StoredFileInfo>> listFiles(
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder
    ) {
        log.info("Listing files in subfolder='{}'", subfolder);
        List<StoredFileInfo> files = fileStorageFacade.listFiles(subfolder);
        return ResponseEntity.ok(files);
    }

    /**
     * Выполняет поиск файлов по фрагменту имени.
     *
     * @param namePart фрагмент имени файла
     * @return результат поиска
     */
    @GetMapping("/search/name")
    @Operation(summary = "Найти файлы по части имени")
    @ApiResponse(
            responseCode = "200",
            description = "Список файлов по маске имени",
            content = @Content(schema = @Schema(implementation = SearchByNameResponse.class))
    )
    public ResponseEntity<SearchByNameResponse> searchByName(
            @RequestParam @NotBlank String namePart
    ) {
        log.info("Searching files by name fragment='{}'", namePart);
        SearchByNameResponse response = fileStorageFacade.searchByName(namePart);
        return ResponseEntity.ok(response);
    }

    /**
     * Выполняет поиск файлов по дате (используя датный префикс пути).
     *
     * @param date      дата в формате ISO (yyyy-MM-dd)
     * @param subfolder подпапка в бакете
     * @return результат поиска
     */
    @GetMapping("/search/day")
    @Operation(summary = "Найти файлы по дате (yyyy-MM-dd)")
    @ApiResponse(
            responseCode = "200",
            description = "Список файлов за указанную дату",
            content = @Content(schema = @Schema(implementation = SearchByDayResponse.class))
    )
    public ResponseEntity<SearchByDayResponse> searchByDay(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = DEFAULT_SUBFOLDER) String subfolder
    ) {
        log.info("Searching files by date='{}', subfolder='{}'", date, subfolder);
        SearchByDayResponse response = fileStorageFacade.searchByDay(date, subfolder);
        return ResponseEntity.ok(response);
    }
}
