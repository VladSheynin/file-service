package ru.otp.fileservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.InvalidFilenameException;

@Slf4j
@Service
public class FilenameValidationService {

    // Единый паттерн запрещённых символов
    private static final String FORBIDDEN_PATTERN = "[/\\\\:*?\"<>|#%&+=@\\[\\] ]";

    /**
     * Проверяет, что имя файла не пустое и не содержит запрещённых символов.
     */
    public void validate(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            throw new InvalidFilenameException("Filename cannot be null or empty");
        }

        if (filename.matches(".*" + FORBIDDEN_PATTERN + ".*")) {
            throw new InvalidFilenameException("Filename contains forbidden characters");
        }

        log.debug("Filename validated successfully: {}", filename);
    }

    /**
     * Санитизация имени файла: заменяет запрещённые и «левые» символы.
     */
    public String sanitize(String filename) {
        return filename
                .replaceAll(FORBIDDEN_PATTERN, "_")
                .replaceAll("[^a-zA-Z0-9._-]", "_")
                .toLowerCase();
    }
}
