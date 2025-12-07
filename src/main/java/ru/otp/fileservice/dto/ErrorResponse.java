
package ru.otp.fileservice.dto;

import ru.otp.fileservice.exception.GlobalExceptionHandler;

import java.time.OffsetDateTime;

/**
 * Структурированный HTTP-ответ на ошибки.
 * Используется {@link GlobalExceptionHandler} для всех исключений.
 *
 * @param code Уникальный код ошибки (PDF_NOT_FOUND, VALIDATION_ERROR и т.д.)
 * @param message Пользовательское сообщение об ошибке
 * @param timestamp Время возникновения ошибки (ISO-8601)
 * @param path Путь запроса, вызвавшего ошибку
 */
public record ErrorResponse(
        String code,
        String message,
        OffsetDateTime timestamp,
        String path
) {

    /**
     * Фабричный метод для создания ErrorResponse с текущим timestamp.
     */
    public static ErrorResponse of(String code, String message, String path) {
        return new ErrorResponse(code, message, OffsetDateTime.now(), path);
    }
}
