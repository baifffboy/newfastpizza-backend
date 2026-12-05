package ru.newfastpizza.common.exception;

/** Недостаточно прав или учётная запись заблокирована (HTTP 403). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }

    public ForbiddenException(String message, Throwable cause) {
        super(message, cause);
    }
}
