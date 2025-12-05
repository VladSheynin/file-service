package ru.otp.fileservice.service;

import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FileStorageService {
    String saveOriginalFile(MultipartFile file, String subfolder, String safeId) throws IOException;

    // ✅ НОВЫЕ методы для PDFBox
    InputStream getFileAsStream(String fileId, String subfolder) throws IOException;
    void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId) throws IOException;

    Optional<String> findIdByOriginalFilename(String filenamePart);
    List<String> findFilesByNamePart(String namePart);
    byte[] getFile(String fileId, String subfolder) throws IOException;

    // ✅ Методы для контроллера
    List<Map<String, Object>> listAllFiles(String subfolder);
    InputStreamResource downloadFile(String fileId, String subfolder) throws IOException;

    InputStream getFileAsStreamByFullPath(String fullObjectPath) throws IOException;
    List<Map<String, Object>> findFilesByDay(String subfolder, String date);
}
