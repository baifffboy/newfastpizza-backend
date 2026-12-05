package ru.newfastpizza.common.contract;

/**
 * Запрос на расчёт доставки (cart-service → tracking-service).
 * Нужно указать либо {@code address}, либо пару координат.
 *
 * @param address   адрес текстом
 * @param latitude  широта выбранной на карте точки
 * @param longitude долгота выбранной на карте точки
 */
public record DeliveryEstimateRequest(String address, Double latitude, Double longitude) {
}
