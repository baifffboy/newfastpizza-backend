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
 * @param status      статус
 * @param statusLabel статус для показа
 * @param blocked     заблокирован ли
 */
public record DriverResponse(UUID id, String login, String firstName, String lastName, DriverStatus status, String statusLabel, boolean blocked) {
}
