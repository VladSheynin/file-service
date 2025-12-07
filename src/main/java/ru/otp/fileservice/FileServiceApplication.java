package ru.otp.fileservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Точка входа в приложение File Service.
 * Поднимает Spring Boot-контекст и все бины слоя хранения файлов и работы с PDF.
 */
@SpringBootApplication
public class FileServiceApplication {

    /**
     * Запускает Spring Boot-приложение.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        SpringApplication.run(FileServiceApplication.class, args);
    }
}
