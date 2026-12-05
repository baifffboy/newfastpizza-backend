package ru.newfastpizza.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Обновление пары токенов.
 *
 * @param refreshToken refresh-токен, полученный при входе
 */
public record RefreshRequest(@NotBlank String refreshToken) {
}
