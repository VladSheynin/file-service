package ru.otp.fileservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.exception.InvalidPageRangeException;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PdfPageService {

    private final FileStorageService storage;
    private static final String PDF_SUB = "pdfs";

    /**
     * Валидация имени файла: проверяет непустоту и отсутствие запрещённых символов.
     */
    private void validateFilename(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            throw new InvalidFilenameException("Filename cannot be null or empty");
        }

        String forbiddenPattern = "[/\\\\:*?\"<>|#%&+=@\\[\\] ]";
        if (filename.matches(".*" + forbiddenPattern + ".*")) {
            throw new InvalidFilenameException("Filename contains forbidden characters");
        }

        log.debug("Filename validated successfully: {}", filename);
    }

    /**
     * Очистка имени файла: заменяет запрещённые символы на подчёркивания.
     */
    private String sanitizeFilename(String filename) {
        return filename
                .replaceAll("[/\\\\:*?\"<>|#%&+=@\\[\\] ]", "_")
                .replaceAll("[^a-zA-Z0-9._-]", "_")
                .toLowerCase();
    }

    /**
     * Генерация безопасного ID на основе имени файла + UUID.
     */
    private String generateSafeId(String originalFilename) {
        String safeName = sanitizeFilename(originalFilename);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        return safeName + "--" + uuid;
    }

    /**
     * Загрузка PDF-файла и возврат только ID.
     */
    public String uploadAndSaveId(MultipartFile file) {
        String originalFilename = Objects.requireNonNull(file.getOriginalFilename(), "Filename required");
        validateFilename(originalFilename);

        String safeId = generateSafeId(originalFilename);
        storage.saveOriginalFile(file, PDF_SUB, safeId);

        log.info("File uploaded: '{}' -> ID: {}", originalFilename, safeId);
        return safeId;
    }

    /**
     * Загрузка PDF-файла с возвратом полной информации включая количество страниц.
     */
    public Map<String, Object> uploadAndGetPages(MultipartFile file) {
        String originalFilename = Objects.requireNonNull(file.getOriginalFilename(), "Filename required");
        validateFilename(originalFilename);

        String safeId = generateSafeId(originalFilename);
        storage.saveOriginalFile(file, PDF_SUB, safeId);

        Map<String, Object> result = new HashMap<>();
        result.put("id", safeId);
        result.put("filename", originalFilename);
        result.put("searchableName", safeId);
        result.put("size", file.getSize());
        result.put("totalPages", getTotalPages(safeId));

        log.info("File uploaded: '{}' -> ID: {} ({} pages)", originalFilename, safeId, result.get("totalPages"));
        return result;
    }

    /**
     * Поиск PDF-файлов по фрагменту имени.
     */
    public List<String> searchByFilename(String filenamePart) {
        return storage.findFilesByNamePart(filenamePart);
    }

    /**
     * Получение общего количества страниц в PDF-файле.
     */
    public int getTotalPages(String id) {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {

            int pages = document.getNumberOfPages();
            log.debug("Total pages in {}: {}", id, pages);
            return pages;

        } catch (IOException e) {
            log.error("Failed to read PDF pages for id={}", id, e);
            throw new PdfNotFoundException("PDF file not found or corrupted: " + id);
        }
    }

    /**
     * Извлечение одной страницы в отдельный PDF-файл и сохранение в хранилище.
     */
    public String extractSinglePage(String id, int page) {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument outputDoc = new PDDocument()) {

            validatePageNumber(page, document.getNumberOfPages());

            outputDoc.addPage(document.getPage(page - 1));

            String newId = generateSafeId(id + "_page_" + page);
            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                outputDoc.save(baos);
                storage.saveFileFromBytes(baos.toByteArray(), PDF_SUB, newId);
            }

            log.info("Extracted page {} from {} -> new ID: {}", page, id, newId);
            return newId;

        } catch (IOException e) {
            log.error("Failed to extract page {} from {}", page, id, e);
            throw new PdfProcessingException("Failed to extract page " + page + " from " + id, e);
        }
    }

    /**
     * Извлечение диапазона страниц в отдельный PDF-файл и сохранение в хранилище.
     */
    public String extractPages(String id, int start, int end) {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument outputDoc = new PDDocument()) {

            validatePageRange(start, end, document.getNumberOfPages());

            for (int i = start - 1; i < end; i++) {
                outputDoc.addPage(document.getPage(i));
            }

            String newId = generateSafeId(id + "_pages_" + start + "_" + end);
            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                outputDoc.save(baos);
                storage.saveFileFromBytes(baos.toByteArray(), PDF_SUB, newId);
            }

            log.info("Extracted pages {}-{} from {} -> new ID: {}", start, end, id, newId);
            return newId;

        } catch (IOException e) {
            log.error("Failed to extract pages {}-{} from {}", start, end, id, e);
            throw new PdfProcessingException("Failed to extract pages " + start + "-" + end + " from " + id, e);
        }
    }

    /**
     * Прямое извлечение одной страницы PDF в поток (без сохранения).
     */
    public InputStreamResource extractSinglePageDirect(String id, int page) {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument outputDoc = new PDDocument()) {

            validatePageNumber(page, document.getNumberOfPages());

            outputDoc.addPage(document.getPage(page - 1));

            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                outputDoc.save(baos);
                return new InputStreamResource(new ByteArrayInputStream(baos.toByteArray()));
            }

        } catch (IOException e) {
            log.error("Failed to extract page {} from {} directly", page, id, e);
            throw new PdfProcessingException("Failed to extract page " + page + " directly from " + id, e);
        }
    }

    /**
     * Прямое извлечение диапазона страниц PDF в поток (без сохранения).
     */
    public InputStreamResource extractPagesDirect(String id, int start, int end) {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is));
             PDDocument outputDoc = new PDDocument()) {

            validatePageRange(start, end, document.getNumberOfPages());

            for (int i = start - 1; i < end; i++) {
                outputDoc.addPage(document.getPage(i));
            }

            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                outputDoc.save(baos);
                return new InputStreamResource(new ByteArrayInputStream(baos.toByteArray()));
            }

        } catch (IOException e) {
            log.error("Failed to extract pages {}-{} from {} directly", start, end, id, e);
            throw new PdfProcessingException("Failed to extract pages " + start + "-" + end + " directly from " + id, e);
        }
    }

    /**
     * Валидация номера страницы.
     */
    private void validatePageNumber(int page, int totalPages) {
        if (page < 1 || page > totalPages) {
            throw new InvalidPageRangeException("Page " + page + " is out of range (1-" + totalPages + ")");
        }
    }

    /**
     * Валидация диапазона страниц.
     */
    private void validatePageRange(int start, int end, int totalPages) {
        if (start < 1 || end > totalPages || start > end) {
            throw new InvalidPageRangeException("Invalid page range " + start + "-" + end + " (1-" + totalPages + ")");
        }
    }

    public FileStorageService getStorage() {
        return storage;
    }
}
