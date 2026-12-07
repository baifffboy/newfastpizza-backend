package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DeliveryStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Доставка в истории водителя (для администратора).
 *
 * @param id             идентификатор доставки
 * @param orderId        идентификатор заказа
 * @param status         статус доставки
 * @param addressText    адрес клиента
 * @param customerPhone  телефон клиента
 * @param totalAmount    сумма заказа
 * @param distanceMeters длина маршрута
 * @param etaMinutes     ориентировочное время, минут
 * @param createdAt      когда создана доставка
 * @param updatedAt      последнее изменение
 */
public record AdminDeliveryResponse(
        UUID id,
        UUID orderId,
        DeliveryStatus status,
        String addressText,
        String customerPhone,
        BigDecimal totalAmount,
        Integer distanceMeters,
        Integer etaMinutes,
        Instant createdAt,
        Instant updatedAt) {
}
