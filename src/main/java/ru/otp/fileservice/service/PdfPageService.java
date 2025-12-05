package ru.otp.fileservice.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
public class PdfPageService {

    private final FileStorageService storage;
    private final String PDF_SUB = "pdfs";

    public PdfPageService(FileStorageService storage) {
        this.storage = storage;
    }

    private void validateFilename(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            throw new IllegalArgumentException("Имя файла не может быть пустым");
        }
        String forbiddenPattern = "[/\\\\:*?\"<>|#%&+=@\\[\\] ]";
        if (filename.matches(".*" + forbiddenPattern + ".*")) {
            throw new IllegalArgumentException("Запрещённые символы в имени");
        }
        log.info("✅ Имя валидно: {}", filename);
    }

    private String sanitizeFilename(String filename) {
        return filename
                .replaceAll("[/\\\\:*?\"<>|#%&+=@\\[\\] ]", "_")
                .replaceAll("[^a-zA-Z0-9._-]", "_")
                .toLowerCase();
    }

    private String generateSafeId(String originalFilename) {
        String safeName = sanitizeFilename(originalFilename);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        return safeName + "--" + uuid;
    }

    public String uploadAndSaveId(MultipartFile file) throws IOException {
        String originalFilename = Objects.requireNonNull(file.getOriginalFilename());
        validateFilename(originalFilename);
        String safeId = generateSafeId(originalFilename);
        storage.saveOriginalFile(file, PDF_SUB, safeId);
        log.info("✅ Загружен '{}' → ID: {}", originalFilename, safeId);
        return safeId;
    }

    public Map<String, Object> uploadAndGetPages(MultipartFile file) throws IOException {
        String originalFilename = Objects.requireNonNull(file.getOriginalFilename());
        validateFilename(originalFilename);
        String safeId = generateSafeId(originalFilename);
        storage.saveOriginalFile(file, PDF_SUB, safeId);

        Map<String, Object> result = new HashMap<>();
        result.put("id", safeId);
        result.put("filename", originalFilename);
        result.put("searchableName", safeId);
        result.put("size", file.getSize());
        result.put("totalPages", getTotalPages(safeId));
        log.info("✅ Загружен '{}' → ID: {} ({} стр.)", originalFilename, safeId, result.get("totalPages"));
        return result;
    }

    public List<String> searchByFilename(String filenamePart) {
        return storage.findFilesByNamePart(filenamePart);
    }

    // ✅ ✅ ПРАВИЛЬНЫЙ PDFBox 3.0 синтаксис
    public int getTotalPages(String id) throws IOException {
        // ✅ НОВЫЙ путь с датой (берём сегодняшнюю)
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String fullPath = PDF_SUB + "/" + datePrefix + "/" + id + ".pdf";

        log.info("🔍 getTotalPages: ищем по пути '{}'", fullPath);

        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {
            int pages = document.getNumberOfPages();
            log.info("✅ Страниц в {}: {}", id, pages);
            return pages;
        }
    }


    public String extractSinglePage(String id, int page) throws IOException {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {

            if (page < 1 || page > document.getNumberOfPages()) {
                throw new IllegalArgumentException("Страница " + page + " вне диапазона (1-" + document.getNumberOfPages() + ")");
            }

            PDDocument outputDoc = new PDDocument();
            outputDoc.addPage(document.getPage(page - 1));

            String newId = generateSafeId(id + "_page_" + page);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            outputDoc.save(baos);
            outputDoc.close();

            storage.saveFileFromBytes(baos.toByteArray(), PDF_SUB, newId);
            log.info("✅ Извлечена страница {} из {}", page, id);
            return newId;
        }
    }

    public String extractPages(String id, int start, int end) throws IOException {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {

            if (start < 1 || end > document.getNumberOfPages() || start > end) {
                throw new IllegalArgumentException("Диапазон " + start + "-" + end + " неверный");
            }

            PDDocument outputDoc = new PDDocument();
            for (int i = start - 1; i < end; i++) {
                outputDoc.addPage(document.getPage(i));
            }

            String newId = generateSafeId(id + "_pages_" + start + "_" + end);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            outputDoc.save(baos);
            outputDoc.close();
            storage.saveFileFromBytes(baos.toByteArray(), PDF_SUB, newId);

            log.info("✅ Извлечены страницы {}-{} из {}", start, end, id);
            return newId;
        }
    }

    public InputStreamResource extractSinglePageDirect(String id, int page) throws IOException {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {

            if (page < 1 || page > document.getNumberOfPages()) {
                throw new IllegalArgumentException("Страница вне диапазона");
            }

            PDDocument outputDoc = new PDDocument();
            outputDoc.addPage(document.getPage(page - 1));
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            outputDoc.save(baos);
            outputDoc.close();

            return new InputStreamResource(new ByteArrayInputStream(baos.toByteArray()));
        }
    }

    public InputStreamResource extractPagesDirect(String id, int start, int end) throws IOException {
        try (InputStream is = storage.getFileAsStream(id, PDF_SUB);
             PDDocument document = Loader.loadPDF(RandomAccessReadBuffer.createBufferFromStream(is))) {

            if (start < 1 || end > document.getNumberOfPages() || start > end) {
                throw new IllegalArgumentException("Неверный диапазон страниц");
            }

            PDDocument outputDoc = new PDDocument();
            for (int i = start - 1; i < end; i++) {
                outputDoc.addPage(document.getPage(i));
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            outputDoc.save(baos);
            outputDoc.close();

            return new InputStreamResource(new ByteArrayInputStream(baos.toByteArray()));
        }
    }

    public FileStorageService getStorage() {
        return storage;
    }
}
