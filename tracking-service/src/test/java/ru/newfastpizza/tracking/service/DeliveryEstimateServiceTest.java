package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.common.contract.DeliveryEstimateRequest;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.ResolvedPoint;
import ru.newfastpizza.tracking.dto.RouteInfo;
import ru.newfastpizza.tracking.model.Branch;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryEstimateServiceTest {

    @Mock
    private GeocodingService geocodingService;
    @Mock
    private RoutingService routingService;
    @Mock
    private BranchService branchService;

    private DeliveryEstimateService service;

    @BeforeEach
    void setUp() {
        DeliveryProperties properties = new DeliveryProperties(15, Duration.ofSeconds(60), Duration.ofSeconds(90), 25, 1.3);
        service = new DeliveryEstimateService(geocodingService, routingService, branchService, properties);
    }

    @Test
    @DisplayName("Время доставки = приготовление (15 мин) + дорога, округлённая вверх до минут")
    void etaIsPreparationPlusTravelRoundedUp() {
        // 601 секунда = 10,02 минуты → 11 минут
        assertThat(service.etaMinutes(new RouteInfo(4000, 601, List.of(), false))).isEqualTo(26);
        assertThat(service.etaMinutes(new RouteInfo(4000, 600, List.of(), false))).isEqualTo(25);
    }

    @Test
    @DisplayName("Расчёт: геокодирование → маршрут от филиала → расстояние и время")
    void estimateCombinesGeocodingAndRouting() {
        Branch branch = new Branch();
        branch.setLatitude(56.3269);
        branch.setLongitude(44.0059);
        when(geocodingService.resolve("ул. Окская, 1", null, null)).thenReturn(new ResolvedPoint(56.31, 43.99, "Нижний Новгород, ул. Окская, 1"));
        when(branchService.get()).thenReturn(branch);
        when(routingService.buildRoute(56.3269, 44.0059, 56.31, 43.99)).thenReturn(new RouteInfo(5200, 900, List.of(), false));

        DeliveryEstimateResponse response = service.estimate(new DeliveryEstimateRequest("ул. Окская, 1", null, null));

        assertThat(response.latitude()).isEqualTo(56.31);
        assertThat(response.longitude()).isEqualTo(43.99);
        assertThat(response.resolvedAddress()).isEqualTo("Нижний Новгород, ул. Окская, 1");
        assertThat(response.distanceMeters()).isEqualTo(5200);
        assertThat(response.etaMinutes()).isEqualTo(30);
    }
}
