package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.DriverStatus;

import java.util.UUID;

/**
 * Водитель.
 *
 * @param id          идентификатор
 * @param login       логин
 * @param firstName   имя
 * @param lastName    фамилия
 * @param phone       телефон (может быть пустым)
 * @param status      статус
 * @param statusLabel статус для показа
 * @param blocked     заблокирован ли
 */
public record DriverResponse(UUID id, String login, String firstName, String lastName, String phone, DriverStatus status, String statusLabel, boolean blocked) {
}
