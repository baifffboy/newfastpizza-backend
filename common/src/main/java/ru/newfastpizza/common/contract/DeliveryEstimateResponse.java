package ru.newfastpizza.common.contract;

/**
 * Результат расчёта доставки от единственного филиала до точки доставки.
 *
 * @param latitude        широта точки доставки (после геокодирования, если был передан адрес)
 * @param longitude       долгота точки доставки
 * @param resolvedAddress адрес, найденный геокодером (может быть {@code null})
 * @param distanceMeters  длина маршрута, метров
 * @param etaMinutes      ориентировочное время до вручения (приготовление + дорога), минут
 */
public record DeliveryEstimateResponse(
        double latitude,
        double longitude,
        String resolvedAddress,
        int distanceMeters,
        int etaMinutes) {
}
