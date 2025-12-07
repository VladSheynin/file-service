package ru.otp.fileservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.otp.fileservice.exception.PdfProcessingException;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class PdfGrayscaleCompressionServiceTest {

    private final PdfGrayscaleCompressionService service = new PdfGrayscaleCompressionService();

    @Test
    void compressToGrayscale_invalidDpi_throwsIllegalArgument() {
        byte[] dummyPdf = new byte[]{1, 2, 3};

        assertThrows(IllegalArgumentException.class,
                () -> service.compressToGrayscale(dummyPdf, 0));
        assertThrows(IllegalArgumentException.class,
                () -> service.compressToGrayscale(dummyPdf, -100));
    }

    @Test
    void compressToGrayscale_invalidPdf_throwsPdfProcessingException() {
        // передаём мусор, чтобы Loader.loadPDF упал
        byte[] invalidPdf = "not-a-pdf".getBytes();

        assertThrows(PdfProcessingException.class,
                () -> service.compressToGrayscale(invalidPdf, 150));
    }
}
