package ru.newfastpizza.tracking.model;

/** Статус заявки водителя на регистрацию. */
public enum ApplicationStatus {
    /** Ожидает решения администратора. */
    PENDING,
    /** Одобрена: создана учётная запись водителя. */
    APPROVED,
    /** Отклонена. */
    REJECTED
}
