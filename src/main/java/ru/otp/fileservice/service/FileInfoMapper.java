
package ru.otp.fileservice.service;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import ru.otp.fileservice.dto.FileInfo;
import ru.otp.fileservice.dto.StoredFileInfo;

/**
 * Маппер для преобразования DTO файлового хранилища.
 *
 * <p><b>Назначение:</b> Нормализация метаданных MinIO для API ответов.</p>
 *
 * <p><b>Использование в контроллерах:</b></p>
 * <pre>{@code
 * List<StoredFileInfo> files = storage.findFilesByDay(...).stream()
 *     .map(fileInfoMapper::toFileInfo)
 *     .toList();
 * }</pre>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see StoredFileInfo - данные из MinIO
 * @see FileInfo - legacy DTO (не используется в этом методе)
 */
@Component
public class FileInfoMapper {

    /**
     * Создает копию StoredFileInfo для цепочек stream().
     *
     * <p>Метод предназначен для использования в {@code stream().map(fileInfoMapper::toFileInfo)}.
     * Гарантирует неизменность исходного объекта, возвращая новый экземпляр.</p>
     *
     * @param info StoredFileInfo DTO из сервисов хранилища
     * @return новый StoredFileInfo с идентичными данными
     */
    public @NonNull StoredFileInfo toFileInfo(@NonNull StoredFileInfo info) {
        return new StoredFileInfo(
                info.id(),
                info.objectName(),
                info.size(),
                info.uploadDate()
        );
    }
}