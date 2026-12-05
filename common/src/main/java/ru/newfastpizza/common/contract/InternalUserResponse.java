package ru.newfastpizza.common.contract;

import ru.newfastpizza.common.security.Role;

import java.util.UUID;

/**
 * Краткие данные об учётной записи для межсервисных вызовов.
 *
 * @param id      идентификатор пользователя
 * @param login   логин
 * @param role    роль
 * @param blocked признак блокировки
 */
public record InternalUserResponse(UUID id, String login, Role role, boolean blocked) {
}
