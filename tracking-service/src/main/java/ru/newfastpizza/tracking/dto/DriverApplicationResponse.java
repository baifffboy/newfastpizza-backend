package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.ApplicationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Заявка водителя (пароль не возвращается).
 *
 * @param id              идентификатор
 * @param lastName        фамилия
 * @param firstName       имя
 * @param login           логин
 * @param phone           телефон (может быть пустым)
 * @param status          статус
 * @param rejectionReason причина отказа
 * @param createdAt       время подачи
 * @param reviewedAt      время рассмотрения
 */
public record DriverApplicationResponse(
        UUID id,
        String lastName,
        String firstName,
        String login,
        String phone,
        ApplicationStatus status,
        String rejectionReason,
        Instant createdAt,
        Instant reviewedAt) {
}
