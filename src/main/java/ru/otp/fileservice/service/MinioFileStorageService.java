package ru.otp.fileservice.service;

import io.minio.*;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Component
@Data
@ConfigurationProperties(prefix = "app.storage.minio")
public class MinioFileStorageService implements FileStorageService {

    private String url = "http://minio:9000";
    private String accessKey = "minioadmin";
    private String secretKey = "minioadmin";
    private String bucket = "pdf-files";
    private transient MinioClient minioClient;

    public MinioFileStorageService() {}

    // дополнительный конструктор для unit‑тестов
    public MinioFileStorageService(String url, String accessKey, String secretKey, String bucket) {
        this.url = url;
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.bucket = bucket;
        init(); // руками инициализируем MinioClient и bucket
    }

    @PostConstruct
    public void init() {
        this.minioClient = MinioClient.builder()
                .endpoint(url)
                .credentials(accessKey, secretKey)
                .build();
        initBucket();
        log.info("MinioFileStorageService initialized: url={}, bucket={}", url, bucket);
    }

    /**
     * Инициализация MinIO bucket (создаёт, если не существует).
     */
    private void initBucket() {
        try {
            if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("Created MinIO bucket: {}", bucket);
            }
        } catch (Exception e) {
            throw new RuntimeException("MinIO bucket initialization failed", e);
        }
    }

    /**
     * Сохранение MultipartFile в MinIO с префиксом даты.
     */
    @Override
    public String saveOriginalFile(MultipartFile file, String subfolder, String safeId) {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId + ".pdf";

        log.info("Saving file: {} -> {}", safeId, objectName);

        try (InputStream is = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(is, file.getSize(), -1)
                    .contentType("application/pdf")
                    .build());
            log.debug("File saved successfully in date folder: {}", datePrefix);
        } catch (Exception e) {
            log.error("MinIO save failed for fileId={}, object={}", safeId, objectName, e);
            throw new PdfProcessingException("Failed to save file to MinIO: " + safeId, e);
        }

        return safeId;
    }

    /**
     * Получение InputStream файла (пробует новый и старый пути).
     */
    @Override
    public InputStream getFileAsStream(String fileId, String subfolder) {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String newPath = subfolder + "/" + datePrefix + "/" + fileId + ".pdf";

        try {
            // Пробуем новый путь с датой
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(newPath).build());
        } catch (MinioException e) {
            String oldPath = subfolder + "/" + fileId + ".pdf";
            log.debug("New path not found, trying old path: {}", oldPath);
            try {
                return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(oldPath).build());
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
     * Получение InputStream по полному пути объекта.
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
     * Сохранение байтового массива в MinIO с префиксом даты.
     */
    @Override
    public void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId) {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId + ".pdf";

        log.debug("Saving bytes to: {}", objectName);

        try {
            minioClient.putObject(PutObjectArgs.builder()
                    .stream(new ByteArrayInputStream(fileBytes), fileBytes.length, -1)
                    .bucket(bucket)
                    .object(objectName)
                    .contentType("application/pdf")
                    .build());
            log.debug("Bytes saved successfully: {}", objectName);
        } catch (Exception e) {
            log.error("MinIO bytes save failed for safeId={}", safeId, e);
            throw new PdfProcessingException("Failed to save bytes to MinIO: " + safeId, e);
        }
    }

    /**
     * Поиск ID файлов по фрагменту имени.
     */
    @Override
    public Optional<String> findIdByOriginalFilename(String filenamePart) {
        return findFilesByNamePart(filenamePart).stream().findFirst();
    }

    /**
     * Поиск всех ID файлов по фрагменту имени.
     */
    @Override
    public List<String> findFilesByNamePart(String namePart) {
        List<String> results = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder().bucket(bucket).prefix("pdfs/").recursive(true).build());
            for (Result<Item> result : items) {
                Item item = result.get();
                if (item.objectName().toLowerCase().contains(namePart.toLowerCase()) &&
                        item.objectName().endsWith(".pdf")) {
                    String fileId = extractFileId(item.objectName());
                    results.add(fileId);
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
        } catch (IOException e) {
            throw new PdfProcessingException("Failed to read file bytes: " + fileId, e);
        }
    }

    /**
     * Список всех PDF файлов в поддиректории.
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
                if (item.objectName().endsWith(".pdf")) {
                    Map<String, Object> fileInfo = new HashMap<>();
                    fileInfo.put("id", extractFileId(item.objectName()));
                    fileInfo.put("objectName", item.objectName());
                    fileInfo.put("size", item.size());
                    files.add(fileInfo);
                }
            }
        } catch (Exception e) {
            log.error("Failed to list files in subfolder: {}", subfolder, e);
        }
        return files;
    }

    /**
     * InputStreamResource для скачивания файла.
     */
    @Override
    public InputStreamResource downloadFile(String fileId, String subfolder) {
        return new InputStreamResource(getFileAsStream(fileId, subfolder));
    }

    /**
     * Поиск PDF файлов за конкретный день.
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
                if (item.objectName().endsWith(".pdf")) {
                    Map<String, Object> fileInfo = new HashMap<>();
                    fileInfo.put("id", extractFileId(item.objectName()));
                    fileInfo.put("objectName", item.objectName());
                    fileInfo.put("size", item.size());
                    fileInfo.put("uploadDate", date);
                    results.add(fileInfo);
                }
            }
            log.info("Found {} files for date: {}", results.size(), date);
        } catch (Exception e) {
            log.error("Search by day failed for date: {}", date, e);
        }
        return results;
    }

    /**
     * Извлечение fileId из objectName.
     */
    private String extractFileId(String objectName) {
        String filename = objectName.substring(objectName.lastIndexOf('/') + 1);
        return filename.substring(0, filename.length() - 4);
    }
}
