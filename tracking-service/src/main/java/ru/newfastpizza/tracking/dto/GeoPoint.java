package ru.newfastpizza.tracking.dto;

/**
 * Географическая точка.
 *
 * @param latitude  широта
 * @param longitude долгота
 */
public record GeoPoint(double latitude, double longitude) {
}
