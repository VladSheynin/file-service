package ru.otp.fileservice.dto;

public record UploadResponse(
        String id,
        String filename,
        long size,
        String subfolder
) {}