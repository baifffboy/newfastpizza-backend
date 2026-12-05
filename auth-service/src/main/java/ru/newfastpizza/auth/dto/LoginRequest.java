package ru.newfastpizza.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Вход по логину и паролю (клиент, водитель, администратор).
 *
 * @param login    логин
 * @param password пароль
 */
public record LoginRequest(@NotBlank String login, @NotBlank String password) {
}
