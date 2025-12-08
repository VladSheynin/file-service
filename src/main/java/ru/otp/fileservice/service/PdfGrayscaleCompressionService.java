package ru.otp.fileservice.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Сервис сжатия PDF документов методом преобразования в градации серого.
 *
 * <p><b>Алгоритм:</b></p>
 * <ul>
 *   <li>Рендер каждой страницы в grayscale изображение (DPI 150-200)</li>
 *   <li>Реконструкция PDF из изображений</li>
 *   <li><b>Внимание:</b> Текст становится растровым (не ищется)</li>
 * </ul>
 *
 * <p><b>Ограничения:</b> max 100 страниц, DPI 100-300</p>
 *
 * @author Senior Java Developer
 * @since 1.0
 */
@Slf4j
@Service
public class PdfGrayscaleCompressionService {

    private static final int MAX_PAGES = 100;
    private static final float MIN_DPI = 100f;
    private static final float MAX_DPI = 300f;

    /**
     * Сжимает PDF в градации серого через рендеринг страниц в изображения.
     *
     * @param original исходный PDF документ (байты)
     * @param dpi разрешение рендера (100-300)
     * @return сжатый grayscale PDF
     * @throws IllegalArgumentException если параметры некорректны
     * @throws PdfProcessingException при ошибках PDFBox
     */
    @NonNull
    public byte[] compressToGrayscale(@NonNull byte[] original, float dpi) {
        long startTime = System.currentTimeMillis();
        log.info("Grayscale compression started: orig={} bytes, dpi={}", original.length, dpi);

        validateParams(original, dpi);

        try (PDDocument src = Loader.loadPDF(
                RandomAccessReadBuffer.createBufferFromStream(
                        new ByteArrayInputStream(original)));
             PDDocument dst = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDFRenderer renderer = new PDFRenderer(src);
            int pageCount = src.getNumberOfPages();

            if (pageCount > MAX_PAGES) {
                throw new PdfProcessingException("Too many pages: " + pageCount + ", max=" + MAX_PAGES);
            }

            for (int i = 0; i < pageCount; i++) {
                BufferedImage gray = renderer.renderImageWithDPI(i, dpi, ImageType.GRAY);
                PDPage page = new PDPage(new PDRectangle(gray.getWidth(), gray.getHeight()));
                dst.addPage(page);

                PDImageXObject pdImage = PDImageXObject.createFromByteArray(
                        dst, bufferedImageToBytes(gray), "page_" + i);

                // ✅ ФИКС: Ручное закрытие ContentStream
                PDPageContentStream contentStream = new PDPageContentStream(
                        dst, page, AppendMode.OVERWRITE, true, true);
                try {
                    contentStream.drawImage(pdImage, 0, 0, gray.getWidth(), gray.getHeight());
                } finally {
                    contentStream.close();
                }
            }

            dst.save(baos);
            byte[] result = baos.toByteArray();

            long durationMs = System.currentTimeMillis() - startTime;
            float compressionRatio = 100f * (1f - (float) result.length / original.length);
            log.info("Grayscale PDF created: orig={}→new={} bytes ({}%), pages={}, {}ms",
                    original.length, result.length, String.format("%.1f", compressionRatio),
                    pageCount, durationMs);

            return result;
        } catch (IOException e) {
            long durationMs = System.currentTimeMillis() - startTime;
            log.error("IO error during PDF processing after {} ms", durationMs, e);
            throw new PdfProcessingException("IO error during PDF processing", e);
        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startTime;
            log.error("Failed to convert PDF to grayscale after {} ms", durationMs, e);
            throw new PdfProcessingException("Failed to convert PDF to grayscale", e);
        }
    }

    /**
     * Валидация входных параметров.
     */
    private void validateParams(byte[] original, float dpi) {
        if (original == null || original.length == 0) {
            throw new IllegalArgumentException("PDF bytes cannot be null or empty");
        }
        if (dpi < MIN_DPI || dpi > MAX_DPI) {
            throw new IllegalArgumentException(
                    String.format("dpi must be between %.0f and %.0f, got: %.1f", MIN_DPI, MAX_DPI, dpi));
        }
    }

    /**
     * Конвертирует BufferedImage в PNG-байты для PDF.
     */
    private byte[] bufferedImageToBytes(BufferedImage image) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            javax.imageio.ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        }
    }
}
