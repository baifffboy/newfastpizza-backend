package ru.newfastpizza.tracking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки Яндекс API. Без ключа сервис работает в режиме приближённого расчёта по прямой.
 *
 * @param apiKey      ключ (общий для Router API и Геокодера; в продакшене — из переменной окружения)
 * @param routingUrl  базовый URL Яндекс Router API
 * @param geocoderUrl базовый URL Яндекс Геокодера
 */
@ConfigurationProperties(prefix = "app.yandex")
public record YandexProperties(String apiKey, String routingUrl, String geocoderUrl) {

    /** @return {@code true}, если ключ задан */
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
