package ru.newfastpizza.tracking.dto;

import jakarta.validation.constraints.Size;

/**
 * Отклонение заявки.
 *
 * @param reason причина (необязательно)
 */
public record RejectApplicationRequest(@Size(max = 500) String reason) {
}
