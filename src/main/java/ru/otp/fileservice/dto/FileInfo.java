package ru.otp.fileservice.dto;

public record FileInfo(
        String id,
        String originalName,
        long size,
        String createdAt
) {}