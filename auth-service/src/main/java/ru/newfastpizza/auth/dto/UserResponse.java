package ru.newfastpizza.auth.dto;

import ru.newfastpizza.common.security.Role;

import java.time.Instant;
import java.util.UUID;

/**
 * Профиль пользователя.
 *
 * @param id        идентификатор
 * @param login     логин
 * @param firstName имя
 * @param lastName  фамилия
 * @param role      роль
 * @param createdAt дата регистрации
 */
public record UserResponse(UUID id, String login, String firstName, String lastName, Role role, Instant createdAt) {
}
