package ru.newfastpizza.common.contract;

/** Этапы доставки, которые tracking-service сообщает в cart-service синхронно (Feign). */
public enum DeliveryStage {
    /** Водитель принял заказ — заказ готовится. */
    PREPARING,
    /** Водитель забрал заказ и едет к клиенту. */
    ON_THE_WAY,
    /** Заказ вручён клиенту. */
    DELIVERED
}
