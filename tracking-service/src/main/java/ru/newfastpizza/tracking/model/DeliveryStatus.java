package ru.newfastpizza.tracking.model;

import java.util.List;

/** Статус доставки в tracking-service. */
public enum DeliveryStatus {
    /** Водитель ещё не найден. */
    PENDING,
    /** Назначена водителю, ждём подтверждения. */
    ASSIGNED,
    /** Водитель принял — заказ готовится. */
    PREPARING,
    /** Водитель едет к клиенту. */
    ON_THE_WAY,
    /** Доставлено. */
    DELIVERED,
    /** Отменено. */
    CANCELLED;

    /** Статусы, при которых водитель занят этой доставкой. */
    public static final List<DeliveryStatus> ACTIVE = List.of(ASSIGNED, PREPARING, ON_THE_WAY);
}
