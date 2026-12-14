package ru.newfastpizza.gateway.security;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Optional;

/**
 * Правила доступа на уровне шлюза: какие запросы публичны и какая роль нужна для остальных.
 * Сами сервисы наружу не публикуются, поэтому шлюз — единственная точка контроля доступа.
 */
@Component
public class AccessPolicy {

    private final AntPathMatcher matcher = new AntPathMatcher();

    private record Rule(HttpMethod method, String pattern) {
    }

    private static final List<Rule> PUBLIC_RULES = List.of(
            new Rule(HttpMethod.POST, "/api/auth/register"),
            new Rule(HttpMethod.POST, "/api/auth/login"),
            new Rule(HttpMethod.POST, "/api/auth/refresh"),
            new Rule(HttpMethod.POST, "/api/auth/logout"),
            new Rule(HttpMethod.GET, "/api/menu/**"),
            new Rule(HttpMethod.POST, "/api/drivers/applications"),
            new Rule(HttpMethod.GET, "/actuator/health/**"),
            new Rule(HttpMethod.GET, "/actuator/health"),
            new Rule(HttpMethod.GET, "/swagger-ui.html"),
            new Rule(HttpMethod.GET, "/swagger-ui/**"),
            new Rule(HttpMethod.GET, "/webjars/**"),
            new Rule(HttpMethod.GET, "/v3/api-docs/**"),
            new Rule(HttpMethod.GET, "/docs/**"));

    /**
     * @param method HTTP-метод
     * @param path   путь запроса
     * @return {@code true}, если токен не требуется
     */
    public boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.OPTIONS.equals(method)) {
            return true;
        }
        return PUBLIC_RULES.stream()
                .anyMatch(rule -> rule.method().equals(method) && matcher.match(rule.pattern(), path));
    }

    /** @return {@code true} для путей внутреннего API, которые снаружи недоступны */
    public boolean isInternal(String path) {
        return path.startsWith("/internal/") || path.equals("/internal");
    }

    /**
     * @param path путь запроса
     * @return роль, которая требуется для пути; пусто — достаточно любой аутентифицированной роли
     */
    public Optional<String> requiredRole(String path) {
        if (matcher.match("/api/admin/**", path)) {
            return Optional.of("ADMIN");
        }
        if (matcher.match("/api/driver/**", path)) {
            return Optional.of("DRIVER");
        }
        if (matcher.match("/api/cart/**", path)
                || matcher.match("/api/orders/**", path)
                || matcher.match("/api/tracking/**", path)) {
            return Optional.of("CUSTOMER");
        }
        return Optional.empty();
    }
}
