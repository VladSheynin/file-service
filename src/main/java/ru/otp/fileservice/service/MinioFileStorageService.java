package ru.otp.fileservice.service;

import io.minio.*;
import io.minio.errors.*;
import io.minio.messages.Item;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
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
                log.info("✅ Created bucket: {}", bucket);
            }
        } catch (Exception e) {
            throw new RuntimeException("MinIO bucket init failed", e);
        }
    }

    @Override
    public String saveOriginalFile(MultipartFile file, String subfolder, String safeId) throws IOException {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId + ".pdf";

        log.info("💾 Сохранение: {} → {}", safeId, objectName);

        try (InputStream is = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(is, file.getSize(), -1)
                    .contentType("application/pdf")
                    .build());
            log.info("✅ Сохранено в папку даты: {}", datePrefix);
        } catch (Exception e) {
            log.error("❌ MinIO save error: {}", e.getMessage());
            throw new IOException("MinIO save failed", e);
        }
        return safeId;
    }

    @Override
    public InputStream getFileAsStream(String fileId, String subfolder) throws IOException {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String newPath = subfolder + "/" + datePrefix + "/" + fileId + ".pdf";

        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("✅ Новый путь найден: {}", newPath);
            return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(newPath).build());
        } catch (ErrorResponseException | InsufficientDataException | InternalException |
                 InvalidKeyException | InvalidResponseException | NoSuchAlgorithmException |
                 ServerException | XmlParserException e) {
            String oldPath = subfolder + "/" + fileId + ".pdf";
            log.debug("Новый путь не найден, используем старый: {}", oldPath);
            try {
                return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(oldPath).build());
            } catch (Exception ex) {
                log.error("❌ Файл не найден: {} / {}", newPath, oldPath);
                throw new IOException("Stream failed: " + fileId, ex);
            }
        }
    }

    // ✅ ✅ ДОБАВЛЕННЫЙ МЕТОД (ЕДИНСТВЕННОЕ ИЗМЕНЕНИЕ!)
    @Override
    public InputStream getFileAsStreamByFullPath(String fullObjectPath) throws IOException {
        log.debug("🔍 Полный путь: {}", fullObjectPath);
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(fullObjectPath)
                            .build()
            );
        } catch (ErrorResponseException | InsufficientDataException | InternalException |
                 InvalidKeyException | InvalidResponseException | NoSuchAlgorithmException |
                 ServerException | XmlParserException e) {
            log.error("❌ Ошибка чтения полного пути '{}': {}", fullObjectPath, e.getMessage());
            throw new IOException("Stream failed by full path: " + fullObjectPath, e);
        }
    }


    @Override
    public void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId) throws IOException {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String objectName = subfolder + "/" + datePrefix + "/" + safeId + ".pdf";

        try {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(new ByteArrayInputStream(fileBytes), fileBytes.length, -1)
                    .contentType("application/pdf")
                    .build());
            log.info("✅ Сохранены байты: {}", objectName);
        } catch (Exception e) {
            log.error("❌ MinIO bytes save error: {}", e.getMessage());
            throw new IOException("MinIO bytes save failed", e);
        }
    }

    @Override
    public Optional<String> findIdByOriginalFilename(String filenamePart) {
        return findFilesByNamePart(filenamePart).stream().findFirst();
    }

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
                    String fileId = extractFileId(item.objectName(), "pdfs/");
                    results.add(fileId);
                }
            }
        } catch (Exception e) {
            log.error("Search error: {}", e.getMessage());
        }
        return results;
    }

    @Override
    public byte[] getFile(String fileId, String subfolder) throws IOException {
        try (InputStream is = getFileAsStream(fileId, subfolder)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            is.transferTo(buffer);
            return buffer.toByteArray();
        }
    }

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
                    fileInfo.put("id", extractFileId(item.objectName(), subfolder + "/"));
                    fileInfo.put("objectName", item.objectName());
                    fileInfo.put("size", item.size());
                    files.add(fileInfo);
                }
            }
        } catch (Exception e) {
            log.error("List error: {}", e.getMessage());
        }
        return files;
    }

    @Override
    public InputStreamResource downloadFile(String fileId, String subfolder) throws IOException {
        return new InputStreamResource(getFileAsStream(fileId, subfolder));
    }

    @Override
    public List<Map<String, Object>> findFilesByDay(String subfolder, String date) {
        List<Map<String, Object>> results = new ArrayList<>();
        String datePrefix = subfolder + "/" + date + "/";

        log.info("🔍 Поиск в префиксе: {}", datePrefix);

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
                    fileInfo.put("id", extractFileId(item.objectName(), datePrefix));
                    fileInfo.put("objectName", item.objectName());
                    fileInfo.put("size", item.size());
                    fileInfo.put("uploadDate", date);
                    results.add(fileInfo);
                }
            }
            log.info("✅ Найдено {} файлов за {}", results.size(), date);
        } catch (Exception e) {
            log.error("Ошибка поиска за {}: {}", date, e.getMessage());
        }
        return results;
    }

    private String extractFileId(String objectName, String prefix) {
        if (objectName.startsWith(prefix)) {
            String filenameWithExt = objectName.substring(prefix.length());
            return filenameWithExt.substring(0, filenameWithExt.length() - 4);
        }
        String filename = objectName.substring(objectName.lastIndexOf('/') + 1);
        return filename.substring(0, filename.length() - 4);
    }
}
