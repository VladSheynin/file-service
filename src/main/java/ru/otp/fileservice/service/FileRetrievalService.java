package ru.otp.fileservice.service;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.exception.FileStorageException;

import java.io.InputStream;
import java.time.LocalDate;

/**
 * Сервис для получения файлов из MinIO.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileRetrievalService {

    private final MinioClient minioClient;
    private final String bucket;
    private final ObjectKeyStrategy keyStrategy;

    @NonNull
    public InputStream getFileAsStream(@NonNull String fileId,
                                       @NonNull String subfolder) {
        String newPath = keyStrategy.buildDated(subfolder, fileId, LocalDate.now());
        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(
                    GetObjectArgs.builder().bucket(bucket).object(newPath).build()
            );
        } catch (Exception e) {
            String oldPath = keyStrategy.buildLegacy(subfolder, fileId);
            log.debug("New path not found, trying old path: {}", oldPath);
            try {
                return minioClient.getObject(
                        GetObjectArgs.builder().bucket(bucket).object(oldPath).build()
                );
            } catch (Exception ex) {
                log.error("File not found: newPath={}, oldPath={}", newPath, oldPath, ex);
                throw new FileNotFoundException(fileId);
            }
        }
    }

    @NonNull
    public InputStreamResource downloadFile(@NonNull String fileId,
                                            @NonNull String subfolder) {
        return new InputStreamResource(getFileAsStream(fileId, subfolder));
    }

    /**
     * Получить поток по полному objectName (без fallback).
     */
    @NonNull
    public InputStream getFileAsStreamByFullPath(@NonNull String fullObjectPath) {
        log.debug("Getting file by full path: {}", fullObjectPath);
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder().bucket(bucket).object(fullObjectPath).build()
            );
        } catch (Exception e) {
            log.error("Failed to read full path '{}'", fullObjectPath, e);
            throw new FileNotFoundException(fullObjectPath);
        }
    }

    /**
     * Новый метод: скачать файл как InputStreamResource по objectName.
     */
    @NonNull
    public InputStreamResource downloadFileByFullPath(@NonNull String fullObjectPath) {
        return new InputStreamResource(getFileAsStreamByFullPath(fullObjectPath));
    }
}
