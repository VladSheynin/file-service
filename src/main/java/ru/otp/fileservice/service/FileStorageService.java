package ru.otp.fileservice.service;

import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FileStorageService {

    String saveOriginalFile(MultipartFile file, String subfolder, String safeId);

    java.io.InputStream getFileAsStream(String fileId, String subfolder);

    void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId);

    Optional<String> findIdByOriginalFilename(String filenamePart);

    List<StoredFileInfo> findFilesByNamePart(String namePart);

    byte[] getFile(String fileId, String subfolder);

    // ✅ теперь типизировано DTO
    List<StoredFileInfo> listAllFiles(String subfolder);

    InputStreamResource downloadFile(String fileId, String subfolder);

    java.io.InputStream getFileAsStreamByFullPath(String fullObjectPath);

    // ✅ тоже DTO
    List<StoredFileInfo> findFilesByDay(String subfolder, LocalDate date);
}
