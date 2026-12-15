package ru.newfastpizza.gateway.security;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Сквозная проверка шлюза без Docker: поднимается настоящий api-gateway, а три «сервиса» заменены
 * лёгкими HTTP-заглушками, которые возвращают, кто и по какому пути их вызвал и какие заголовки получил.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.jwt.secret=" + JwtVerifierTest.SECRET)
class GatewayRoutingIT {

    /** Заглушка downstream-сервиса: эхо запроса в JSON. */
    private static final class Stub {
        private final HttpServer server;

        Stub(String name) throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String body = "{\"service\":" + json(name)
                        + ",\"method\":" + json(exchange.getRequestMethod())
                        + ",\"path\":" + json(exchange.getRequestURI().getPath())
                        + ",\"userId\":" + json(exchange.getRequestHeaders().getFirst("X-User-Id"))
                        + ",\"role\":" + json(exchange.getRequestHeaders().getFirst("X-User-Role")) + "}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
        }

        int port() {
            return server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        private static String json(String value) {
            return value == null ? "null" : "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
    }

    private static final Stub AUTH = start("auth");
    private static final Stub CART = start("cart");
    private static final Stub TRACKING = start("tracking");

    private static Stub start(String name) {
        try {
            return new Stub(name);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("app.services.auth", () -> "http://127.0.0.1:" + AUTH.port());
        registry.add("app.services.cart", () -> "http://127.0.0.1:" + CART.port());
        registry.add("app.services.tracking", () -> "http://127.0.0.1:" + TRACKING.port());
    }

    @AfterAll
    static void stopStubs() {
        AUTH.stop();
        CART.stop();
        TRACKING.stop();
    }

    @LocalServerPort
    private int port;

    private WebTestClient client;

    @BeforeEach
    void connectToGateway() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://127.0.0.1:" + port)
                .responseTimeout(Duration.ofSeconds(20))
                .build();
    }

    private static String bearer(String role) {
        return "Bearer " + JwtVerifierTest.token(JwtVerifierTest.SECRET, "access", role, Instant.now().plusSeconds(300));
    }

    // ---------- маршрутизация ----------

    @ParameterizedTest(name = "{0} {1} (роль: {2}) → {3}")
    @CsvSource({
            "POST, /api/auth/login, , auth",
            "POST, /api/auth/register, , auth",
            "GET, /api/auth/me, CUSTOMER, auth",
            "GET, /api/menu, , cart",
            "GET, /api/cart, CUSTOMER, cart",
            "POST, /api/orders, CUSTOMER, cart",
            "GET, /api/admin/menu, ADMIN, cart",
            "GET, /api/admin/orders, ADMIN, cart",
            "GET, /api/admin/orders/stats, ADMIN, cart",
            "GET, /api/admin/orders/1, ADMIN, cart",
            "GET, /api/admin/orders/1/history, ADMIN, cart",
            "PATCH, /api/admin/orders/1/status, ADMIN, cart",
            "POST, /api/admin/orders/1/assign, ADMIN, tracking",
            "GET, /api/admin/dashboard, ADMIN, tracking",
            "GET, /api/admin/drivers/1/deliveries, ADMIN, tracking",
            "GET, /api/admin/drivers, ADMIN, tracking",
            "GET, /api/driver/me, DRIVER, tracking",
            "GET, /api/tracking/orders/1, CUSTOMER, tracking",
            "POST, /api/drivers/applications, , tracking"
    })
    @DisplayName("Запросы попадают в нужный сервис")
    void routesToTheRightService(String method, String path, String role, String expectedService) {
        WebTestClient.RequestHeadersSpec<?> request = client.method(HttpMethod.valueOf(method)).uri(path)
                .headers(headers -> {
                    if (role != null) {
                        headers.add("Authorization", bearer(role));
                    }
                });

        request.exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo(expectedService)
                .jsonPath("$.path").isEqualTo(path);
    }

    @Test
    @DisplayName("Публичное меню доступно без токена, и сервис не получает заголовков пользователя")
    void publicMenuHasNoIdentity() {
        client.get().uri("/api/menu").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo("cart")
                .jsonPath("$.userId").isEmpty()
                .jsonPath("$.role").isEmpty();
    }

    @Test
    @DisplayName("Подделанные X-User-Id / X-User-Role от клиента удаляются на публичных маршрутах")
    void forgedIdentityHeadersAreStrippedOnPublicRoutes() {
        client.get().uri("/api/menu")
                .header("X-User-Id", "evil").header("X-User-Role", "ADMIN")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEmpty()
                .jsonPath("$.role").isEmpty();
    }

    @Test
    @DisplayName("С валидным токеном сервис получает настоящие id и роль, а подделка заменяется")
    void realIdentityReplacesForgedOne() {
        client.get().uri("/api/cart")
                .header("Authorization", bearer("CUSTOMER"))
                .header("X-User-Id", "evil")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user-1")
                .jsonPath("$.role").isEqualTo("CUSTOMER");
    }

    // ---------- аутентификация и роли ----------

    @Test
    @DisplayName("Без токена на защищённом маршруте → 401 в едином формате ошибки")
    void missingTokenIsUnauthorized() {
        client.get().uri("/api/cart").exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.path").isEqualTo("/api/cart");
    }

    @Test
    @DisplayName("Refresh-токен, просроченный токен и токен с чужой подписью → 401")
    void badTokensAreRejected() {
        String refresh = JwtVerifierTest.token(JwtVerifierTest.SECRET, "refresh", "CUSTOMER", Instant.now().plusSeconds(300));
        String expired = JwtVerifierTest.token(JwtVerifierTest.SECRET, "access", "CUSTOMER", Instant.now().minusSeconds(30));
        String foreign = JwtVerifierTest.token(JwtVerifierTest.OTHER_SECRET, "access", "ADMIN", Instant.now().plusSeconds(300));

        for (String token : new String[]{refresh, expired, foreign}) {
            client.get().uri("/api/cart").header("Authorization", "Bearer " + token).exchange().expectStatus().isUnauthorized();
        }
    }

    @ParameterizedTest(name = "роль {0} не допускается в {1}")
    @CsvSource({
            "CUSTOMER, /api/admin/drivers",
            "CUSTOMER, /api/driver/me",
            "DRIVER, /api/cart",
            "DRIVER, /api/orders",
            "ADMIN, /api/orders",
            "ADMIN, /api/driver/me"
    })
    @DisplayName("Чужая роль → 403")
    void wrongRoleIsForbidden(String role, String path) {
        client.get().uri(path).header("Authorization", bearer(role)).exchange().expectStatus().isForbidden();
    }

    @ParameterizedTest(name = "{0} закрыт снаружи")
    @CsvSource({"/internal/users", "/internal/delivery/estimate", "/internal/orders/1/stage"})
    @DisplayName("/internal/** недоступен снаружи даже с токеном администратора (нет маршрута → 404; фильтр — вторая линия защиты → 403)")
    void internalApiIsNotExposed(String path) {
        client.post().uri(path).header("Authorization", bearer("ADMIN")).exchange()
                .expectStatus().value(status -> assertThat(status).isIn(403, 404));
    }

    @Test
    @DisplayName("Метрики и prometheus на порту шлюза не публикуются (только health и info)")
    void metricsAreNotExposedPublicly() {
        client.get().uri("/actuator/prometheus").exchange().expectStatus().isNotFound();
        client.get().uri("/actuator/metrics").exchange().expectStatus().isNotFound();
    }

    // ---------- CORS для фронтенда ----------

    @Test
    @DisplayName("Preflight от Vite (localhost:5173) разрешён")
    void corsPreflightFromFrontendIsAllowed() {
        client.options().uri("/api/menu")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:5173");
    }

    @Test
    @DisplayName("Preflight с POST и заголовком Authorization (для корзины и заказов) разрешён")
    void corsPreflightForAuthorizedPostIsAllowed() {
        client.options().uri("/api/orders")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("Access-Control-Allow-Headers");
    }

    @Test
    @DisplayName("Обычный GET с Origin фронтенда получает CORS-заголовок")
    void corsHeaderIsPresentOnActualRequest() {
        client.get().uri("/api/menu").header("Origin", "http://localhost:5173").exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:5173");
    }

    @Test
    @DisplayName("Фронтенду разрешено работать с cookie (refresh-токен): Access-Control-Allow-Credentials")
    void corsAllowsCredentialsForRefreshCookie() {
        client.get().uri("/api/menu").header("Origin", "http://localhost:5173").exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Credentials", "true");
    }

    @Test
    @DisplayName("Чужой Origin отклоняется")
    void foreignOriginIsRejected() {
        client.options().uri("/api/menu")
                .header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isForbidden();
    }

    // ---------- служебные эндпоинты ----------

    @Test
    @DisplayName("Actuator health публичен и показывает UP")
    void healthIsPublic() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    @DisplayName("OpenAPI сервисов доступен через шлюз без токена (для сводного Swagger UI)")
    void serviceApiDocsAreProxied() {
        client.get().uri("/docs/auth/v3/api-docs").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo("auth")
                .jsonPath("$.path").isEqualTo("/v3/api-docs");
    }

    @Test
    @DisplayName("Swagger UI шлюза не закрыт авторизацией")
    void swaggerUiIsNotProtected() {
        client.get().uri("/swagger-ui.html").exchange()
                .expectStatus().value(status -> assertThat(status).isNotIn(401, 403));
    }
}
