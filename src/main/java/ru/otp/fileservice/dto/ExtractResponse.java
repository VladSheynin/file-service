package ru.otp.fileservice.dto;

/**
 * Ответ на запрос извлечения страниц PDF (одной или диапазона).
 * Используется эндпоинтами {@code /api/pdf/{id}/pages/single/{page}},
 * {@code /api/pdf/{id}/pages/{start}/{end}}.
 */
public record ExtractResponse(String extractedId) {}