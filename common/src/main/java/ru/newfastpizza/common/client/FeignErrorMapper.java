package ru.newfastpizza.common.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.ExternalServiceException;
import ru.newfastpizza.common.exception.ForbiddenException;
import ru.newfastpizza.common.exception.NotFoundException;

/**
 * Преобразует HTTP-ответ смежного сервиса (формат {@link ru.newfastpizza.common.web.ApiError})
 * в доменное исключение. Не зависит от Feign — используется в ErrorDecoder каждого сервиса.
 */
public final class FeignErrorMapper {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FeignErrorMapper() {
    }

    /**
     * @param serviceName название вызываемого сервиса (для сообщения)
     * @param status      HTTP-статус ответа
     * @param body        тело ответа (может быть {@code null})
     * @return исключение, соответствующее статусу
     */
    public static RuntimeException map(String serviceName, int status, String body) {
        String message = extractMessage(body);
        return switch (status) {
            case 400, 422 -> new BadRequestException(message != null ? message : "Некорректный запрос к " + serviceName);
            case 401, 403 -> new ForbiddenException(message != null ? message : "Доступ запрещён сервисом " + serviceName);
            case 404 -> new NotFoundException(message != null ? message : "Ресурс не найден в " + serviceName);
            case 409 -> new ConflictException(message != null ? message : "Конфликт состояния в " + serviceName);
            // 503 — смежный сервис сам сообщает понятную причину (например, «геокодер не настроен»): передаём её клиенту.
            // Тексты остальных 5xx наружу не отдаём: в них могут быть внутренние подробности
            case 503 -> new ExternalServiceException(message != null ? message : "Сервис " + serviceName + " временно недоступен");
            default -> new ExternalServiceException("Сервис " + serviceName + " вернул ошибку " + status);
        };
    }

    private static String extractMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(body).path("message");
            return node.isTextual() ? node.asText() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
