package ru.otp.fileservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Результат сохранения диапазона страниц как нового PDF.
 */
@Schema(description = "Информация о сохранённом диапазоне страниц")
public record PdfPageRange(
        @JsonProperty("id")
        @Schema(description = "Безопасный идентификатор нового PDF", example = "report_pages_1-5--a1b2c3d4")
        String id,

        @JsonProperty("displayName")
        @Schema(description = "Человекочитаемое имя файла", example = "report_pages_1-5.pdf")
        String displayName,

        @JsonProperty("pageStart")
        @Schema(description = "Первая страница (1-based)", example = "1")
        int pageStart,

        @JsonProperty("pageEnd")
        @Schema(description = "Последняя страница (1-based, inclusive)", example = "5")
        int pageEnd,

        @JsonProperty("totalPages")
        @Schema(description = "Количество страниц в новом файле", example = "5")
        int totalPages
) {
}
