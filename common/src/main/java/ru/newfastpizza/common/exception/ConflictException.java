package ru.newfastpizza.common.exception;

/** Конфликт состояния ресурса (HTTP 409): недопустимый переход статуса, дубликат и т.п. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
