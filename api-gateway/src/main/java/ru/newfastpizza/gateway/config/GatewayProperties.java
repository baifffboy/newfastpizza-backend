package ru.newfastpizza.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Настройки шлюза.
 *
 * @param jwt      параметры проверки JWT
 * @param services адреса downstream-сервисов
 * @param cors     разрешённые источники для браузерного фронтенда
 */
@ConfigurationProperties(prefix = "app")
public record GatewayProperties(Jwt jwt, Services services, Cors cors) {

    /** @param secret Base64-секрет HS256, тот же, что у auth-service */
    public record Jwt(String secret) {
    }

    /**
     * @param auth     адрес auth-service
     * @param cart     адрес cart-service
     * @param tracking адрес tracking-service
     */
    public record Services(String auth, String cart, String tracking) {
    }

    /** @param allowedOrigins список origin (например, http://localhost:5173 для Vite) */
    public record Cors(List<String> allowedOrigins) {
    }
}
