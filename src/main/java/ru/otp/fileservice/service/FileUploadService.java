package ru.otp.fileservice.service;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.UploadResponse;
import ru.otp.fileservice.exception.UploadFailedException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Сервис загрузки файлов в MinIO бакет.
 *
 * Формат сохранения: {@code subfolder/yyyy-MM-dd/safeId}
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    private final MinioClient minioClient;
    private final String bucket;
    private final ObjectKeyStrategy keyStrategy;
    private final FileIdGenerator fileIdGenerator;

    /**
     * Новый API: сохраняет MultipartFile и возвращает UploadResponse с objectName.
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder подпапка бакета
     * @return DTO с ID и базовой метаинформацией
     */
    @NonNull
    public UploadResponse storeFile(@NonNull MultipartFile file,
                                    @NonNull String subfolder) {
        if (file.isEmpty()) {
            throw new IllegalStateException("File is empty");
        }

        String originalFilename = file.getOriginalFilename();
        String safeId = fileIdGenerator.generate(originalFilename);
        String objectName = keyStrategy.buildDated(subfolder, safeId, LocalDate.now());

        log.info("Saving file: safeId={} -> objectName={}", safeId, objectName);

        try (InputStream is = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(is, file.getSize(), -1)
                            .contentType(file.getContentType() != null
                                    ? file.getContentType()
                                    : "application/octet-stream")
                            .build()
            );

            log.debug("File saved successfully to {}", objectName);
            String uploadDate = LocalDate.now().format(DateTimeFormatter.ISO_DATE);

            return new UploadResponse(
                    safeId,
                    originalFilename,
                    file.getSize(),
                    uploadDate
            );
        } catch (Exception e) {
            log.error("MinIO save failed for object={}", objectName, e);
            throw new UploadFailedException(safeId, e);
        }
    }

    @NonNull
    public String saveOriginalFile(@NonNull MultipartFile file,
                                   @NonNull String subfolder,
                                   @NonNull String safeId) {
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

    public void saveFileFromBytes(@NonNull byte[] fileBytes,
                                  @NonNull String subfolder,
                                  @NonNull String safeId) {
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
