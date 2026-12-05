package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.Test;
import ru.newfastpizza.tracking.client.YandexRoutingClient;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.RouteInfo;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RoutingServiceTest {

    private final YandexRoutingClient yandex = mock(YandexRoutingClient.class);
    private final DeliveryProperties properties =
            new DeliveryProperties(15, Duration.ofSeconds(60), Duration.ofSeconds(90), 25, 1.3);
    private final RoutingService routingService = new RoutingService(yandex, properties);

    @Test
    void withoutApiKeyFallsBackToApproximateRoute() {
        when(yandex.isConfigured()).thenReturn(false);

        RouteInfo route = routingService.buildRoute(56.3269, 44.0059, 56.3369, 44.0159);

        assertTrue(route.approximate());
        assertEquals(2, route.polyline().size());
        assertTrue(route.distanceMeters() > 0);
        assertTrue(route.durationSeconds() > 0);
    }

    @Test
    void yandexFailureFallsBackToApproximateRoute() {
        when(yandex.isConfigured()).thenReturn(true);
        when(yandex.route(56.3269, 44.0059, 56.3369, 44.0159)).thenThrow(new IllegalStateException("boom"));

        assertTrue(routingService.buildRoute(56.3269, 44.0059, 56.3369, 44.0159).approximate());
    }
}
