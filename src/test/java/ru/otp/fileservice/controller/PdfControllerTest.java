package ru.otp.fileservice.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import ru.otp.fileservice.service.FileStorageService;
import ru.otp.fileservice.service.PdfPageService;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PdfController.class)
class PdfControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PdfPageService pdfPageService;

    @MockBean
    private FileStorageService fileStorageService;

    @Test
    void listAllFiles_returnsFiles() throws Exception {
        // Given
        when(pdfPageService.getStorage()).thenReturn(fileStorageService);
        when(fileStorageService.listAllFiles("pdfs")).thenReturn(List.of(
                Map.of("id", "file1.pdf", "size", 1024L, "date", "2025-12-05")
        ));

        // When & Then
        mockMvc.perform(get("/api/pdf/list/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value("file1.pdf"))
                .andExpect(jsonPath("$[0].size").value(1024));
    }

    @Test
    void searchByDay_returnsFilesForDate() throws Exception {
        // Given
        when(pdfPageService.getStorage()).thenReturn(fileStorageService);
        when(fileStorageService.findFilesByDay("pdfs", "2025-12-05")).thenReturn(List.of(
                Map.of("id", "daily-file.pdf", "size", 2048L)
        ));

        // When & Then
        mockMvc.perform(get("/api/pdf/search/day")
                        .param("date", "2025-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(1))
                .andExpect(jsonPath("$.files[0].id").value("daily-file.pdf"));
    }

    @Test
    void searchByDay_emptyDate_returnsEmpty() throws Exception {
        // Given
        when(pdfPageService.getStorage()).thenReturn(fileStorageService);
        when(fileStorageService.findFilesByDay("pdfs", "2025-12-05")).thenReturn(List.of());

        // When & Then
        mockMvc.perform(get("/api/pdf/search/day")
                        .param("date", "2025-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(0))
                .andExpect(jsonPath("$.files").isEmpty());
    }

    @Test
    void searchByFilename_returnsMatchingFiles() throws Exception {
        // Given
        when(pdfPageService.searchByFilename("test")).thenReturn(List.of("test1.pdf", "test2.pdf"));

        // When & Then
        mockMvc.perform(get("/api/pdf/search")
                        .param("filename", "test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").value("test1.pdf"));
    }

    @Test
    void upload_returnsFileMetadata() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", "content".getBytes());
        when(pdfPageService.uploadAndGetPages(any())).thenReturn(
                Map.of("id", "test.pdf--uuid", "totalPages", 3)
        );

        // When & Then
        mockMvc.perform(multipart("/api/pdf/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("test.pdf--uuid"))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void getTotalPages_returnsPageCount() throws Exception {
        // Given
        when(pdfPageService.getTotalPages("test-id")).thenReturn(5);

        // When & Then
        mockMvc.perform(get("/api/pdf/pages/{id}", "test-id"))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));
    }

    @Test
    void extractSinglePage_returnsNewId() throws Exception {
        // Given
        when(pdfPageService.extractSinglePage("doc-id", 2)).thenReturn("doc-id_page_2.pdf");

        // When & Then
        mockMvc.perform(get("/api/pdf/extract/{id}/page/{page}", "doc-id", 2))
                .andExpect(status().isOk())
                .andExpect(content().string("doc-id_page_2.pdf"));
    }

    @Test
    void extractPages_returnsNewId() throws Exception {
        // Given
        when(pdfPageService.extractPages("doc-id", 1, 3)).thenReturn("doc-id_pages_1_3.pdf");

        // When & Then
        mockMvc.perform(get("/api/pdf/extract/{id}/pages/{from}/{to}", "doc-id", 1, 3))
                .andExpect(status().isOk())
                .andExpect(content().string("doc-id_pages_1_3.pdf"));
    }

    @Test
    void extractPages_invalidRange_returnsBadRequest() throws Exception {
        // When & Then
        mockMvc.perform(get("/api/pdf/extract/{id}/pages/{from}/{to}", "doc-id", 5, 3))
                .andExpect(status().isBadRequest());
    }
}
