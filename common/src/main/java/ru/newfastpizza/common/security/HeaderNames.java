package ru.newfastpizza.common.security;

/**
 * Имена заголовков, которые API-шлюз добавляет после проверки JWT.
 * Входящие значения этих заголовков от внешних клиентов шлюз всегда удаляет.
 */
public final class HeaderNames {

    /** Идентификатор аутентифицированного пользователя (UUID). */
    public static final String USER_ID = "X-User-Id";

    /** Роль аутентифицированного пользователя (см. {@link Role}). */
    public static final String USER_ROLE = "X-User-Role";

    private HeaderNames() {
    }
}
