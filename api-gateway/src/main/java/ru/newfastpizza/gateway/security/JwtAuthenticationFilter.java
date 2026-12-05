package ru.newfastpizza.gateway.security;

import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Глобальный фильтр безопасности:
 * <ol>
 *   <li>удаляет входящие X-User-Id / X-User-Role (их нельзя подделать снаружи);</li>
 *   <li>закрывает /internal/**;</li>
 *   <li>проверяет JWT и роль для непубличных путей;</li>
 *   <li>добавляет X-User-Id / X-User-Role для downstream-сервисов.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    static final String HEADER_USER_ID = "X-User-Id";
    static final String HEADER_USER_ROLE = "X-User-Role";

    private final JwtVerifier jwtVerifier;
    private final AccessPolicy accessPolicy;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        if (accessPolicy.isInternal(path)) {
            return reject(exchange, HttpStatus.FORBIDDEN, "Доступ к внутреннему API запрещён");
        }

        if (accessPolicy.isPublic(method, path)) {
            ServerHttpRequest sanitized = request.mutate().headers(headers -> {
                headers.remove(HEADER_USER_ID);
                headers.remove(HEADER_USER_ROLE);
            }).build();
            return chain.filter(exchange.mutate().request(sanitized).build());
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Требуется заголовок Authorization: Bearer <token>");
        }

        var user = jwtVerifier.verify(authorization.substring(7).trim());
        if (user.isEmpty()) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Токен недействителен или истёк");
        }

        var requiredRole = accessPolicy.requiredRole(path);
        if (requiredRole.isPresent() && !requiredRole.get().equals(user.get().role())) {
            return reject(exchange, HttpStatus.FORBIDDEN, "Недостаточно прав для этого раздела");
        }

        ServerHttpRequest authenticated = request.mutate().headers(headers -> {
            headers.remove(HEADER_USER_ID);
            headers.remove(HEADER_USER_ROLE);
            headers.add(HEADER_USER_ID, user.get().userId());
            headers.add(HEADER_USER_ROLE, user.get().role());
        }).build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status.value()
                + ",\"error\":\"" + status.getReasonPhrase() + "\",\"message\":\"" + message
                + "\",\"path\":\"" + exchange.getRequest().getURI().getPath() + "\",\"details\":[]}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}
