package ru.otp.fileservice.service;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.FileStorageException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Сервис поиска и листинга файлов в MinIO бакете.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileSearchService {

    private final MinioClient minioClient;
    private final String bucket;

    /**
     * Список всех файлов в подпапке (префикс subfolder/).
     */
    @NonNull
    public List<StoredFileInfo> listAllFiles(@NonNull String subfolder) {
        String prefix = subfolder.endsWith("/") ? subfolder : subfolder + "/";
        return listByPrefix(prefix);
    }

    /**
     * Файлы за конкретный день: subfolder/yyyy-MM-dd/.
     */
    @NonNull
    public List<StoredFileInfo> findFilesByDay(@NonNull String subfolder,
                                               @NonNull LocalDate date) {
        String dateStr = date.format(DateTimeFormatter.ISO_DATE);
        String prefix = (subfolder.endsWith("/") ? subfolder : subfolder + "/") + dateStr + "/";
        return listByPrefix(prefix);
    }

    /**
     * Поиск по части имени файла (хвост objectName) внутри всего бакета.
     */
    @NonNull
    public List<StoredFileInfo> findFilesByNamePart(@NonNull String namePart) {
        String lowered = namePart.toLowerCase();
        List<StoredFileInfo> result = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .recursive(true)
                            .build()
            );
            for (Result<Item> res : items) {
                Item item = res.get();
                String objectName = item.objectName();
                String filename = extractFilename(objectName);
                if (filename.toLowerCase().contains(lowered)) {
                    result.add(new StoredFileInfo(
                            filename,
                            objectName,
                            item.size(),
                            extractUploadDate(objectName)
                    ));
                    if (result.size() >= 100) {
                        break;
                    }
                }
            }
            return result;
        } catch (Exception e) {
            log.error("Error while searching files by namePart={}", namePart, e);
            throw new FileStorageException("Failed to search files", e);
        }
    }

    @NonNull
    private List<StoredFileInfo> listByPrefix(@NonNull String prefix) {
        List<StoredFileInfo> result = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(prefix)
                            .recursive(true)
                            .build()
            );
            for (Result<Item> res : items) {
                Item item = res.get();
                String objectName = item.objectName();
                result.add(new StoredFileInfo(
                        extractFilename(objectName),
                        objectName,
                        item.size(),
                        extractUploadDate(objectName)
                ));
            }
            return result;
        } catch (Exception e) {
            log.error("Error while listing files for prefix={}", prefix, e);
            throw new FileStorageException("Failed to list files", e);
        }
    }

    @NonNull
    private String extractFilename(@NonNull String objectName) {
        int idx = objectName.lastIndexOf('/');
        return idx >= 0 ? objectName.substring(idx + 1) : objectName;
    }

    @NonNull
    private String extractUploadDate(@NonNull String objectName) {
        // Ожидаем формат subfolder/yyyy-MM-dd/...
        String[] parts = objectName.split("/");
        if (parts.length >= 3) {
            return parts[1];
        }
        return "";
    }
}
