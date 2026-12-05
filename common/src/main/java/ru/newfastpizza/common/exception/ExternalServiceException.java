package ru.newfastpizza.common.exception;

/** Недоступен или вернул ошибку смежный сервис / внешний API (HTTP 503). */
public class ExternalServiceException extends RuntimeException {

    public ExternalServiceException(String message) {
        super(message);
    }

    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
