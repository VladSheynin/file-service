package ru.otp.fileservice.dto;

import java.time.LocalDateTime;

public record FileListResponse(
        String id,
        String objectName,
        long size,
        LocalDateTime uploadDate
) {}