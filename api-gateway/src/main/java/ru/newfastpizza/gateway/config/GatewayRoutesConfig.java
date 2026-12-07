package ru.newfastpizza.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Маршруты шлюза. Порядок важен: ручное назначение курьера (путь вида /api/admin/orders/{id}/assign) уходит
 * в tracking-service, остальные /api/admin/menu и /api/admin/orders — в cart-service, а общий /api/admin — в tracking-service.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder, GatewayProperties props) {
        String auth = props.services().auth();
        String cart = props.services().cart();
        String tracking = props.services().tracking();

        return builder.routes()
                .route("tracking-admin-assign", r -> r.path("/api/admin/orders/*/assign").uri(tracking))
                .route("cart-admin", r -> r.path("/api/admin/menu/**", "/api/admin/orders/**").uri(cart))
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
