package ru.otp.fileservice.service;

import io.minio.*;
import io.minio.errors.*;
import io.minio.messages.Item;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
public class MinioFileStorageService implements FileStorageService {

    private final MinioClient minioClient;
    private final String bucket;

    public MinioFileStorageService(
            @Value("${minio.url:http://localhost:9000}") String url,
            @Value("${minio.access-key:minioadmin}") String accessKey,
            @Value("${minio.secret-key:minioadmin}") String secretKey,
            @Value("${minio.bucket:pdf-files}") String bucket) {

        this.minioClient = MinioClient.builder()
                .endpoint(url)
                .credentials(accessKey, secretKey)
                .build();
        this.bucket = bucket;
        initBucket();
    }

    private void initBucket() {
        try {
            if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("Created bucket: {}", bucket);
            }
        } catch (Exception e) {
            throw new RuntimeException("MinIO bucket init failed", e);
        }
    }

    /**
     * Сохранение MultipartFile в MinIO.
     * Путь: subfolder/yyyy-MM-dd/safeId
     */
    @Override
    public String saveOriginalFile(MultipartFile file, String subfolder, String safeId) {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId;

        log.info("Saving file: id={} -> objectName={}", safeId, objectName);

        try (InputStream is = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(is, file.getSize(), -1)
                            .contentType("application/pdf")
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
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String newPath = subfolder + "/" + datePrefix + "/" + fileId;

        try {
            // сначала пробуем новый путь
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(
                    GetObjectArgs.builder().bucket(bucket).object(newPath).build()
            );
        } catch (MinioException e) {
            // затем пробуем старый путь без даты
            String oldPath = subfolder + "/" + fileId;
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
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId;

        log.debug("Saving bytes to: {}", objectName);

        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(new ByteArrayInputStream(fileBytes), fileBytes.length, -1)
                            .contentType("application/pdf")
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
        return findFilesByNamePart(filenamePart).stream().findFirst();
    }

    /**
     * Поиск всех ID файлов по фрагменту имени (по последнему сегменту пути).
     */
    @Override
    public List<String> findFilesByNamePart(String namePart) {
        List<String> results = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .recursive(true)
                            .build());
            for (Result<Item> result : items) {
                Item item = result.get();
                String filename = item.objectName()
                        .substring(item.objectName().lastIndexOf('/') + 1);
                if (filename.toLowerCase().contains(namePart.toLowerCase())) {
                    results.add(filename); // id = последний сегмент пути
                }
            }
        } catch (Exception e) {
            log.error("Search by name failed: {}", namePart, e);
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
    public List<Map<String, Object>> listAllFiles(String subfolder) {
        List<Map<String, Object>> files = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(subfolder + "/")
                            .recursive(true)
                            .build());
            for (Result<Item> result : items) {
                Item item = result.get();
                Map<String, Object> fileInfo = new HashMap<>();
                String id = extractFileId(item.objectName());
                fileInfo.put("id", id);
                fileInfo.put("objectName", item.objectName());
                fileInfo.put("size", item.size());
                files.add(fileInfo);
            }
        } catch (Exception e) {
            log.error("Failed to list files in subfolder: {}", subfolder, e);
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
     */
    @Override
    public List<Map<String, Object>> findFilesByDay(String subfolder, String date) {
        List<Map<String, Object>> results = new ArrayList<>();
        String datePrefix = subfolder + "/" + date + "/";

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
                String filename = item.objectName()
                        .substring(item.objectName().lastIndexOf('/') + 1);

                Map<String, Object> fileInfo = new HashMap<>();
                fileInfo.put("id", filename);
                fileInfo.put("objectName", item.objectName());
                fileInfo.put("size", item.size());
                fileInfo.put("uploadDate", date);
                results.add(fileInfo);
            }
            log.info("Found {} files for date: {}", results.size(), date);
        } catch (Exception e) {
            log.error("Search by day failed for date: {}", date, e);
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
