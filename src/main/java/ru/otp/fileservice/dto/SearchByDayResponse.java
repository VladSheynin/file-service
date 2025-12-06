package ru.otp.fileservice.dto;

import java.util.List;

public record SearchByDayResponse(
        String date,
        int found,
        List<FileInfo> files
) {}