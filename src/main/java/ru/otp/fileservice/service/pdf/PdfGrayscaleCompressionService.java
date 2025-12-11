package ru.otp.fileservice.service.pdf;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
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
 * Сервис сжатия PDF‑документов методом преобразования в градации серого.
 *
 * <p><b>Алгоритм:</b></p>
 * <ul>
 *   <li>постраничный рендер PDF в grayscale‑изображения с заданным DPI;</li>
 *   <li>формирование нового PDF‑документа из полученных изображений;</li>
 *   <li>возврат нового PDF в виде массива байт.</li>
 * </ul>
 *
 * <p><b>Особенности:</b></p>
 * <ul>
 *   <li>после преобразования содержимое становится растровым, поиск текста и копирование текста
 *   в полученном PDF невозможны;</li>
 *   <li>для защиты от чрезмерного потребления ресурсов установлен ограничитель на количество
 *   страниц ({@link #MAX_PAGES}) и диапазон допустимого DPI ({@link #MIN_DPI}–{@link #MAX_DPI}).</li>
 * </ul>
 *
 * <p>Ограничения по количеству страниц и DPI должны быть отражены на уровне публичного API
 * (контроллеров/фасадов), чтобы клиенты сервиса могли заранее учитывать возможные ошибки
 * валидации и обработки.</p>
 */
@Slf4j
@Service
public class PdfGrayscaleCompressionService {

    /**
     * Максимальное количество страниц в документе, для которого применяется сжатие.
     */
    private static final int MAX_PAGES = 100;

    /**
     * Минимально допустимое разрешение рендеринга (DPI).
     */
    private static final float MIN_DPI = 100f;

    /**
     * Максимально допустимое разрешение рендеринга (DPI).
     */
    private static final float MAX_DPI = 300f;

    /**
     * Сжимает PDF в градации серого через рендеринг страниц в изображения и
     * формирование нового PDF‑документа.
     *
     * <p>Метод предназначен для использования на уровне прикладного фасада/контроллера,
     * где ограничения по количеству страниц ({@link #MAX_PAGES}) и диапазону DPI
     * должны быть заранее задокументированы и, при необходимости, дополнительно
     * проверены.</p>
     *
     * @param original исходный PDF‑документ (массив байт)
     * @param dpi      разрешение рендеринга, должно находиться в диапазоне
     *                 от {@link #MIN_DPI} до {@link #MAX_DPI}
     * @return байтовое представление нового grayscale PDF
     *
     * @throws IllegalArgumentException если байтовый массив пустой/отсутствует
     *                                  или значение dpi выходит за допустимые пределы
     * @throws PdfProcessingException   если документ содержит слишком много страниц
     *                                  или произошла ошибка при обработке PDF/IO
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

                try (PDPageContentStream contentStream = new PDPageContentStream(
                        dst, page, AppendMode.OVERWRITE, true, true)) {
                    contentStream.drawImage(pdImage, 0, 0, gray.getWidth(), gray.getHeight());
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
     * Выполняет базовую валидацию входных параметров.
     *
     * @param original массив байт исходного PDF
     * @param dpi      значение DPI для рендеринга
     *
     * @throws IllegalArgumentException если массив пустой/отсутствует или dpi вне допустимого диапазона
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
     * Конвертирует изображение {@link BufferedImage} в массив PNG‑байтов
     * для последующей вставки в PDF‑документ.
     *
     * @param image исходное изображение
     * @return байты PNG‑изображения
     * @throws IOException при ошибках записи в поток
     */
    private byte[] bufferedImageToBytes(BufferedImage image) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            javax.imageio.ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        }
    }
}
