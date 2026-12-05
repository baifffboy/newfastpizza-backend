package ru.newfastpizza.common.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ru.newfastpizza.common.security.Role;

/**
 * Создание учётной записи сервисом-владельцем (tracking-service при одобрении заявки водителя).
 * Пароль передаётся уже в виде BCrypt-хеша.
 *
 * @param login        логин
 * @param passwordHash BCrypt-хеш пароля
 * @param firstName    имя
 * @param lastName     фамилия
 * @param role         роль
 */
public record InternalCreateUserRequest(
        @NotBlank String login,
        @NotBlank String passwordHash,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotNull Role role) {
}
