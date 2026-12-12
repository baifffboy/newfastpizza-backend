package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.model.CheckStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Заявка водителя (пароль не возвращается).
 *
 * @param id                идентификатор
 * @param lastName          фамилия
 * @param firstName         имя
 * @param login             логин
 * @param phone             телефон (может быть пустым)
 * @param city              город
 * @param experience        опыт работы
 * @param licenseCategory   категория удостоверения
 * @param licenseValidUntil срок действия удостоверения
 * @param vehicle           транспорт
 * @param schedule          предпочтительный график
 * @param about             о себе
 * @param dataConsentAt     когда получено согласие на обработку персональных данных
 * @param documentsCheck    проверка документов (отмечает администратор)
 * @param medicalCheck      предварительный медосмотр (отмечает администратор)
 * @param skillsCheck       проверка навыков / испытание (отмечает администратор)
 * @param status            статус
 * @param rejectionReason   причина отказа
 * @param createdAt         время подачи
 * @param reviewedAt        время рассмотрения
 */
public record DriverApplicationResponse(
        UUID id,
        String lastName,
        String firstName,
        String login,
        String phone,
        String city,
        String experience,
        String licenseCategory,
        LocalDate licenseValidUntil,
        String vehicle,
        String schedule,
        String about,
        Instant dataConsentAt,
        CheckStatus documentsCheck,
        CheckStatus medicalCheck,
        CheckStatus skillsCheck,
        ApplicationStatus status,
        String rejectionReason,
        Instant createdAt,
        Instant reviewedAt) {
}
