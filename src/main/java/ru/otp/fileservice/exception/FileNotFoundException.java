package ru.otp.fileservice.exception;

public class FileNotFoundException extends FileStorageException {
    public FileNotFoundException(String fileId) {
        super("File not found: " + fileId, null);  // Добавлен null cause
    }

    public FileNotFoundException(String fileId, Throwable cause) {
        super("File not found: " + fileId, cause);  // Перегруженный конструктор
    }
}