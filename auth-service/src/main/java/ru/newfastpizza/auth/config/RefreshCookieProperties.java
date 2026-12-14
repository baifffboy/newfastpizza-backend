package ru.newfastpizza.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки cookie с refresh-токеном.
 *
 * @param name     имя cookie
 * @param secure   {@code true} — cookie уходит только по HTTPS (в проде обязательно)
 * @param sameSite {@code Lax} (фронт и API на одном сайте) или {@code None} (разные сайты, тогда нужен {@code secure=true})
 * @param path     путь, на который браузер отправляет cookie; сужен до /api/auth, чтобы токен не ездил с остальными запросами
 */
@ConfigurationProperties(prefix = "app.refresh-cookie")
public record RefreshCookieProperties(String name, boolean secure, String sameSite, String path) {
}
