package ru.newfastpizza.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Заказ автоматически назначен свободному водителю (водитель ещё должен его принять).
 *
 * @param orderId        идентификатор заказа
 * @param deliveryId     идентификатор доставки в tracking-service
 * @param driverId       идентификатор водителя
 * @param etaMinutes     ориентировочное время доставки, минут
 * @param distanceMeters длина маршрута, метров
 * @param occurredAt     время события
 */
public record DriverAssignedEvent(
        UUID orderId,
        UUID deliveryId,
        UUID driverId,
        Integer etaMinutes,
        Integer distanceMeters,
        Instant occurredAt) {
}
