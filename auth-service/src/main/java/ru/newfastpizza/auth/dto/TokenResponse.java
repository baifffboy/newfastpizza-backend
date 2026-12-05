package ru.newfastpizza.auth.dto;

import ru.newfastpizza.common.security.Role;

import java.util.UUID;

/**
 * Пара токенов и краткие данные о пользователе.
 *
 * @param accessToken      короткоживущий JWT для заголовка {@code Authorization: Bearer ...}
 * @param refreshToken     долгоживущий JWT для получения новой пары
 * @param tokenType        всегда {@code Bearer}
 * @param expiresInSeconds время жизни access-токена, секунд
 * @param userId           идентификатор пользователя
 * @param role             роль (по ней приложение выбирает режим: клиент / водитель)
 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UUID userId,
        Role role) {
}
