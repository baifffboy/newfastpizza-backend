package ru.newfastpizza.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Настройки JWT.
 *
 * @param secret     Base64-строка секрета HS256 (минимум 32 байта). Один и тот же секрет у api-gateway
 * @param accessTtl  время жизни access-токена
 * @param refreshTtl время жизни refresh-токена
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration accessTtl, Duration refreshTtl) {
}
