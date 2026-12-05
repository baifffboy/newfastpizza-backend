package ru.newfastpizza.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Маршруты шлюза. Порядок важен: более специфичный {@code /api/admin/menu/**} (cart-service)
 * объявлен раньше общего {@code /api/admin/**} (tracking-service).
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder, GatewayProperties props) {
        String auth = props.services().auth();
        String cart = props.services().cart();
        String tracking = props.services().tracking();

        return builder.routes()
                .route("cart-admin-menu", r -> r.path("/api/admin/menu/**").uri(cart))
                .route("auth-service", r -> r.path("/api/auth/**").uri(auth))
                .route("cart-service", r -> r.path("/api/menu/**", "/api/cart/**", "/api/orders/**").uri(cart))
                .route("tracking-service", r -> r.path(
                        "/api/tracking/**", "/api/driver/**", "/api/drivers/**", "/api/admin/**").uri(tracking))
                // OpenAPI-описания сервисов для сводного Swagger UI шлюза
                .route("docs-auth", r -> r.path("/docs/auth/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs")).uri(auth))
                .route("docs-cart", r -> r.path("/docs/cart/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs")).uri(cart))
                .route("docs-tracking", r -> r.path("/docs/tracking/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs")).uri(tracking))
                .build();
    }
}
