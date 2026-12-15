package ru.newfastpizza.common.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.ExternalServiceException;
import ru.newfastpizza.common.exception.ForbiddenException;
import ru.newfastpizza.common.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;

class FeignErrorMapperTest {

    @Test
    @DisplayName("409 от смежного сервиса → ConflictException с сообщением из тела ответа")
    void conflictKeepsMessageFromBody() {
        RuntimeException ex = FeignErrorMapper.map("cart-service", 409, "{\"message\":\"Заказ уже отменён\"}");

        assertThat(ex).isInstanceOf(ConflictException.class).hasMessage("Заказ уже отменён");
    }

    @Test
    @DisplayName("Статусы 400/422/401/403/404 маппятся в соответствующие исключения")
    void statusesAreMappedToDomainExceptions() {
        assertThat(FeignErrorMapper.map("s", 400, null)).isInstanceOf(BadRequestException.class);
        assertThat(FeignErrorMapper.map("s", 422, null)).isInstanceOf(BadRequestException.class);
        assertThat(FeignErrorMapper.map("s", 401, null)).isInstanceOf(ForbiddenException.class);
        assertThat(FeignErrorMapper.map("s", 403, null)).isInstanceOf(ForbiddenException.class);
        assertThat(FeignErrorMapper.map("s", 404, null)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("5xx → ExternalServiceException (в API станет 503)")
    void serverErrorsBecomeExternalServiceException() {
        RuntimeException ex = FeignErrorMapper.map("tracking-service", 500, "{\"message\":\"secret stacktrace\"}");

        assertThat(ex).isInstanceOf(ExternalServiceException.class);
        assertThat(ex.getMessage()).contains("tracking-service").doesNotContain("secret");
    }

    @Test
    @DisplayName("503 со своим сообщением → причина передаётся клиенту")
    void unavailableKeepsDownstreamReason() {
        RuntimeException ex = FeignErrorMapper.map("tracking-service", 503, "{\"message\":\"Геокодер не настроен\"}");

        assertThat(ex).isInstanceOf(ExternalServiceException.class);
        assertThat(ex.getMessage()).isEqualTo("Геокодер не настроен");
    }

    @Test
    @DisplayName("Тело не JSON или пустое → сообщение по умолчанию, без падения")
    void nonJsonBodyFallsBackToDefaultMessage() {
        assertThat(FeignErrorMapper.map("auth-service", 404, "<html>oops</html>").getMessage()).contains("auth-service");
        assertThat(FeignErrorMapper.map("auth-service", 404, "").getMessage()).contains("auth-service");
    }
}
