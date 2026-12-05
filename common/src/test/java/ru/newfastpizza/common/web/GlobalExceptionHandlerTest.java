package ru.newfastpizza.common.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.ExternalServiceException;
import ru.newfastpizza.common.exception.ForbiddenException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.exception.UnauthorizedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/orders");

    @Test
    @DisplayName("Доменные исключения → соответствующие HTTP-статусы и единый формат ApiError")
    void domainExceptionsMapToStatuses() {
        assertThat(handler.handleNotFound(new NotFoundException("нет"), request).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleConflict(new ConflictException("конфликт"), request).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleForbidden(new ForbiddenException("нельзя"), request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(handler.handleUnauthorized(new UnauthorizedException("кто вы"), request).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleExternal(new ExternalServiceException("лежит"), request).getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    @DisplayName("В теле ошибки: статус, сообщение и путь запроса")
    void bodyContainsStatusMessageAndPath() {
        ApiError body = handler.handleConflict(new ConflictException("Заказ уже есть"), request).getBody();

        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(409);
        assertThat(body.message()).isEqualTo("Заказ уже есть");
        assertThat(body.path()).isEqualTo("/api/orders");
        assertThat(body.details()).isEmpty();
    }

    @Test
    @DisplayName("Ошибки валидации → 400 со списком полей")
    void validationErrorsListFields() throws Exception {
        MethodParameter parameter = new MethodParameter(getClass().getDeclaredMethod("dummy", String.class), 0);
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "login", "не должно быть пустым"));

        ResponseEntity<ApiError> response = handler.handleValidation(new MethodArgumentNotValidException(parameter, binding), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().details()).containsExactly("login: не должно быть пустым");
    }

    @Test
    @DisplayName("Оптимистическая блокировка и нарушение уникальности → 409")
    void concurrencyProblemsAreConflicts() {
        assertThat(handler.handleOptimisticLock(new OptimisticLockingFailureException("v"), request).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleDataIntegrity(new DataIntegrityViolationException("dup"), request).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Стандартные исключения Spring MVC сохраняют свой статус (405), а не превращаются в 500")
    void springMvcExceptionsKeepTheirStatus() {
        ResponseEntity<ApiError> response = handler.handleOther(new HttpRequestMethodNotSupportedException("PATCH"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    @DisplayName("Неожиданная ошибка → 500 без утечки внутренностей")
    void unexpectedErrorDoesNotLeakDetails() {
        ResponseEntity<ApiError> response = handler.handleOther(new IllegalStateException("password=secret"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).doesNotContain("secret");
    }

    @SuppressWarnings("unused")
    private void dummy(String argument) {
        // нужен только как источник MethodParameter для теста валидации
    }
}
