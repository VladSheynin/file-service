package ru.otp.fileservice.service;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.UploadFailedException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.LocalDate;

/**
 * Сервис загрузки файлов в MinIO бакет.
 *
 * <p><b>Формат сохранения:</b> {@code subfolder/yyyy-MM-dd/safeId.pdf}</p>
 * <p><b>Поддерживаемые типы:</b> PDF (content-type: application/pdf)</p>
 *
 * <p><b>Использование:</b></p>
 * <pre>{@code
 * String safeId = fileIdGenerator.generate(originalFilename);
 * fileUploadService.saveOriginalFile(multipartFile, "raw", safeId);
 * }</pre>
 *
 * @author Senior Java Developer
 * @since 1.0
 * @see FileRetrievalService для чтения файлов
 * @see ObjectKeyStrategy для формирования путей
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    /**
     * Клиент MinIO для операций putObject.
     */
    private final MinioClient minioClient;

    /**
     * Имя целевого бакета.
     */
    private final String bucket;

    /**
     * Стратегия построения ключей объектов с датным префиксом.
     */
    private final ObjectKeyStrategy keyStrategy;

    /**
     * Сохраняет MultipartFile в MinIO с автоматическим формированием пути.
     *
     * <p>Путь: {@code subfolder/yyyy-MM-dd/safeId}</p>
     *
     * @param file MultipartFile из HTTP запроса
     * @param subfolder подпапка бакета ("raw", "processed")
     * @param safeId уникальный безопасный идентификатор (UUID)
     * @return safeId (для совместимости с интерфейсом)
     * @throws UploadFailedException при ошибках MinIO или IO
     * @throws IllegalStateException если файл пустой
     */
    @NonNull
    public String saveOriginalFile(@NonNull MultipartFile file, @NonNull String subfolder, @NonNull String safeId) {
        String objectName = keyStrategy.buildDated(subfolder, safeId, LocalDate.now());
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
            return safeId;
        } catch (Exception e) {
            log.error("MinIO save failed for id={}, object={}", safeId, objectName, e);
            throw new UploadFailedException(safeId, e);
        }
    }

    /**
     * Сохраняет массив байт как файл в MinIO.
     *
     * <p>Используется для сохранения обработанных/генерированных файлов.
     * Путь формируется аналогично: {@code subfolder/yyyy-MM-dd/safeId}</p>
     *
     * @param fileBytes байты файла (PDF и др.)
     * @param subfolder подпапка бакета
     * @param safeId уникальный идентификатор
     * @throws UploadFailedException при ошибках MinIO
     * @throws IllegalArgumentException если fileBytes пустой
     */
    public void saveFileFromBytes(@NonNull byte[] fileBytes, @NonNull String subfolder, @NonNull String safeId) {
        String objectName = keyStrategy.buildDated(subfolder, safeId, LocalDate.now());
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
            throw new UploadFailedException(safeId, e);
        }
    }
}
