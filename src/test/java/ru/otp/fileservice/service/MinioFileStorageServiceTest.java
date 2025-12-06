
package ru.otp.fileservice.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MinioFileStorageServiceTest {

    @Test
    void listAllFiles_notNull() {
        MinioFileStorageService storage = new MinioFileStorageService(
                "http://localhost:9000", "minioadmin", "minioadmin", "test");
        List<Map<String, Object>> result = storage.listAllFiles("pdfs");
        assertNotNull(result);
    }

    @Test
    void findFilesByDay_notNull() {
        MinioFileStorageService storage = new MinioFileStorageService(
                "http://localhost:9000", "minioadmin", "minioadmin", "test");
        List<Map<String, Object>> result = storage.findFilesByDay("pdfs", "2025-12-05");
        assertNotNull(result);
    }

    @Test
    void findFilesByNamePart_notNull() {
        MinioFileStorageService storage = new MinioFileStorageService(
                "http://localhost:9000", "minioadmin", "minioadmin", "test");
        List<String> result = storage.findFilesByNamePart("test");
        assertNotNull(result);
    }

    @Test
    void saveOriginalFile_returnsId() throws IOException {
        MinioFileStorageService storage = new MinioFileStorageService(
                "http://localhost:9000", "minioadmin", "minioadmin", "test");
        String result = storage.saveOriginalFile(null, "pdfs", "test-id");
        assertEquals("test-id", result);
    }
}
