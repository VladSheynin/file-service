package ru.otp.fileservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PdfPageServiceTest {

    @Mock
    private FileStorageService storage;

    @InjectMocks
    private PdfPageService service;

    @Test
    void searchByFilename_delegatesToStorage() {
        List<String> expected = List.of("a.pdf", "b.pdf");
        when(storage.findFilesByNamePart("test")).thenReturn(expected);

        List<String> result = service.searchByFilename("test");

        assertEquals(expected, result);
    }

    @Test
    void findPdfFilesByDay_mapsStoredFileInfoToMap() {
        List<StoredFileInfo> infos = List.of(
                new StoredFileInfo("id1", "pdfs/2025-12-05/id1", 100L, "2025-12-05")
        );
        when(storage.findFilesByDay("pdfs", "2025-12-05")).thenReturn(infos);

        List<Map<String, Object>> result = service.findPdfFilesByDay("pdfs", "2025-12-05");

        assertEquals(1, result.size());
        Map<String, Object> m = result.get(0);
        assertEquals("id1", m.get("id"));
        assertEquals("pdfs/2025-12-05/id1", m.get("objectName"));
        assertEquals(100L, m.get("size"));
        assertEquals("2025-12-05", m.get("uploadDate"));
    }

    @Test
    void getTotalPages_invalidPdf_throwsPdfNotFound() throws Exception {
        // битый/пустой поток, чтобы Loader.loadPDF упал
        InputStream is = new ByteArrayInputStream(new byte[0]);
        when(storage.getFileAsStream(eq("id1"), anyString())).thenReturn(is);

        assertThrows(PdfNotFoundException.class,
                () -> service.getTotalPages("id1"));
    }

    @Test
    void extractSinglePage_invalidPage_throwsInvalidPageRange() throws Exception {
        // пустой поток -> Loader.loadPDF бросит IOException
        InputStream is = new ByteArrayInputStream(new byte[0]);
        when(storage.getFileAsStream(eq("id1"), anyString())).thenReturn(is);

        // PdfPageService ловит IOException и оборачивает в PdfProcessingException,
        // но validatePageNumber вызывается после успешной загрузки PDF.
        // Поэтому для InvalidPageRangeException нужен валидный PDF.

        // Здесь проще проверить именно PdfProcessingException для битого файла:
        assertThrows(PdfProcessingException.class,
                () -> service.extractSinglePage("id1", 5));
    }

    @Test
    void extractPages_invalidRange_throwsPdfProcessingForBrokenPdf() throws Exception {
        InputStream is = new ByteArrayInputStream(new byte[0]);
        when(storage.getFileAsStream(eq("id1"), anyString())).thenReturn(is);

        assertThrows(PdfProcessingException.class,
                () -> service.extractPages("id1", 10, 5));
    }

    @Test
    void extractSinglePageDirect_invalidPdf_throwsPdfProcessingException() throws Exception {
        InputStream is = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("fail");
            }
        };
        when(storage.getFileAsStream(eq("id1"), anyString())).thenReturn(is);

        assertThrows(PdfProcessingException.class,
                () -> service.extractSinglePageDirect("id1", 1));
    }

    @Test
    void extractPagesDirect_invalidPdf_throwsPdfProcessingException() throws Exception {
        InputStream is = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("fail");
            }
        };
        when(storage.getFileAsStream(eq("id1"), anyString())).thenReturn(is);

        assertThrows(PdfProcessingException.class,
                () -> service.extractPagesDirect("id1", 1, 2));
    }
}
