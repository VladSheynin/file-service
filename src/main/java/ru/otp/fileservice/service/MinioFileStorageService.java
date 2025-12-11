package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;

/**
 * Реализация {@link FileStorageService}, основанная на MinIO.
 * Делегирует низкоуровневые операции существующим сервисам:
 * {@link FileUploadService}, {@link FileRetrievalService}, {@link FileSearchService}. [file:52]
 */
@Service
@RequiredArgsConstructor
public class MinioFileStorageService implements FileStorageService {

    private final FileUploadService uploadService;
    private final FileRetrievalService retrievalService;
    private final FileSearchService searchService;

    /**
     * Новый метод: сохраняет файл и возвращает полное имя объекта (objectName) и метаданные. [file:51]
     */
    @Override
    public @NotNull UploadResponse storeFile(@NotNull MultipartFile file,
                                             @NotNull String subfolder) {
        return uploadService.storeFile(file, subfolder);
    }

    @Override
    public @NotNull String saveOriginalFile(@NotNull MultipartFile file,
                                            @NotNull String subfolder,
                                            @NotNull String safeId) {
        return uploadService.saveOriginalFile(file, subfolder, safeId);
    }

    @Override
    public @NotNull InputStream getFileAsStream(@NotNull String fileId,
                                                @NotNull String subfolder) {
        return retrievalService.getFileAsStream(fileId, subfolder);
    }

    @Override
    public void saveFileFromBytes(byte @NotNull [] fileBytes,
                                  @NotNull String subfolder,
                                  @NotNull String safeId) {
        uploadService.saveFileFromBytes(fileBytes, subfolder, safeId);
    }

    /**
     * Список файлов в подпапке. Каждый элемент содержит objectName. [file:51]
     */
    @Override
    public @NotNull List<StoredFileInfo> listFiles(@NotNull String subfolder) {
        return searchService.listAllFiles(subfolder);
    }

    @Override
    public @NotNull List<StoredFileInfo> listFilesByDate(@NotNull LocalDate uploadDate,
                                                         @NotNull String subfolder) {
        return searchService.findFilesByDay(subfolder, uploadDate);
    }

    @Override
    public @NotNull List<StoredFileInfo> searchByName(@NotNull String namePart,
                                                      @NotNull String subfolder) {
        return searchService.findFilesByNamePart(namePart);
    }

    /**
     * Скачивание по полному objectName (путь + имя). [file:51]
     */
    @Override
    public @NotNull InputStreamResource downloadFile(@NotNull String objectName) {
        return retrievalService.downloadFileByFullPath(objectName);
    }

    // Если где‑то ещё используется напрямую:
    public @NotNull InputStream getFileAsStreamByFullPath(@NotNull String fullObjectPath) {
        return retrievalService.getFileAsStreamByFullPath(fullObjectPath);
    }
}
