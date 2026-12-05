package ru.newfastpizza.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Клиент подтвердил заказ. Координаты доставки к этому моменту уже определены.
 *
 * @param orderId       идентификатор заказа
 * @param customerId    идентификатор клиента
 * @param customerPhone телефон для связи курьера с клиентом
 * @param addressText   адрес доставки текстом (может быть пустым, если клиент выбрал точку на карте)
 * @param latitude      широта точки доставки
 * @param longitude     долгота точки доставки
 * @param totalAmount   стоимость заказа
 * @param occurredAt    время события
 */
public record OrderConfirmedEvent(
        UUID orderId,
        UUID customerId,
        String customerPhone,
        String addressText,
        double latitude,
        double longitude,
        BigDecimal totalAmount,
        Instant occurredAt) {
}
