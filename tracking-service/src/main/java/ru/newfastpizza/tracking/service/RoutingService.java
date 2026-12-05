package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import ru.newfastpizza.tracking.client.YandexRoutingClient;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.RouteInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Построение маршрута. Основной источник — Яндекс Router API, результат кэшируется в Redis.
 * Если ключ не задан или API недоступен — приближённый расчёт по прямой (в кэш не попадает).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoutingService {

    private final YandexRoutingClient yandexRoutingClient;
    private final DeliveryProperties properties;

    /**
     * @param fromLat широта старта
     * @param fromLon долгота старта
     * @param toLat   широта финиша
     * @param toLon   долгота финиша
     * @return маршрут
     */
    @Cacheable(cacheNames = "routes",
            key = "T(java.lang.String).format('%.4f_%.4f_%.4f_%.4f', #fromLat, #fromLon, #toLat, #toLon)",
            unless = "#result.approximate()")
    public RouteInfo buildRoute(double fromLat, double fromLon, double toLat, double toLon) {
        if (yandexRoutingClient.isConfigured()) {
            try {
                Optional<RouteInfo> route = yandexRoutingClient.route(fromLat, fromLon, toLat, toLon);
                if (route.isPresent()) {
                    return route.get();
                }
                log.warn("Яндекс не вернул маршрут, используем приближённый расчёт");
            } catch (RuntimeException e) {
                log.warn("Яндекс Router API недоступен ({}), используем приближённый расчёт", e.getMessage());
            }
        }
        return approximate(fromLat, fromLon, toLat, toLon);
    }

    RouteInfo approximate(double fromLat, double fromLon, double toLat, double toLon) {
        double straight = GeoUtils.distanceMeters(fromLat, fromLon, toLat, toLon);
        double distance = straight * properties.roadFactor();
        double metersPerSecond = properties.averageSpeedKmh() / 3.6;
        int seconds = (int) Math.round(distance / metersPerSecond);
        List<double[]> line = new ArrayList<>();
        line.add(new double[]{fromLat, fromLon});
        line.add(new double[]{toLat, toLon});
        return new RouteInfo((int) Math.round(distance), seconds, line, true);
    }
}
