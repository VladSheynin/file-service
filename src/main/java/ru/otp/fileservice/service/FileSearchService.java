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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Сервис поиска и листинга файлов в MinIO бакете.
 *
 * <p><b>Особенности:</b></p>
 * <ul>
 *   <li>Полнотекстовый поиск по имени файла (рекурсивно)</li>
 *   <li>Поиск по префиксу даты (subfolder/yyyy-MM-dd/)</li>
 *   <li>Ограничения maxKeys для предотвращения OutOfMemory</li>
 * </ul>
 *
 * <p><b>Производительность:</b></p>
 * <ul>
 *   <li>findFilesByNamePart: max 100 файлов</li>
 *   <li>findFilesByDay/listAllFiles: max 1000 файлов</li>
 * </ul>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see FileRetrievalService для чтения файлов
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileSearchService {

    /**
     * Клиент MinIO для операций listObjects.
     */
    private final MinioClient minioClient;

    /**
     * Имя бакета для поиска.
     */
    private final String bucket;

    /**
     * Находит первый ID файла по фрагменту имени (регистронезависимо).
     *
     * @param filenamePart часть имени файла для поиска
     * @return Optional с первым найденным ID или empty
     */
    @NonNull
    public Optional<String> findIdByOriginalFilename(@NonNull String filenamePart) {
        return findFilesByNamePart(filenamePart).stream()
                .map(StoredFileInfo::id)
                .findFirst();
    }

    /**
     * Полнотекстовый поиск файлов по фрагменту имени (рекурсивно по всему бакету).
     * <p>Ограничение: максимум 100 файлов для предотвращения блокировок.</p>
     *
     * @param namePart фрагмент имени (case-insensitive)
     * @return список совпадающих файлов с метаданными
     * @throws FileStorageException при ошибках доступа к MinIO
     */
    @NonNull
    public List<StoredFileInfo> findFilesByNamePart(@NonNull String namePart) {
        List<StoredFileInfo> results = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .recursive(true)
                            .maxKeys(100)
                            .build()
            );

            for (Result<Item> result : items) {
                Item item = result.get();
                String objectName = item.objectName();
                String filename = objectName.substring(objectName.lastIndexOf('/') + 1);

                if (filename.toLowerCase().contains(namePart.toLowerCase())) {
                    String uploadedAt = item.lastModified() != null ? item.lastModified().toString() : null;
                    results.add(new StoredFileInfo(filename, objectName, item.size(), uploadedAt));
                }
            }
        } catch (Exception e) {
            log.error("Search by name failed: {}", namePart, e);
            throw new FileStorageException("Failed to search files by name: " + namePart, e);
        }
        return results;
    }

    /**
     * Находит все файлы за конкретный день по префиксу subfolder/yyyy-MM-dd/.
     *
     * @param subfolder подпапка (например "raw")
     * @param date точная дата поиска
     * @return файлы только за указанную дату (max 1000)
     * @throws FileStorageException при ошибках MinIO
     */
    @NonNull
    public List<StoredFileInfo> findFilesByDay(@NonNull String subfolder, @NonNull LocalDate date) {
        List<StoredFileInfo> results = new ArrayList<>();
        String datePrefix = subfolder + "/" + date.toString() + "/";

        log.info("Searching files in prefix: {}", datePrefix);
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(datePrefix)
                            .recursive(false)
                            .maxKeys(1000)
                            .build()
            );

            for (Result<Item> result : items) {
                Item item = result.get();
                String objectName = item.objectName();
                String filename = objectName.substring(objectName.lastIndexOf('/') + 1);
                results.add(new StoredFileInfo(filename, objectName, item.size(), date.toString()));
            }
            log.info("Found {} files for date: {}", results.size(), date.toString());
        } catch (Exception e) {
            log.error("Search by day failed for date: {}", date.toString(), e);
            throw new FileStorageException("Failed to search files by day: " + date.toString(), e);
        }
        return results;
    }

    /**
     * Возвращает все файлы в поддиректории (рекурсивно, max 1000 файлов).
     *
     * @param subfolder подпапка для листинга (например "raw/")
     * @return список файлов с метаданными
     * @throws FileStorageException при ошибках доступа
     */
    @NonNull
    public List<StoredFileInfo> listAllFiles(@NonNull String subfolder) {
        List<StoredFileInfo> files = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(subfolder + "/")
                            .recursive(true)
                            .maxKeys(1000)
                            .build()
            );

            for (Result<Item> result : items) {
                Item item = result.get();
                String id = extractFileId(item.objectName());
                String uploadedAt = item.lastModified() != null ? item.lastModified().toString() : null;
                files.add(new StoredFileInfo(id, item.objectName(), item.size(), uploadedAt));
            }
        } catch (Exception e) {
            log.error("List files failed for subfolder: {}", subfolder, e);
            throw new FileStorageException("Failed to list files: " + subfolder, e);
        }
        return files;
    }

    /**
     * Извлекает ID файла из полного пути объекта (последний сегмент).
     *
     * @param objectName полный путь в бакете
     * @return имя файла без пути
     */
    private String extractFileId(String objectName) {
        return objectName.substring(objectName.lastIndexOf('/') + 1);
    }
}
