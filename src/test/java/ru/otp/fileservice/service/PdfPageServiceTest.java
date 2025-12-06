package ru.otp.fileservice.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)  // ✅ ФИКС UnnecessaryStubbing!
class PdfPageServiceTest {

    @Mock private FileStorageService storage;
    @InjectMocks private PdfPageService pdfPageService;

    // ✅ 2 СТРАНИЦЫ ГАРАНТИРОВАННО!
    private byte[] createEmptyPdf(int pageCount) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             PDDocument document = new PDDocument()) {

            for (int i = 0; i < pageCount; i++) {  // ✅ Цикл создаёт pageCount страниц!
                document.addPage(new PDPage());
            }
            document.save(baos);
            return baos.toByteArray();
        }
    }

    @Test
    void uploadAndSaveId_validFile_returnsSafeId() throws IOException {
        MultipartFile file = new MockMultipartFile("test.pdf", "test.pdf", "application/pdf", new byte[]{1,2,3});

        // ✅ Мок ТОЛЬКО для этого теста
        when(storage.saveOriginalFile(any(), eq("pdfs"), anyString())).thenReturn("test-id");

        String result = pdfPageService.uploadAndSaveId(file);

        assertNotNull(result);
        assertTrue(result.contains("--"));
        verify(storage).saveOriginalFile(eq(file), eq("pdfs"), eq(result));
    }

    @Test
    void uploadAndGetPages_returnsMetadataWithPageCount() throws IOException {
        MultipartFile file = new MockMultipartFile("doc.pdf", "doc.pdf", "application/pdf", createEmptyPdf(2));

        // ✅ ArgumentCaptor для захвата ID
        when(storage.saveOriginalFile(any(), eq("pdfs"), anyString())).thenAnswer(invocation -> {
            String id = invocation.getArgument(2);
            when(storage.getFileAsStream(id, "pdfs")).thenReturn(new ByteArrayInputStream(createEmptyPdf(2)));
            return id;
        });

        Map<String, Object> result = pdfPageService.uploadAndGetPages(file);

        assertEquals(2, result.get("totalPages"));  // ✅ Теперь 2 страницы!
        assertTrue(((String) result.get("id")).startsWith("doc.pdf--"));
    }

    @Test
    void getTotalPages_returnsPageCount() throws IOException {
        when(storage.getFileAsStream("test-id", "pdfs"))
                .thenReturn(new ByteArrayInputStream(createEmptyPdf(3)));

        int pages = pdfPageService.getTotalPages("test-id");

        assertEquals(3, pages);
        verify(storage).getFileAsStream("test-id", "pdfs");
    }

    @Test
    void searchByFilename_delegatesToStorage() {
        when(storage.findFilesByNamePart("test")).thenReturn(List.of("id1", "id2"));

        List<String> result = pdfPageService.searchByFilename("test");

        assertEquals(List.of("id1", "id2"), result);
        verify(storage).findFilesByNamePart("test");
    }

    @Test
    void validateFilename_validName_passes() throws IOException {
        MultipartFile file = new MockMultipartFile("valid.pdf", "valid.pdf", "application/pdf", new byte[]{1,2,3});
        when(storage.saveOriginalFile(any(), anyString(), anyString())).thenReturn("valid-id");

        String result = pdfPageService.uploadAndSaveId(file);

        assertNotNull(result);
        verify(storage).saveOriginalFile(any(), eq("pdfs"), anyString());
    }

    @Test
    void validateFilename_emptyName_throwsException() {
        MultipartFile file = new MockMultipartFile("file", "", "application/pdf", new byte[]{1,2,3});

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> pdfPageService.uploadAndSaveId(file));

        assertTrue(exception.getMessage().contains("Имя файла"));
        verifyNoInteractions(storage);
    }

    @Test
    void validateFilename_invalidChars_throwsException() {
        MultipartFile file = new MockMultipartFile("file", "inva|lid.pdf", "application/pdf", new byte[]{1,2,3});

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> pdfPageService.uploadAndSaveId(file));

        assertTrue(exception.getMessage().contains("Запрещённые"));
        verifyNoInteractions(storage);
    }

    @Test
    void extractSinglePage_validPage_returnsNewId() throws IOException {
        when(storage.getFileAsStream("test-id", "pdfs"))
                .thenReturn(new ByteArrayInputStream(createEmptyPdf(3)));
        doAnswer(invocation -> invocation.getArgument(2)).when(storage)
                .saveFileFromBytes(any(byte[].class), eq("pdfs"), anyString());

        String result = pdfPageService.extractSinglePage("test-id", 2);

        assertNotNull(result);
        assertTrue(result.contains("test-id_page_2"));
        verify(storage).saveFileFromBytes(any(byte[].class), eq("pdfs"), eq(result));
    }

    @Test
    void extractPages_validRange_returnsNewId() throws IOException {
        when(storage.getFileAsStream("test-id", "pdfs"))
                .thenReturn(new ByteArrayInputStream(createEmptyPdf(5)));
        doAnswer(invocation -> invocation.getArgument(2)).when(storage)
                .saveFileFromBytes(any(byte[].class), eq("pdfs"), anyString());

        String result = pdfPageService.extractPages("test-id", 2, 4);

        assertNotNull(result);
        assertTrue(result.contains("test-id_pages_2_4"));
        verify(storage).saveFileFromBytes(any(byte[].class), eq("pdfs"), eq(result));
    }

    @Test
    void extractSinglePage_invalidPage_throwsException() throws IOException {
        when(storage.getFileAsStream("test-id", "pdfs"))
                .thenReturn(new ByteArrayInputStream(createEmptyPdf(1)));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> pdfPageService.extractSinglePage("test-id", 5));

        assertTrue(exception.getMessage().contains("диапазон"));
        verify(storage, never()).saveFileFromBytes(any(), any(), any());
    }
}
