package ru.otp.fileservice.service;

public interface FileIdGenerator {
    String generate(String originalFilename);
}