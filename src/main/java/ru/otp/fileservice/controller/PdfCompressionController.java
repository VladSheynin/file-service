package ru.otp.fileservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.exception.InvalidFilenameException;
import ru.otp.fileservice.exception.InvalidParameterException;
import ru.otp.fileservice.exception.PdfProcessingException;
import ru.otp.fileservice.service.pdf.PdfGrayscaleCompressionService;

import java.util.Objects;

@RestController
@RequestMapping("/api/pdf-compress")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "PDF Compression", description = "Сжатие PDF-файлов (grayscale) на базе PDFBox")
public class PdfCompressionController {

    private final PdfGrayscaleCompressionService compressionService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Сжать PDF (перевести в чёрно-белый) и вернуть новый файл")
    @ApiResponse(responseCode = "200", description = "Сжатый PDF возвращён",
            content = @Content(schema = @Schema(implementation = ByteArrayResource.class)))
    public ResponseEntity<ByteArrayResource> compress(
            @Parameter(description = "Исходный PDF-файл")
            @RequestParam("file") MultipartFile file,

            @Parameter(description = "Разрешение рендера (DPI). Допустимо 50-300. По умолчанию 150",
                    example = "150")
            @RequestParam(name = "dpi", defaultValue = "150")
            float dpi) {

        if (file.isEmpty()) {
            throw new InvalidFilenameException("File must not be empty");
        }

        if (dpi < 50 || dpi > 300) {
            throw new InvalidParameterException("DPI must be between 50 and 300");
        }

        String originalFilename = Objects.requireNonNull(file.getOriginalFilename(), "Filename required");

        long start = System.currentTimeMillis();
        log.info("PDF compression started for '{}' (dpi={}) at {}", originalFilename, dpi, start);

        try {
            byte[] original = file.getBytes();
            byte[] compressed = compressionService.compressToGrayscale(original, dpi);

            long end = System.currentTimeMillis();
            long durationMs = end - start;
            log.info("PDF compression finished for '{}' at {}, took {} ms (orig={}b, new={}b)",
                    originalFilename, end, durationMs, original.length, compressed.length);

            String outName = appendSuffixBeforeExt(originalFilename, "_grayscale_dpi" + (int) dpi);

            ByteArrayResource resource = new ByteArrayResource(compressed);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + outName + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(compressed.length)
                    .body(resource);
        } catch (Exception e) {
            long end = System.currentTimeMillis();
            long durationMs = end - start;
            log.error("Failed to compress uploaded PDF '{}' after {} ms",
                    originalFilename, durationMs, e);
            throw new PdfProcessingException("Failed to compress uploaded PDF: " + originalFilename, e);
        }
    }

    private String appendSuffixBeforeExt(String filename, String suffix) {
        int dot = filename.lastIndexOf('.');
        if (dot == -1) {
            return filename + suffix;
        }
        return filename.substring(0, dot) + suffix + filename.substring(dot);
    }
}
