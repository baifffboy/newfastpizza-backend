package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DriverStatus;

import java.time.Instant;

/**
 * Водитель для клиента (без персональных данных кроме имени).
 *
 * @param firstName         имя
 * @param status            статус
 * @param location          последняя позиция (может быть {@code null}, если давно не обновлялась)
 * @param locationUpdatedAt время последней позиции
 */
public record TrackingDriverInfo(String firstName, DriverStatus status, GeoPoint location, Instant locationUpdatedAt) {
}
