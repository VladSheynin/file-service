package ru.otp.fileservice.dto;

public record CompressionResult(
        byte[] compressedPdf,
        long originalSize,
        long compressedSize,
        long durationMs,
        String filename
) {}