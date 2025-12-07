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

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(PdfNotFoundException.class)
    public ResponseEntity<ErrorResponse> handlePdfNotFound(
            PdfNotFoundException ex,
            HttpServletRequest request
    ) {
        log.warn("PDF not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("PDF_NOT_FOUND", ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(InvalidPageRangeException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPageRange(
            InvalidPageRangeException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid page range: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_PAGE_RANGE", ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(InvalidDateFormatException.class)
    public ResponseEntity<ErrorResponse> handleInvalidDateFormat(
            InvalidDateFormatException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid date format: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_DATE_FORMAT", ex.getMessage(), request.getRequestURI()));
    }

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

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "Unexpected error", request.getRequestURI()));
    }

    @ExceptionHandler(InvalidFilenameException.class)
    public ResponseEntity<ErrorResponse> handleInvalidFilename(
            InvalidFilenameException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid filename: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_FILENAME", ex.getMessage(), request.getRequestURI()));
    }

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

            ErrorResponse body = ErrorResponse.of(
                    "INVALID_DATE_FORMAT",
                    "Parameter 'date' must be in format YYYY-MM-DD",
                    request.getRequestURI()
            );
            return ResponseEntity.badRequest().body(body);
        }

        // Остальные type mismatch — общий ответ
        log.warn("Type mismatch for parameter '{}': {}", ex.getName(), ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                "TYPE_MISMATCH",
                "Invalid parameter: " + ex.getName(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(
            InvalidParameterException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid parameter: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of(
                        "INVALID_PARAMETER",
                        ex.getMessage(),
                        request.getRequestURI()
                ));
    }
}
