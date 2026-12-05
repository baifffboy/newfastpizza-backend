package ru.newfastpizza.tracking.dto;

import java.time.Instant;

/**
 * Последняя известная позиция водителя.
 *
 * @param latitude  широта
 * @param longitude долгота
 * @param updatedAt время получения
 */
public record DriverLocation(double latitude, double longitude, Instant updatedAt) {
}
