package ru.otp.fileservice.dto;

import java.util.List;

public record SearchByNameResponse(
        String search,
        int found,
        List<String> ids
) {}