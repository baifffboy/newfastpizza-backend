package ru.newfastpizza.tracking.client;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.newfastpizza.tracking.config.YandexProperties;
import ru.newfastpizza.tracking.dto.RouteInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Клиент Яндекс Router API v2 ({@code GET /v2/route?waypoints=lat,lon|lat,lon&apikey=...}).
 * Ответ: {@code route.legs[].steps[]} с полями {@code length} (м), {@code duration} (с) и
 * {@code polyline.points} (пары [широта, долгота]).
 * Формат разбирается защитно; сверьте его на реальном ключе.
 */
@Slf4j
@Component
public class YandexRoutingClient {

    private final YandexProperties properties;
    private final RestClient restClient;

    public YandexRoutingClient(YandexProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // Суммарно геокодер + маршрут не дольше ~6 с: это меньше таймаута cart-service → tracking-service (10 с),
        // поэтому медленный ответ Яндекса не превращается в «смежный сервис недоступен»
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(1500);
        this.restClient = builder.baseUrl(properties.routingUrl()).requestFactory(factory).build();
    }

    /** @return {@code true}, если задан ключ Router API */
    public boolean isConfigured() {
        return properties.isRoutingConfigured();
    }

    /**
     * Строит маршрут на автомобиле.
     *
     * @param fromLat широта старта
     * @param fromLon долгота старта
     * @param toLat   широта финиша
     * @param toLon   долгота финиша
     * @return маршрут или пусто, если ответ не содержит маршрута
     */
    public Optional<RouteInfo> route(double fromLat, double fromLon, double toLat, double toLon) {
        String waypoints = fromLat + "," + fromLon + "|" + toLat + "," + toLon;
        JsonNode root = restClient.get()
                .uri("/v2/route?waypoints={wp}&apikey={key}", waypoints, properties.routingApiKey())
                .retrieve()
                .body(JsonNode.class);
        if (root == null) {
            return Optional.empty();
        }
        JsonNode legs = root.path("route").path("legs");
        if (!legs.isArray() || legs.isEmpty()) {
            return Optional.empty();
        }
        double length = 0;
        double duration = 0;
        List<double[]> polyline = new ArrayList<>();
        for (JsonNode leg : legs) {
            for (JsonNode step : leg.path("steps")) {
                length += step.path("length").asDouble();
                duration += step.path("duration").asDouble();
                for (JsonNode point : step.path("polyline").path("points")) {
                    if (point.isArray() && point.size() >= 2) {
                        polyline.add(new double[]{point.get(0).asDouble(), point.get(1).asDouble()});
                    }
                }
            }
        }
        if (length <= 0) {
            return Optional.empty();
        }
        return Optional.of(new RouteInfo((int) Math.round(length), (int) Math.round(duration), polyline, false));
    }
}
