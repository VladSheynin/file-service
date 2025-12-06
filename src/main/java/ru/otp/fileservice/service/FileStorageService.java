package ru.otp.fileservice.service;

import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FileStorageService {

    /**
     * Сохранение MultipartFile в хранилище.
     */
    String saveOriginalFile(MultipartFile file, String subfolder, String safeId);

    /**
     * Получение InputStream файла.
     */
    java.io.InputStream getFileAsStream(String fileId, String subfolder);

    /**
     * Сохранение байтового массива в хранилище.
     */
    void saveFileFromBytes(byte[] fileBytes, String subfolder, String safeId);

    /**
     * Поиск ID по фрагменту имени файла.
     */
    Optional<String> findIdByOriginalFilename(String filenamePart);

    /**
     * Поиск всех ID по фрагменту имени.
     */
    List<String> findFilesByNamePart(String namePart);

    /**
     * Загрузка файла в байты.
     */
    byte[] getFile(String fileId, String subfolder);

    /**
     * Список всех файлов в поддиректории.
     */
    List<Map<String, Object>> listAllFiles(String subfolder);

    /**
     * InputStreamResource для скачивания.
     */
    InputStreamResource downloadFile(String fileId, String subfolder);

    /**
     * InputStream по полному пути.
     */
    java.io.InputStream getFileAsStreamByFullPath(String fullObjectPath);

    /**
     * Поиск файлов за день.
     */
    List<Map<String, Object>> findFilesByDay(String subfolder, String date);
}
