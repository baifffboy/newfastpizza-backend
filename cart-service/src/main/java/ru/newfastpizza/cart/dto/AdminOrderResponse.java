package ru.newfastpizza.cart.dto;

import ru.newfastpizza.cart.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Заказ глазами администратора (только чтение).
 *
 * @param id          идентификатор заказа
 * @param customerId  идентификатор клиента
 * @param phone       телефон клиента (имени клиента cart-service не хранит)
 * @param addressText адрес доставки текстом
 * @param latitude    широта точки доставки
 * @param longitude   долгота точки доставки
 * @param status      статус (машиночитаемый)
 * @param statusLabel статус для показа («принят», «готовится», «в пути», «доставлен», «отменён»)
 * @param total       стоимость заказа
 * @param driverId    назначенный водитель (если есть)
 * @param etaMinutes  ориентировочное время доставки, минут
 * @param createdAt   время оформления
 * @param updatedAt   время последнего изменения
 * @param items       состав заказа
 */
public record AdminOrderResponse(
        UUID id,
        UUID customerId,
        String phone,
        String addressText,
        double latitude,
        double longitude,
        OrderStatus status,
        String statusLabel,
        BigDecimal total,
        UUID driverId,
        Integer etaMinutes,
        Instant createdAt,
        Instant updatedAt,
        List<OrderItemResponse> items) {
}
