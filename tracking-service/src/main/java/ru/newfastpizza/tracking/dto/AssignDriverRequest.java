package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Ручное назначение курьера на заказ.
 *
 * @param driverId водитель
 */
public record AssignDriverRequest(@NotNull UUID driverId) {
}
