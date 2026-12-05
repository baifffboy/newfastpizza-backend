package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import ru.newfastpizza.tracking.model.DriverStatus;

/**
 * Периодическая отправка позиции (раз в ~10 секунд) и, при желании, текущего статуса.
 *
 * @param latitude  широта
 * @param longitude долгота
 * @param status    текущий статус водителя (необязательно)
 */
public record LocationPingRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        DriverStatus status) {
}
