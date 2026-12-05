package ru.newfastpizza.common.exception;

/** Некорректный запрос или нарушение бизнес-валидации (HTTP 400). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }

    public BadRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
