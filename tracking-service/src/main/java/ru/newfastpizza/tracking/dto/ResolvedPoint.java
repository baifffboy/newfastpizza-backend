package ru.newfastpizza.tracking.dto;

/**
 * Точка доставки после геокодирования.
 *
 * @param latitude  широта
 * @param longitude долгота
 * @param address   адрес текстом (может быть {@code null})
 */
public record ResolvedPoint(double latitude, double longitude, String address) {
}
