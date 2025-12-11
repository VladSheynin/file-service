package ru.otp.fileservice.exception;

import org.springframework.lang.NonNull;
import ru.otp.fileservice.service.storage.FileUploadService;

/**
 * Исключение, сигнализирующее о неудачной загрузке файла в хранилище.
 *
 * <p><b>Сценарии возникновения:</b></p>
 * <ul>
 *   <li>MinIO недоступен (network timeout, service down)</li>
 *   <li>Недостаточно прав на бакет</li>
 *   <li>Превышен лимит размера объекта</li>
 *   <li>IO ошибки при чтении MultipartFile</li>
 *   <li>Некорректный objectName (слишком длинный, содержит запрещённые символы)</li>
 * </ul>
 *
 * <p><b>Использование:</b></p>
 * <pre>{@code
 * try {
 *     fileUploadService.saveOriginalFile(file, "raw", safeId);
 * } catch (UploadFailedException e) {
 *     // Логируем + возвращаем 500 клиенту
 *     log.error("Upload failed: {}", safeId, e);
 *     throw new ResponseStatusException(500, "File upload failed");
 * }
 * }</pre>
 *
 * <p><b>Root Cause:</b> всегда содержит оригинальное исключение MinIO/IO</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see FileUploadService#saveOriginalFile
 * @see FileUploadService#saveFileFromBytes
 */
public class UploadFailedException extends FileStorageException {

    /**
     * Создаёт исключение с контекстом fileId и root cause.
     *
     * @param fileId уникальный идентификатор файла (safeId/UUID)
     * @param cause оригинальное исключение (MinioException, IOException)
     */
    public UploadFailedException(@NonNull String fileId, @NonNull Throwable cause) {
        super("Upload failed for file ID: " + fileId, cause);
    }
}
