package ru.newfastpizza.common.contract;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Запрос на смену этапа доставки заказа (tracking-service → cart-service).
 *
 * @param stage    новый этап
 * @param driverId водитель, выполняющий заказ
 */
public record DeliveryStageRequest(@NotNull DeliveryStage stage, @NotNull UUID driverId) {
}
