package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DeliveryStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Доставка глазами водителя.
 *
 * @param id             идентификатор доставки
 * @param orderId        идентификатор заказа
 * @param status         статус
 * @param addressText    адрес клиента
 * @param latitude       широта точки доставки
 * @param longitude      долгота точки доставки
 * @param customerPhone  телефон клиента
 * @param totalAmount    сумма заказа
 * @param distanceMeters длина маршрута
 * @param etaMinutes     ориентировочное время, минут
 * @param route          маршрут от филиала до клиента
 */
public record DeliveryResponse(
        UUID id,
        UUID orderId,
        DeliveryStatus status,
        String addressText,
        double latitude,
        double longitude,
        String customerPhone,
        BigDecimal totalAmount,
        Integer distanceMeters,
        Integer etaMinutes,
        List<GeoPoint> route) {
}
