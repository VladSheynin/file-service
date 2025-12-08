package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;


/**
 * Реализация {@link FileStorageService}, основанная на MinIO.
 * Делегирует низкоуровневые операции существующим сервисам:
 * {@link FileUploadService}, {@link FileRetrievalService}, {@link FileSearchService}.
 */
@Service
@RequiredArgsConstructor
public class MinioFileStorageService implements FileStorageService {

    private final FileUploadService uploadService;
    private final FileRetrievalService retrievalService;
    private final FileSearchService searchService;

    @Override
    public @NotNull String saveOriginalFile(@NotNull MultipartFile file, @NotNull String subfolder, @NotNull String safeId) {
        return uploadService.saveOriginalFile(file, subfolder, safeId);
    }

    @Override
    public @NotNull InputStream getFileAsStream(@NotNull String fileId, @NotNull String subfolder) {
        return retrievalService.getFileAsStream(fileId, subfolder);
    }

    @Override
    public void saveFileFromBytes(byte @NotNull [] fileBytes, @NotNull String subfolder, @NotNull String safeId) {
        uploadService.saveFileFromBytes(fileBytes, subfolder, safeId);
    }

    @Override
    public @NotNull List<StoredFileInfo> listAllFiles(@NotNull String subfolder) {
        return searchService.listAllFiles(subfolder);
    }

    @Override
    public @NotNull List<StoredFileInfo> findFilesByDay(@NotNull String subfolder, @NotNull LocalDate date) {
        return searchService.findFilesByDay(subfolder, date);
    }

    @Override
    public @NotNull List<StoredFileInfo> findFilesByNamePart(@NotNull String filenamePart) {
        return searchService.findFilesByNamePart(filenamePart);
    }

    @Override
    public @NotNull InputStreamResource downloadFile(@NotNull String fileId, @NotNull String subfolder) {
        return retrievalService.downloadFile(fileId, subfolder);
    }

    @Override
    public @NotNull InputStream getFileAsStreamByFullPath(@NotNull String fullObjectPath) {
        return retrievalService.getFileAsStreamByFullPath(fullObjectPath);
    }
}
