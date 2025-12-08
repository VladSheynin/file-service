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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;

/**
 * Сервис для получения файлов из MinIO.
 * <p>
 * Поддерживает поиск по дате с fallback на legacy пути без даты.
 * Основная задача — обеспечить потоковую и байтовую загрузку файлов с обработкой ошибок.
 * <p>
 * Используется {@link ObjectKeyStrategy} для построения ключей объектов.
 *
 * <p><b>Пример использования:</b></p>
 * <pre>{@code
 * InputStream is = fileRetrievalService.getFileAsStream("fileId", "raw");
 * byte[] data = fileRetrievalService.getFile("fileId", "raw");
 * }</pre>
 *
 * @author Senior Java Developer
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileRetrievalService {

    /**
     * Клиент MinIO для операций с бакетом.
     */
    private final MinioClient minioClient;

    /**
     * Имя бакета в MinIO.
     */
    private final String bucket;

    /**
     * Стратегия построения ключей (dated и legacy).
     */
    private final ObjectKeyStrategy keyStrategy;

    /**
     * Возвращает InputStream файла, пытаясь сначала найти
     * в пути с датным префиксом, затем в legacy пути.
     * <p>
     * Клиент должен самостоятельно закрыть поток.
     *
     * @param fileId    идентификатор файла (последний сегмент пути)
     * @param subfolder подпапка в бакете (например, "raw")
     * @return InputStream файла
     * @throws FileNotFoundException если файл не найден по обоим путям
     * @throws FileStorageException  при ошибках доступа к MinIO
     */
    public @NonNull InputStream getFileAsStream(@NonNull String fileId, @NonNull String subfolder) {
        String newPath = keyStrategy.buildDated(subfolder, fileId, LocalDate.now());

        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(newPath).build());
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(newPath).build());
        } catch (Exception e) {
            String oldPath = keyStrategy.buildLegacy(subfolder, fileId);
            log.debug("New path not found, trying old path: {}", oldPath);

            try {
                return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(oldPath).build());
            } catch (Exception ex) {
                log.error("File not found: newPath={}, oldPath={}", newPath, oldPath, ex);
                throw new FileNotFoundException(fileId);
            }
        }
    }

    /**
     * Загружает весь файл в память и возвращает массив байт.
     *
     * @param fileId    идентификатор файла
     * @param subfolder подпапка в бакете
     * @return содержимое файла в виде массива байт
     * @throws FileStorageException при ошибках чтения из хранилища
     */
    public @NonNull byte[] getFile(@NonNull String fileId, @NonNull String subfolder) {
        try (InputStream is = getFileAsStream(fileId, subfolder)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            is.transferTo(buffer);
            return buffer.toByteArray();
        } catch (Exception e) {
            throw new FileStorageException("Failed to read file bytes: " + fileId, e);
        }
    }

    /**
     * Создаёт InputStreamResource для потоковой передачи файла клиенту.
     * Используется для формирования HTTP ответа с телом файла.
     *
     * @param fileId    идентификатор файла
     * @param subfolder подпапка в бакете
     * @return ресурс на входящий поток файла
     */
    public @NonNull InputStreamResource downloadFile(@NonNull String fileId, @NonNull String subfolder) {
        return new InputStreamResource(getFileAsStream(fileId, subfolder));
    }

    /**
     * Получает InputStream файла по полному пути объекта (без fallback).
     *
     * @param fullObjectPath полный путь объекта в бакете
     * @return InputStream данного объекта
     * @throws FileNotFoundException если объект не найден
     * @throws FileStorageException  при ошибках доступа к MinIO
     */
    public @NonNull InputStream getFileAsStreamByFullPath(@NonNull String fullObjectPath) {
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
}
