package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.NotNull;
import ru.newfastpizza.tracking.model.DriverStatus;

/**
 * Смена статуса водителя.
 *
 * @param status новый статус
 */
public record DriverStatusRequest(@NotNull DriverStatus status) {
}
