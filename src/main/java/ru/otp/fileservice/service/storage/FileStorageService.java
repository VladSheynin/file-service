package ru.otp.fileservice.service.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.exception.UploadFailedException;
import ru.otp.fileservice.service.facade.FileStorageFacade;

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
 * {@code subfolder/yyyy-MM-dd/safeId.ext}
 */
@Schema(description = "Сервис файлового хранилища MinIO/S3")
public interface FileStorageService {

    /**
     * Сохраняет исходный файл в хранилище с датным префиксом и возвращает
     * полное имя объекта ({@code objectName}) и метаданные.
     * <p>
     * Это «новый» метод, которым пользуется {@link FileStorageFacade}.
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder подпапка (например, {@code raw}, {@code processed}, {@code pdfs})
     * @return DTO с полным {@code objectName} и вспомогательной информацией
     * @throws UploadFailedException при ошибках сохранения
     * @throws IllegalArgumentException если {@code file} пустой или {@code null}
     */
    @NonNull
    UploadResponse storeFile(
            @NonNull MultipartFile file,
            @NonNull String subfolder
    );

    /**
     * Сохраняет исходный файл в хранилище с датным префиксом (legacy‑вариант).
     * <p>
     * Оставлен для обратной совместимости существующего кода, который ожидает safeId.
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder подпапка
     * @param safeId    уникальный безопасный идентификатор (UUID без дефисов)
     * @return safeId файла
     * @throws UploadFailedException при ошибках сохранения
     * @throws IllegalArgumentException если {@code file} пустой или {@code null}
     */
    @NonNull
    String saveOriginalFile(
            @NonNull MultipartFile file,
            @NonNull String subfolder,
            @NonNull String safeId
    );

    /**
     * Загружает файл как поток по полному {@code objectName}.
     *
     * @param objectName полный путь объекта в бакете
     * @return поток данных файла (клиент обязан закрыть)
     * @throws FileNotFoundException если файл не найден
     */
    @NonNull
    InputStreamResource downloadFile(@NonNull String objectName);

    /**
     * Загружает файл как поток с поддержкой legacy‑путей.
     * <p>
     * Алгоритм поиска: новый путь → старый путь → {@link FileNotFoundException}.
     *
     * @param fileId   идентификатор файла (последний сегмент пути)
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
     * @return список файлов с информацией о них (включая {@code objectName})
     */
    @NonNull
    List<StoredFileInfo> listFiles(@NonNull String subfolder);

    /**
     * Возвращает список файлов, загруженных в указанную дату, в рамках подпапки.
     *
     * @param uploadDate дата загрузки
     * @param subfolder  подпапка
     * @return список файлов
     */
    @NonNull
    List<StoredFileInfo> listFilesByDate(
            @NonNull LocalDate uploadDate,
            @NonNull String subfolder
    );

    /**
     * Ищет файлы по части имени внутри подпапки.
     *
     * @param namePart  часть человекочитаемого имени
     * @param subfolder подпапка
     * @return список найденных файлов
     */
    @NonNull
    List<StoredFileInfo> searchByName(
            @NonNull String namePart,
            @NonNull String subfolder
    );
}
