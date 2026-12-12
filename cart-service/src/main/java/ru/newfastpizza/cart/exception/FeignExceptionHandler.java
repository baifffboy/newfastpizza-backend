package ru.newfastpizza.cart.exception;

import feign.RetryableException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.newfastpizza.common.web.ApiError;

import java.time.Instant;
import java.util.List;

/** Сетевые сбои при вызове других сервисов (таймаут, отказ соединения) → 503. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class FeignExceptionHandler {

    @ExceptionHandler(RetryableException.class)
    public ResponseEntity<ApiError> handleUnavailable(RetryableException ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(),
                "Сервис доставки (tracking-service) не отвечает. Проверьте, что он запущен: docker compose ps, docker compose logs tracking-service", request.getRequestURI(), List.of()));
    }
}
