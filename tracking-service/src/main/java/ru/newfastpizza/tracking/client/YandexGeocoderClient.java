package ru.newfastpizza.tracking.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.newfastpizza.common.exception.ExternalServiceException;
import ru.newfastpizza.tracking.config.YandexProperties;
import ru.newfastpizza.tracking.dto.ResolvedPoint;

import java.util.Optional;

/**
 * Клиент Яндекс Геокодера (HTTP API v1): адрес текстом → координаты.
 * Координаты в ответе идут в порядке «долгота широта» ({@code Point.pos}).
 */
@Component
public class YandexGeocoderClient {

    private final YandexProperties properties;
    private final RestClient restClient;

    public YandexGeocoderClient(YandexProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // Суммарно геокодер + маршрут не дольше ~6 с: это меньше таймаута cart-service → tracking-service (10 с),
        // поэтому медленный ответ Яндекса не превращается в «смежный сервис недоступен»
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(1500);
        this.restClient = builder.baseUrl(properties.geocoderUrl()).requestFactory(factory).build();
    }

    /**
     * @param address адрес текстом
     * @return найденная точка или пусто
     * @throws ExternalServiceException если ключ Геокодера не настроен
     */
    public Optional<ResolvedPoint> geocode(String address) {
        if (!properties.isGeocoderConfigured()) {
            throw new ExternalServiceException("Геокодер не настроен (нет YANDEX_GEOCODER_API_KEY): передайте координаты точки доставки");
        }
        JsonNode root = restClient.get()
                .uri("/v1/?apikey={key}&geocode={q}&format=json&results=1&lang=ru_RU", properties.geocoderApiKey(), address)
                .retrieve()
                .body(JsonNode.class);
        if (root == null) {
            return Optional.empty();
        }
        JsonNode members = root.path("response").path("GeoObjectCollection").path("featureMember");
        if (!members.isArray() || members.isEmpty()) {
            return Optional.empty();
        }
        JsonNode geoObject = members.get(0).path("GeoObject");
        String[] pos = geoObject.path("Point").path("pos").asText("").split(" ");
        if (pos.length != 2) {
            return Optional.empty();
        }
        String text = geoObject.path("metaDataProperty").path("GeocoderMetaData").path("text").asText(null);
        return Optional.of(new ResolvedPoint(Double.parseDouble(pos[1]), Double.parseDouble(pos[0]), text));
    }
}
