package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DriverStatus;

import java.util.UUID;

/**
 * Водитель в списке администратора.
 *
 * @param id                  идентификатор
 * @param login               логин
 * @param firstName           имя
 * @param lastName            фамилия
 * @param phone               телефон (может быть пустым)
 * @param status              рабочий статус
 * @param statusLabel         статус для показа
 * @param blocked             заблокирован ли
 * @param completedDeliveries число доставленных заказов
 * @param online              водитель недавно присылал геопозицию (без этого заказы ему не назначаются)
 */
public record AdminDriverResponse(
        UUID id,
        String login,
        String firstName,
        String lastName,
        String phone,
        DriverStatus status,
        String statusLabel,
        boolean blocked,
        long completedDeliveries,
        boolean online) {
}
