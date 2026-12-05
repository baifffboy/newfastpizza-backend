package ru.newfastpizza.tracking.dto;

import java.io.Serializable;
import java.util.List;

/**
 * Маршрут между двумя точками. {@link Serializable} — результат кэшируется в Redis.
 *
 * @param distanceMeters  длина, метров
 * @param durationSeconds время в пути, секунд
 * @param polyline        точки маршрута как пары {@code [широта, долгота]}
 * @param approximate     {@code true}, если маршрут оценён по прямой (Яндекс недоступен) и в кэш не попадает
 */
public record RouteInfo(int distanceMeters, int durationSeconds, List<double[]> polyline, boolean approximate) implements Serializable {
}
