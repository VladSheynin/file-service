package ru.otp.fileservice.service;

import io.minio.*;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioFileStorageService implements FileStorageService {

    private static final String CONTENT_TYPE_PDF = "application/pdf";

    private final MinioClient minioClient;
    private final String bucket;
    private final ObjectKeyStrategy keyStrategy;

    /**
     * Сохранение MultipartFile в MinIO.
     * Путь: subfolder/yyyy-MM-dd/safeId
     */
    @Override
    public String saveOriginalFile(MultipartFile file, String subfolder, String safeId) {
        String objectName = keyStrategy.buildDated(subfolder, safeId, LocalDate.now());

        log.info("Saving file: id={} -> objectName={}", safeId, objectName);

        try (InputStream is = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(is, file.getSize(), -1)
                            .contentType(CONTENT_TYPE_PDF)
                            .build()
            );
            log.debug("File saved successfully to {}", objectName);
        } catch (Exception e) {
            log.error("MinIO save failed for id={}, object={}", safeId, objectName, e);
            throw new PdfProcessingException("Failed to save file to MinIO: " + safeId, e);
        }

        return safeId;
    }

    /**
     * Получение InputStream файла.
     * Пытаемся найти по сегодняшней дате, если не нашли — по старому пути без даты.
     */
    @Override
    public InputStream getFileAsStream(String fileId, String subfolder) {
        String newPath = keyStrategy.buildDated(subfolder, fileId, LocalDate.now());

        try {
            // сначала пробуем новый путь
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(
                    GetObjectArgs.builder().bucket(bucket).object(newPath).build()
            );
        } catch (MinioException e) {
            // затем пробуем старый путь без даты
            String oldPath = keyStrategy.buildLegacy(subfolder, fileId);
            log.debug("New path not found, trying old path: {}", oldPath);
            try {
                return minioClient.getObject(
                        GetObjectArgs.builder().bucket(bucket).object(oldPath).build()
                );
            } catch (MinioException ex) {
                log.error("File not found: newPath={}, oldPath={}", newPath, oldPath);
                throw new PdfNotFoundException("File not found in MinIO: " + fileId);
            } catch (Exception ex) {
                throw new PdfProcessingException("Failed to read file from MinIO: " + fileId, ex);
            }
        } catch (Exception e) {
            throw new PdfProcessingException("Failed to access MinIO stream: " + fileId, e);
        }
    }

    /**
     * Сохранение байтового массива в MinIO.
     */
    @Override
    public void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId) {
        String objectName = keyStrategy.buildDated(subfolder, safeId, LocalDate.now());

        log.debug("Saving bytes to: {}", objectName);

        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(new ByteArrayInputStream(fileBytes), fileBytes.length, -1)
                            .contentType(CONTENT_TYPE_PDF)
                            .build()
            );
            log.debug("Bytes saved successfully: {}", objectName);
        } catch (Exception e) {
            log.error("MinIO bytes save failed for id={}", safeId, e);
            throw new PdfProcessingException("Failed to save bytes to MinIO: " + safeId, e);
        }
    }

    /**
     * Поиск ID по фрагменту исходного имени (обёртка над findFilesByNamePart).
     */
    @Override
    public Optional<String> findIdByOriginalFilename(String filenamePart) {
        return findFilesByNamePart(filenamePart).stream()
                .map(StoredFileInfo::id)
                .findFirst();
    }

    /**
     * Поиск всех ID файлов по фрагменту имени (по последнему сегменту пути).
     * При ошибке доступа к MinIO кидает PdfProcessingException.
     */
    @Override
    public List<StoredFileInfo> findFilesByNamePart(String namePart) {
        List<StoredFileInfo> results = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .recursive(true)
                            .build());

            for (Result<Item> result : items) {
                Item item = result.get();
                String objectName = item.objectName();
                String filename = objectName.substring(objectName.lastIndexOf('/') + 1);

                if (filename.toLowerCase().contains(namePart.toLowerCase())) {

                    String uploadedAt = item.lastModified() != null
                            ? item.lastModified().toString()
                            : null;

                    results.add(new StoredFileInfo(
                            filename,      // id
                            objectName,    // originalName / путь
                            item.size(),
                            uploadedAt
                    ));
                }
            }
        } catch (Exception e) {
            log.error("Search by name failed: {}", namePart, e);
            throw new PdfProcessingException("Failed to search files by name: " + namePart, e);
        }
        return results;
    }

    /**
     * Загрузка файла в байты.
     */
    @Override
    public byte[] getFile(String fileId, String subfolder) {
        try (InputStream is = getFileAsStream(fileId, subfolder)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            is.transferTo(buffer);
            return buffer.toByteArray();
        } catch (Exception e) {
            throw new PdfProcessingException("Failed to read file bytes: " + fileId, e);
        }
    }

    /**
     * Список всех файлов в поддиректории.
     */
    @Override
    public List<StoredFileInfo> listAllFiles(String subfolder) {
        List<StoredFileInfo> files = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(subfolder + "/")
                            .recursive(true)
                            .build());

            for (Result<Item> result : items) {
                Item item = result.get();
                String id = extractFileId(item.objectName());

                String uploadedAt = item.lastModified() != null
                        ? item.lastModified().toString()
                        : null;

                files.add(new StoredFileInfo(
                        id,
                        item.objectName(),
                        item.size(),
                        uploadedAt
                ));
            }
        } catch (Exception e) {
            // ...
        }
        return files;
    }

    /**
     * InputStreamResource для скачивания.
     */
    @Override
    public InputStreamResource downloadFile(String fileId, String subfolder) {
        return new InputStreamResource(getFileAsStream(fileId, subfolder));
    }

    /**
     * InputStream по полному пути объекта.
     */
    @Override
    public InputStream getFileAsStreamByFullPath(String fullObjectPath) {
        log.debug("Getting file by full path: {}", fullObjectPath);
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(fullObjectPath)
                            .build()
            );
        } catch (MinioException e) {
            log.error("Failed to read full path '{}': {}", fullObjectPath, e.getMessage());
            throw new PdfNotFoundException("File not found by full path: " + fullObjectPath);
        } catch (Exception e) {
            throw new PdfProcessingException("Failed to read file from MinIO by full path", e);
        }
    }

    /**
     * Поиск файлов за конкретный день (по префиксу subfolder/yyyy-MM-dd/).
     * При ошибке доступа к MinIO кидает PdfProcessingException.
     */
    @Override
    public List<StoredFileInfo> findFilesByDay(String subfolder, LocalDate date) {
        List<StoredFileInfo> results = new ArrayList<>();
        String dateStr = date.toString();
        String datePrefix = subfolder + "/" + dateStr + "/";

        log.info("Searching files in prefix: {}", datePrefix);

        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(datePrefix)
                            .recursive(false)
                            .build());

            for (Result<Item> result : items) {
                Item item = result.get();
                String objectName = item.objectName();
                String filename = objectName.substring(objectName.lastIndexOf('/') + 1);

                results.add(new StoredFileInfo(
                        filename,
                        objectName,
                        item.size(),
                        dateStr
                ));
            }

            log.info("Found {} files for date: {}", results.size(), dateStr);
        } catch (Exception e) {
            log.error("Search by day failed for date: {}", dateStr, e);
            throw new PdfProcessingException("Failed to search files by day: " + dateStr, e);
        }

        return results;
    }

    /**
     * ID = последний сегмент пути.
     */
    private String extractFileId(String objectName) {
        return objectName.substring(objectName.lastIndexOf('/') + 1);
    }
}
