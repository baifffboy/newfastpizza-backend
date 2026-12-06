package ru.newfastpizza.tracking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки Яндекс API. В Кабинете разработчика для каждого сервиса нужен <b>отдельный ключ</b>,
 * поэтому ключей два. Без ключа соответствующая функция отключается: маршрут оценивается по прямой,
 * а адрес текстом не геокодируется (работают координаты точки с карты).
 *
 * @param routingApiKey  ключ сервиса «Матрица расстояний и построение маршрута» (Router API)
 * @param geocoderApiKey ключ сервиса «JavaScript API и HTTP Геокодер»
 * @param routingUrl     базовый URL Яндекс Router API
 * @param geocoderUrl    базовый URL Яндекс Геокодера
 */
@ConfigurationProperties(prefix = "app.yandex")
public record YandexProperties(String routingApiKey, String geocoderApiKey, String routingUrl, String geocoderUrl) {

    /** @return {@code true}, если задан ключ Router API */
    public boolean isRoutingConfigured() {
        return routingApiKey != null && !routingApiKey.isBlank();
    }

    /** @return {@code true}, если задан ключ Геокодера */
    public boolean isGeocoderConfigured() {
        return geocoderApiKey != null && !geocoderApiKey.isBlank();
    }
}
