package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DeliveryStatus;

import java.util.List;
import java.util.UUID;

/**
 * Состояние доставки для клиента. Водитель и маршрут показываются после принятия заказа водителем.
 *
 * @param orderId     заказ
 * @param status      статус доставки
 * @param etaMinutes  ориентировочное время
 * @param branch      точка филиала
 * @param destination точка доставки
 * @param driver      водитель с позицией (или {@code null})
 * @param route       маршрут (или пустой список)
 */
public record TrackingResponse(
        UUID orderId,
        DeliveryStatus status,
        Integer etaMinutes,
        GeoPoint branch,
        GeoPoint destination,
        TrackingDriverInfo driver,
        List<GeoPoint> route) {
}
