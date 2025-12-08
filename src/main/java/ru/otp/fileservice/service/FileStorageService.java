package ru.otp.fileservice.service;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.exception.UploadFailedException;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;

/**
 * Контракт сервиса файлового хранилища (MinIO/S3‑совместимое).
 * <p>
 * Отвечает только за низкоуровневые операции чтения/записи байтов и
 * перечисления объектов, не содержит бизнес‑логики (валидации имён,
 * генерации идентификаторов и т.п.).
 * <p>
 * Структура ключей в хранилище:
 * {@code subfolder/yyyy-MM-dd/safeId.pdf}
 */
@Schema(description = "Сервис файлового хранилища MinIO/S3")
public interface FileStorageService {

    /**
     * Сохраняет исходный файл в хранилище с датным префиксом.
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder подпапка (например, {@code raw}, {@code processed}, {@code pdfs})
     * @param safeId    уникальный безопасный идентификатор (UUID без дефисов)
     * @return safeId файла (для совместимости с вызывающим кодом)
     * @throws UploadFailedException   при ошибках сохранения
     * @throws IllegalArgumentException если {@code file} пустой или {@code null}
     */
    @NonNull
    String saveOriginalFile(
            @NonNull MultipartFile file,
            @NonNull String subfolder,
            @NonNull String safeId
    );

    /**
     * Загружает файл как поток с поддержкой legacy‑путей.
     * <p>
     * Алгоритм поиска: новый путь → старый путь → {@link FileNotFoundException}.
     *
     * @param fileId    идентификатор файла (последний сегмент пути)
     * @param subfolder подпапка
     * @return поток данных файла (клиент обязан закрыть)
     * @throws FileNotFoundException если файл не найден
     */
    @NonNull
    InputStream getFileAsStream(
            @NonNull String fileId,
            @NonNull String subfolder
    );

    /**
     * Сохраняет байты файла с датным префиксом.
     *
     * @param fileBytes байты файла (PDF или другой тип)
     * @param subfolder подпапка
     * @param safeId    уникальный идентификатор
     * @throws UploadFailedException при ошибках записи в хранилище
     */
    void saveFileFromBytes(
            @NonNull byte[] fileBytes,
            @NonNull String subfolder,
            @NonNull String safeId
    );

    /**
     * Возвращает список файлов в указанной подпапке.
     *
     * @param subfolder подпапка (логическая директория)
     * @return список файлов с информацией о них
     */
    @NonNull
    List<StoredFileInfo> listAllFiles(
            @NonNull String subfolder
    );

    /**
     * Ищет файлы по дате (используя датный префикс пути).
     *
     * @param subfolder подпапка
     * @param date      дата в формате {@link LocalDate}
     * @return список файлов за указанную дату
     */
    @NonNull
    List<StoredFileInfo> findFilesByDay(
            @NonNull String subfolder,
            @NonNull LocalDate date
    );

    /**
     * Ищет файлы по части имени.
     *
     * @param filenamePart фрагмент имени файла
     * @return список найденных файлов
     */
    @NonNull
    List<StoredFileInfo> findFilesByNamePart(
            @NonNull String filenamePart
    );

    /**
     * Возвращает файл как поток для прямой загрузки через HTTP.
     *
     * @param fileId    идентификатор файла
     * @param subfolder подпапка
     * @return ресурс для ResponseEntity
     */
    @NonNull
    InputStreamResource downloadFile(
            @NonNull String fileId,
            @NonNull String subfolder
    );

    /**
     * Возвращает поток по полному пути объекта в бакете.
     *
     * @param fullObjectPath полный путь в бакете (например, {@code pdfs/2025-01-01/abc123.pdf})
     * @return поток данных файла
     * @throws FileNotFoundException если объект не найден
     */
    @NonNull
    InputStream getFileAsStreamByFullPath(@NonNull String fullObjectPath);
}
