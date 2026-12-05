package ru.newfastpizza.gateway.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtVerifier jwtVerifier;
    @Mock
    private GatewayFilterChain chain;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtVerifier, new AccessPolicy());
        lenient().when(chain.filter(any())).thenReturn(Mono.empty());
    }

    private MockServerWebExchange exchange(MockServerHttpRequest.BaseBuilder<?> request) {
        return MockServerWebExchange.from(request.build());
    }

    private ServerWebExchange forwarded() {
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("Публичный маршрут проходит без токена, а подделанные X-User-* заголовки удаляются")
    void publicRouteStripsSpoofedHeaders() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/menu")
                .header("X-User-Id", "evil").header("X-User-Role", "ADMIN"));

        filter.filter(exchange, chain).block();

        assertThat(forwarded().getRequest().getHeaders().containsKey("X-User-Id")).isFalse();
        assertThat(forwarded().getRequest().getHeaders().containsKey("X-User-Role")).isFalse();
    }

    @Test
    @DisplayName("Без токена на защищённом маршруте → 401 и запрос не уходит в сервис")
    void missingTokenIs401() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/cart"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("Недействительный токен → 401")
    void invalidTokenIs401() {
        when(jwtVerifier.verify("bad")).thenReturn(Optional.empty());
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/cart").header("Authorization", "Bearer bad"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("Токен водителя на админском маршруте → 403")
    void wrongRoleIs403() {
        when(jwtVerifier.verify("driver-token")).thenReturn(Optional.of(new JwtVerifier.AuthenticatedUser("d1", "DRIVER")));
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/admin/drivers")
                .header("Authorization", "Bearer driver-token"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("Валидный токен нужной роли: в сервис уходят настоящие X-User-Id / X-User-Role")
    void validTokenAddsIdentityHeaders() {
        when(jwtVerifier.verify("good")).thenReturn(Optional.of(new JwtVerifier.AuthenticatedUser("u-42", "CUSTOMER")));
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/cart")
                .header("Authorization", "bearer good")
                .header("X-User-Id", "evil"));

        filter.filter(exchange, chain).block();

        assertThat(forwarded().getRequest().getHeaders().get("X-User-Id")).containsExactly("u-42");
        assertThat(forwarded().getRequest().getHeaders().get("X-User-Role")).containsExactly("CUSTOMER");
    }

    @Test
    @DisplayName("/internal/** закрыт для внешнего мира, даже с токеном администратора")
    void internalPathsAreForbidden() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.post("/internal/users")
                .header("Authorization", "Bearer good"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("CORS preflight (OPTIONS) не требует токена")
    void preflightPasses() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.options("/api/cart"));

        filter.filter(exchange, chain).block();

        verify(chain).filter(any());
    }
}
