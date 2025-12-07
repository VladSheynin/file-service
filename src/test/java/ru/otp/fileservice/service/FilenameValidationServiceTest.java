package ru.otp.fileservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.otp.fileservice.exception.InvalidFilenameException;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class FilenameValidationServiceTest {

    @InjectMocks
    private FilenameValidationService service;

    @Test
    void validate_validFilename_passes() {
        assertDoesNotThrow(() -> service.validate("valid-file.pdf"));
        assertDoesNotThrow(() -> service.validate("test_123.pdf"));
    }

    @Test
    void validate_null_throwsException() {
        InvalidFilenameException exception = assertThrows(InvalidFilenameException.class,
                () -> service.validate(null));
        assertEquals("Filename cannot be null or empty", exception.getMessage());
    }

    @Test
    void validate_empty_throwsException() {
        InvalidFilenameException exception = assertThrows(InvalidFilenameException.class,
                () -> service.validate(""));
        assertEquals("Filename cannot be null or empty", exception.getMessage());
    }

    @Test
    void validate_forbiddenChars_throwsException() {
        assertThrows(InvalidFilenameException.class,
                () -> service.validate("file?.pdf"));
        assertThrows(InvalidFilenameException.class,
                () -> service.validate("file /test.pdf"));
    }

    @Test
    void sanitize_validFile_remainsValid() {
        String result = service.sanitize("valid-file.pdf");
        assertEquals("valid-file.pdf", result);
    }

    @Test
    void sanitize_convertsToLowercase() {
        String result = service.sanitize("TEST.PDF");
        assertEquals("test.pdf", result);
    }

    @Test
    void sanitize_removesSpecialChars() {
        String input = "Test File?.pdf/\\:*\"<>|#@%+=@[] ";
        String result = service.sanitize(input);

        // 1. не null и не пусто
        assertNotNull(result);
        assertFalse(result.isEmpty());

        // 2. нет запрещённых символов из FORBIDDEN_PATTERN
        assertFalse(result.matches(".*[/\\\\:*\"<>|#%&+=@\\[\\] ].*"));

        // 3. содержит только допустимые символы [a-zA-Z0-9._-]
        assertFalse(result.matches(".*[^a-zA-Z0-9._-].*"));

        // 4. всё в нижнем регистре
        assertEquals(result.toLowerCase(), result);
    }
}
