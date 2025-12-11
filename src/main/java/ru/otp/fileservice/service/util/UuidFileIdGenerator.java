package ru.otp.fileservice.service.util;

import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.text.Normalizer;

/**
 * Генератор безопасных ID файлов в виде:
 * normalizedFilename(<=40) + "__" + randomSuffix(12).
 *
 * Примеры:
 * "very-long-report-v3-final.pdf" ->
 * "very-long-report-v3-final.pdf__a1B2c3D4e5F6"
 */
@Component
public class UuidFileIdGenerator implements FileIdGenerator {

    private static final int MAX_NAME_LENGTH = 40;
    private static final int RANDOM_SUFFIX_LENGTH = 12;
    private static final String ID_SEPARATOR = "__";

    private static final String RANDOM_ALPHABET =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final SecureRandom random = new SecureRandom();

    @Override
    @NotNull
    public String generate(@NotNull String originalFilename) {
        if (originalFilename.isBlank()) {
            throw new IllegalArgumentException("originalFilename must not be blank");
        }

        String normalized = normalizeFilename(originalFilename);
        String truncated = truncateToMaxLength(normalized, MAX_NAME_LENGTH);
        String randomSuffix = randomString(RANDOM_SUFFIX_LENGTH);

        return truncated + ID_SEPARATOR + randomSuffix;
    }

    /**
     * Нормализует имя файла: убирает «странные» символы, оставляет буквы/цифры/.-_ и пробел.
     */
    private String normalizeFilename(String filename) {
        // NFKD нормализация (кириллица и диакритика будут приведены к базовому виду)
        String nfkd = Normalizer.normalize(filename, Normalizer.Form.NFKD);

        StringBuilder sb = new StringBuilder(nfkd.length());
        for (int i = 0; i < nfkd.length(); i++) {
            char c = nfkd.charAt(i);
            if (isAllowedChar(c)) {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }

        String cleaned = sb.toString().trim();
        cleaned = cleaned.replaceAll("^[._ ]+", "").replaceAll("[._ ]+$", "");

        return cleaned.isEmpty() ? "file" : cleaned;
    }

    /**
     * Разрешённые символы в нормализованном имени файла.
     * Остальные символы будут заменены на '_' в normalizeFilename.
     */
    private boolean isAllowedChar(char c) {
        if (Character.isLetterOrDigit(c)) {
            return true;
        }
        return c == '-' || c == '_' || c == '.' || c == ' ';
    }

    /**
     * Обрезает имя до MAX_NAME_LENGTH, стараясь сохранить расширение.
     */
    private String truncateToMaxLength(String filename, int maxLength) {
        if (filename.length() <= maxLength) {
            return filename;
        }

        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == filename.length() - 1) {
            // нет нормального расширения — просто режем справа
            return filename.substring(0, maxLength);
        }

        String namePart = filename.substring(0, dotIndex);
        String extPart = filename.substring(dotIndex); // включая точку

        if (extPart.length() >= maxLength) {
            // экстремальный случай: расширение почти всё занимает
            return extPart.substring(0, maxLength);
        }

        int allowedNameLength = maxLength - extPart.length();
        if (namePart.length() > allowedNameLength) {
            namePart = namePart.substring(0, allowedNameLength);
        }

        return namePart + extPart;
    }

    private String randomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        int n = RANDOM_ALPHABET.length();
        for (int i = 0; i < length; i++) {
            sb.append(RANDOM_ALPHABET.charAt(random.nextInt(n)));
        }
        return sb.toString();
    }
}
