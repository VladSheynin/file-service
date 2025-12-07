package ru.otp.fileservice.port.out;

import org.springframework.core.io.InputStreamResource;

public interface PdfPagePort {
    int getTotalPages(String fileId);

    String extractSinglePage(String fileId, int page);

    String extractPages(String fileId, int start, int end);

    InputStreamResource extractSinglePageDirect(String fileId, int page);

    InputStreamResource extractPagesDirect(String fileId, int start, int end);
}
