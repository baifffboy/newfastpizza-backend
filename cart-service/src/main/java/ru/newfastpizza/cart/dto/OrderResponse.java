package ru.newfastpizza.cart.dto;

import ru.newfastpizza.cart.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Заказ.
 *
 * @param id          идентификатор
 * @param status      статус (машиночитаемый)
 * @param statusLabel статус для показа клиенту
 * @param phone       телефон
 * @param address     адрес доставки
 * @param items       состав
 * @param total       стоимость
 * @param driverId    назначенный водитель (если есть)
 * @param etaMinutes  ориентировочное время доставки, минут
 * @param createdAt   время оформления
 * @param updatedAt   время последнего изменения
 */
public record OrderResponse(
        UUID id,
        OrderStatus status,
        String statusLabel,
        String phone,
        DeliveryAddress address,
        List<OrderItemResponse> items,
        BigDecimal total,
        UUID driverId,
        Integer etaMinutes,
        Instant createdAt,
        Instant updatedAt) {
}
