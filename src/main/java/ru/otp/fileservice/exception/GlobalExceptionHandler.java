package ru.otp.fileservice.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.otp.fileservice.dto.ErrorResponse;

/**
 * Единая точка преобразования доменных и инфраструктурных исключений
 * в структурированные HTTP-ответы с {@link ErrorResponse}.
  * Все методы возвращают JSON с фиксированным форматом ошибок.
 * Общий {@link #handleUnexpected(Exception, HttpServletRequest)} catch-all в самом конце.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * PDF не найден в хранилище (MinIO).
     * Возвращает 404 с кодом {@code PDF_NOT_FOUND}.
     */
    @ExceptionHandler(PdfNotFoundException.class)
    public ResponseEntity<ErrorResponse> handlePdfNotFound(
            PdfNotFoundException ex,
            HttpServletRequest request
    ) {
        log.info("PDF not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("PDF_NOT_FOUND", ex.getMessage(), request.getRequestURI()));
    }

    /**
     * Некорректный диапазон страниц PDF (start < 1, end < start).
     * Возвращает 400 с кодом {@code INVALID_PAGE_RANGE}.
     */
    @ExceptionHandler(InvalidPageRangeException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPageRange(
            InvalidPageRangeException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid page range: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_PAGE_RANGE", ex.getMessage(), request.getRequestURI()));
    }

    /**
     * Некорректный формат параметра date (yyyy-MM-dd).
     * Возвращает 400 с кодом {@code INVALID_DATE_FORMAT}.
     */
    @ExceptionHandler(InvalidDateFormatException.class)
    public ResponseEntity<ErrorResponse> handleInvalidDateFormat(
            InvalidDateFormatException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid date format: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_DATE_FORMAT", ex.getMessage(), request.getRequestURI()));
    }

    /**
     * Ошибка обработки PDF (PDFBox, MinIO и т.д.).
     * Возвращает 500 с кодом {@code PDF_PROCESSING_ERROR}.
     */
    @ExceptionHandler(PdfProcessingException.class)
    public ResponseEntity<ErrorResponse> handlePdfProcessing(
            PdfProcessingException ex,
            HttpServletRequest request
    ) {
        log.error("PDF processing error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("PDF_PROCESSING_ERROR", "Error while processing PDF file",
                        request.getRequestURI()));
    }

    /**
     * Ошибка валидации @Valid DTO или @NotBlank параметров.
     * Возвращает 400 с кодом {@code VALIDATION_ERROR}, первое нарушение.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .orElse("Validation error");
        log.warn("Validation error: {}", message);
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("VALIDATION_ERROR", message, request.getRequestURI()));
    }

    /**
     * Некорректные параметры запроса (DPI, filename и т.д.).
     * Возвращает 400 с кодом {@code INVALID_PARAMETER}.
     */
    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(
            InvalidParameterException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid parameter: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_PARAMETER", ex.getMessage(), request.getRequestURI()));
    }

    /**
     * Некорректное имя файла (? * , / \\ и т.д.).
     * Возвращает 400 с кодом {@code INVALID_FILENAME}.
     */
    @ExceptionHandler(InvalidFilenameException.class)
    public ResponseEntity<ErrorResponse> handleInvalidFilename(
            InvalidFilenameException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid filename: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_FILENAME", ex.getMessage(), request.getRequestURI()));
    }

    /**
     * Несоответствие типа параметра (например, "2025-12-0" → LocalDate).
     * Возвращает 400 с кодом {@code INVALID_DATE_FORMAT} или {@code TYPE_MISMATCH}.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {
        // Специальный случай: параметр date, тип LocalDate
        if (ex.getRequiredType() != null
                && ex.getRequiredType().equals(java.time.LocalDate.class)
                && "date".equals(ex.getName())) {

            log.warn("Invalid date format in request param 'date': {}", ex.getValue());
            return ResponseEntity.badRequest()
                    .body(ErrorResponse.of("INVALID_DATE_FORMAT",
                            "Parameter 'date' must be in format YYYY-MM-DD",
                            request.getRequestURI()));
        }

        // Остальные type mismatch — общий ответ
        log.warn("Type mismatch for parameter '{}': {}", ex.getName(), ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("TYPE_MISMATCH",
                        "Invalid parameter: " + ex.getName(),
                        request.getRequestURI()));
    }
    /**
     * Файл не найден в файловом хранилище (MinIO/S3).
     * Возвращает 404 с кодом {@code FILE_NOT_FOUND}.
     */
    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleFileNotFound(
            FileNotFoundException ex,
            HttpServletRequest request
    ) {
        log.info("File not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(
                        "FILE_NOT_FOUND",
                        ex.getMessage(),
                        request.getRequestURI()
                ));
    }

    /**
     * Catch-all для всех непредвиденных исключений.
     * Возвращает 500 с кодом {@code INTERNAL_ERROR}.
     * Должен быть последним методом.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "Unexpected error", request.getRequestURI()));
    }
}
