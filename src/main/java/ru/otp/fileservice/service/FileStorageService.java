package ru.otp.fileservice.service;

import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;

/**
 * Интерфейс файлового хранилища.
 *
 * Контракт исключений:
 * - если объект не найден: PdfNotFoundException
 * - если проблемы с IO/хранилищем: PdfProcessingException
 * - поисковые методы при ошибке доступа кидают PdfProcessingException
 */
public interface FileStorageService {

    /**
     * Сохранение MultipartFile в хранилище.
     */
    String saveOriginalFile(MultipartFile file, String subfolder, String safeId);

    /**
     * Получение InputStream файла.
     */
    InputStream getFileAsStream(String fileId, String subfolder);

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
    List<StoredFileInfo> listAllFiles(String subfolder);

    /**
     * InputStreamResource для скачивания.
     */
    InputStreamResource downloadFile(String fileId, String subfolder);

    /**
     * InputStream по полному пути.
     */
    InputStream getFileAsStreamByFullPath(String fullObjectPath);

    /**
     * Поиск файлов за день.
     */
    List<StoredFileInfo> findFilesByDay(String subfolder, String date);
}
