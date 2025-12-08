package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.FileInfo;
import ru.otp.fileservice.dto.SearchByDayResponse;
import ru.otp.fileservice.dto.SearchByNameResponse;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.InvalidFilenameException;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Фасад файлового хранилища уровня приложения.
 * <p>
 * Инкапсулирует:
 * <ul>
 *     <li>валидацию входных параметров (имя файла, пустой файл);</li>
 *     <li>генерацию безопасного идентификатора файла;</li>
 *     <li>делегирование операций в {@link FileStorageService};</li>
 *     <li>маппинг доменной модели в DTO, используемые REST‑слоем.</li>
 * </ul>
 * Любые инфраструктурные ошибки (MinIO/S3, IO) должны подниматься в виде
 * {@link ru.otp.fileservice.exception.UploadFailedException} /
 * {@link ru.otp.fileservice.exception.FileStorageException} на уровне
 * {@link FileStorageService} и ниже.
 */
@Component
@RequiredArgsConstructor
public class FileStorageFacade {

    private final FileStorageService fileStorageService;
    private final FilenameValidationService filenameValidationService;
    private final FileIdGenerator fileIdGenerator;
    private final FileInfoMapper fileInfoMapper;

    /**
     * Выполняет полную операцию загрузки файла:
     * <ol>
     *     <li>проверка, что файл не пустой;</li>
     *     <li>валидация имени файла;</li>
     *     <li>генерация безопасного идентификатора;</li>
     *     <li>сохранение в хранилище;</li>
     *     <li>формирование DTO результата.</li>
     * </ol>
     *
     * @param file      входной файл из HTTP‑запроса
     * @param subfolder логическая подпапка в бакете
     * @return DTO с безопасным идентификатором и метаданными
     * @throws InvalidFilenameException если файл пустой или имя отсутствует/некорректно
     */
    @NotNull
    public UploadResponse uploadFile(@NotNull MultipartFile file,
                                     @NotNull String subfolder) {

        if (file.isEmpty()) {
            // бизнес‑валидация входа, маппится в 400 через GlobalExceptionHandler
            throw new InvalidFilenameException("File must not be empty");
        }

        String originalFilename = Objects.requireNonNull(
                file.getOriginalFilename(),
                "Filename is required"
        );

        filenameValidationService.validate(originalFilename);
        String safeId = fileIdGenerator.generate(originalFilename);

        fileStorageService.saveOriginalFile(file, subfolder, safeId);

        return new UploadResponse(
                safeId,
                originalFilename,
                file.getSize(),
                subfolder
        );
    }

    /**
     * Подготавливает данные для скачивания файла:
     * поток, имя файла и media type.
     * <p>
     * В текущей версии имя файла совпадает с идентификатором, но при
     * появлении отдельного хранилища метаданных логика может быть расширена
     * без изменений контроллера.
     *
     * @param fileId    идентификатор файла
     * @param subfolder подпапка
     * @return дескриптор скачиваемого файла
     */
    @NotNull
    public DownloadDescriptor download(@NotNull String fileId,
                                       @NotNull String subfolder) {

        InputStreamResource resource = fileStorageService.downloadFile(fileId, subfolder);

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;

        return new DownloadDescriptor(resource, fileId, mediaType);
    }

    /**
     * Возвращает список всех файлов в указанной подпапке.
     *
     * @param subfolder подпапка в бакете
     * @return список файлов в виде DTO {@link FileInfo}
     */
    @NotNull
    public List<StoredFileInfo> listFiles(@NotNull String subfolder) {
        List<StoredFileInfo> stored = fileStorageService.listAllFiles(subfolder);
        return stored.stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();
    }

    /**
     * Выполняет поиск файлов по фрагменту имени.
     *
     * @param namePart фрагмент имени файла (регистронезависимо)
     * @return DTO с количеством и списком найденных файлов
     */
    @NotNull
    public SearchByNameResponse searchByName(@NotNull String namePart) {
        List<StoredFileInfo> stored = fileStorageService.findFilesByNamePart(namePart);
        List<StoredFileInfo> files = stored.stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();

        return new SearchByNameResponse(namePart, files.size(), files);
    }

    /**
     * Ищет файлы по дате, закодированной в префиксе пути.
     *
     * @param date      дата (yyyy‑MM‑dd)
     * @param subfolder подпапка
     * @return DTO с количеством и списком файлов за указанную дату
     */
    @NotNull
    public SearchByDayResponse searchByDay(@NotNull LocalDate date,
                                           @NotNull String subfolder) {
        List<StoredFileInfo> stored = fileStorageService.findFilesByDay(subfolder, date);
        List<StoredFileInfo> files = stored.stream()
                .map(fileInfoMapper::toFileInfo)
                .toList();

        return new SearchByDayResponse(date.toString(), files.size(), files);
    }

    /**
     * Внутренний дескриптор для скачивания файла.
     * <p>
     * Используется контроллером для формирования HTTP‑ответа.
     *
     * @param resource поток данных
     * @param filename имя файла в заголовке Content-Disposition
     * @param mediaType MIME‑тип содержимого
     */
    public record DownloadDescriptor(
            InputStreamResource resource,
            String filename,
            MediaType mediaType
    ) {
    }
}
