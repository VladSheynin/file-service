package ru.otp.fileservice.dto;

/**
 * Ответ на запрос количества страниц в PDF-файле.
 * Используется эндпоинтом {@code /api/pdf/{id}/pages/count}.
 */
public record PageCountResponse(int totalPages) {}