package ru.otp.fileservice.service.facade;

import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.service.storage.FileStorageService;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Фасад файлового хранилища уровня приложения.
 * <p>
 * Инкапсулирует:
 * <ul>
 *   <li>валидацию входных параметров (имена файлов, даты);</li>
 *   <li>делегирование фактической работы с MinIO в {@code FileStorageService};</li>
 *   <li>нормализацию идентификаторов до {@code objectName} (полный путь в бакете).</li>
 * </ul>
 * Контроллеры работают только с {@code objectName}, не зная о структуре "папок" в бакете.
 */
@Component
@RequiredArgsConstructor
public class FileStorageFacade {

    private final FileStorageService fileStorageService;

    /**
     * Загружает файл в MinIO и возвращает DTO с информацией о размещённом объекте.
     *
     * @param file      содержимое файла
     * @param subfolder логическая подпапка (может использоваться стратегией генерации ключей)
     * @return результат загрузки, включающий {@code objectName} для дальнейших операций
     */
    @NonNull
    public UploadResponse upload(@NonNull MultipartFile file,
                                 @NonNull String subfolder) {
        if (file.isEmpty()) {
            throw new InvalidFilenameException("Uploaded file is empty");
        }
        Objects.requireNonNull(subfolder, "subfolder must not be null");

        return fileStorageService.storeFile(file, subfolder);
    }

    /**
     * Скачивает файл по полному идентификатору {@code objectName}.
     *
     * @param objectName полный путь объекта в MinIO
     * @return дескриптор скачиваемого файла (stream + имя для Content-Disposition)
     */
    @NonNull
    public DownloadDescriptor download(@NonNull String objectName) {
        Objects.requireNonNull(objectName, "objectName must not be null");

        InputStreamResource resource = fileStorageService.downloadFile(objectName);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;

        // Для заголовка файла используем последний сегмент objectName
        String filename = extractFilename(objectName);

        return new DownloadDescriptor(resource, filename, mediaType);
    }

    /**
     * Возвращает список всех файлов в указанной логической подпапке.
     * <p>
     * Каждый элемент содержит {@code objectName}, который можно использовать
     * в последующих операциях (скачивание, анализ PDF и т.п.).
     *
     * @param subfolder подпапка в бакете
     * @return список файлов в виде DTO {@link StoredFileInfo}
     */
    @NonNull
    public List<StoredFileInfo> listFiles(@NonNull String subfolder) {
        Objects.requireNonNull(subfolder, "subfolder must not be null");
        return fileStorageService.listFiles(subfolder);
    }

    /**
     * Возвращает список файлов, загруженных в указанный день.
     *
     * @param uploadDate дата загрузки
     * @param subfolder  логическая подпапка
     * @return список файлов
     */
    @NonNull
    public List<StoredFileInfo> listFilesByDate(@NonNull LocalDate uploadDate,
                                                @NonNull String subfolder) {
        Objects.requireNonNull(uploadDate, "uploadDate must not be null");
        Objects.requireNonNull(subfolder, "subfolder must not be null");
        return fileStorageService.listFilesByDate(uploadDate, subfolder);
    }

    /**
     * Поиск файлов по части имени (человекочитаемого) с возвратом полных {@code objectName}.
     *
     * @param namePart  часть имени файла
     * @param subfolder логическая подпапка или корень поиска
     * @return список найденных файлов
     */
    @NonNull
    public List<StoredFileInfo> searchByName(@NonNull String namePart,
                                             @NonNull String subfolder) {
        Objects.requireNonNull(namePart, "namePart must not be null");
        Objects.requireNonNull(subfolder, "subfolder must not be null");
        return fileStorageService.searchByName(namePart, subfolder);
    }

    /**
     * Вспомогательный метод: извлекает "короткое" имя файла из {@code objectName}.
     *
     * @param objectName полный путь объекта в MinIO
     * @return последний сегмент пути
     */
    @NonNull
    private String extractFilename(@NonNull String objectName) {
        int idx = objectName.lastIndexOf('/');
        return idx >= 0 ? objectName.substring(idx + 1) : objectName;
    }

    /**
     * Описывает скачиваемый файл.
     * Используется контроллером для формирования HTTP‑ответа.
     *
     * @param resource  поток данных
     * @param filename  имя файла в заголовке Content-Disposition
     * @param mediaType MIME‑тип содержимого
     */
    public record DownloadDescriptor(
            InputStreamResource resource,
            String filename,
            MediaType mediaType
    ) {
    }
}
