package ru.otp.fileservice.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class UuidFileIdGenerator implements FileIdGenerator {

    private static final int SUFFIX_LENGTH = 8;
    private static final String SEPARATOR = "--";

    @Override
    public String generate(String originalFilename) {
        String uuid = UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
        return originalFilename + SEPARATOR + uuid;
    }
}