package ru.otp.fileservice.exception;

public class InvalidPageRangeException extends RuntimeException {
    public InvalidPageRangeException(String message) {
        super(message);
    }
}
