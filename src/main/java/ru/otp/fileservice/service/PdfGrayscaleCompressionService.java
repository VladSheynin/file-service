package ru.otp.fileservice.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

@Slf4j
@Service
public class PdfGrayscaleCompressionService {

    /**
     * Переводит исходный PDF в чёрно-белый (градации серого),
     * рендеря каждую страницу в изображение и собирая новый PDF.
     * Важно: текст/структура превращаются в «скан» страницы.
     *
     * @param original исходный PDF
     * @param dpi      разрешение рендера (обычно 150–200 для баланса качества/размера)
     * @return новый PDF в градациях серого
     */
    public byte[] compressToGrayscale(byte[] original, float dpi) {
        long startTime = System.currentTimeMillis(); // ✅ Таймер старт
        log.info("Grayscale compression started: orig={} bytes, dpi={}", original.length, dpi);

        if (dpi <= 0) {
            throw new IllegalArgumentException("dpi must be > 0");
        }

        try (PDDocument src = Loader.loadPDF(
                RandomAccessReadBuffer.createBufferFromStream(
                        new ByteArrayInputStream(original)));
             PDDocument dst = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDFRenderer renderer = new PDFRenderer(src);

            int pageCount = src.getNumberOfPages();
            for (int i = 0; i < pageCount; i++) {
                // Рендер страницы в grayscale-изображение
                BufferedImage gray = renderer.renderImageWithDPI(i, dpi, ImageType.GRAY);

                // Создаём страницу по размерам картинки
                PDPage page = new PDPage(
                        new PDRectangle(gray.getWidth(), gray.getHeight()));
                dst.addPage(page);

                // Кладём картинку на страницу
                PDImageXObject pdImage = PDImageXObject.createFromByteArray(
                        dst,
                        bufferedImageToBytes(gray),
                        "page_" + i);

                try (var contentStream =
                             new org.apache.pdfbox.pdmodel.PDPageContentStream(
                                     dst, page,
                                     org.apache.pdfbox.pdmodel.PDPageContentStream
                                             .AppendMode.OVERWRITE, true, true)) {

                    contentStream.drawImage(pdImage, 0, 0,
                            gray.getWidth(), gray.getHeight());
                }
            }

            dst.save(baos);
            byte[] result = baos.toByteArray();

            long durationMs = System.currentTimeMillis() - startTime; // ✅ Таймер финиш
            log.info("Grayscale PDF created: orig={} bytes, new={} bytes, pages={}, took={} ms",
                    original.length, result.length, pageCount, durationMs); // ✅ Результат с временем

            return result;
        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startTime; // ✅ Таймер даже при ошибке
            log.error("Failed to convert PDF to grayscale after {} ms", durationMs, e);
            throw new PdfProcessingException("Failed to convert PDF to grayscale", e);
        }
    }

    /**
     * Вспомогательный метод: BufferedImage -> PNG-байты для PDImageXObject.
     */
    private byte[] bufferedImageToBytes(BufferedImage image) throws Exception {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            // PNG без потерь, но в grayscale и с рендером страницы это всё равно компактнее исходных сканов.
            javax.imageio.ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        }
    }
}